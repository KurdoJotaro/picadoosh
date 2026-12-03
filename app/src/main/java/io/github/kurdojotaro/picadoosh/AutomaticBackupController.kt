package io.github.kurdojotaro.picadoosh

import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupRunState
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupStatusSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.AutomaticBackupTrigger
import io.github.kurdojotaro.picadoosh.core.storage.AutomaticBackupProfileState
import io.github.kurdojotaro.picadoosh.core.storage.EncryptedMetadataSnapshotCodec
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

enum class AutomaticBackupSetupPhase {
    DISABLED,
    READY,
    WAITING_FOR_DIRECTORY,
    SETTING_UP,
    ERROR,
}

data class AutomaticBackupUiState(
    val phase: AutomaticBackupSetupPhase = AutomaticBackupSetupPhase.DISABLED,
    val status: AutomaticBackupStatusSnapshot = AutomaticBackupStatusSnapshot(),
    val verifiedBackupCount: Int = 0,
    val lastFailureCode: String? = null,
) {
    val busy: Boolean get() = phase == AutomaticBackupSetupPhase.SETTING_UP
}

internal class AutomaticBackupController(
    private val stateStore: AutomaticBackupStateStore,
    private val keyVault: LocalBackupKeyVault,
    private val treeStore: AutomaticBackupTreeStore,
    private val snapshotProvider: () -> BackupSnapshotAssemblyResult,
    private val scheduler: AutomaticBackupScheduler,
    private val publishState: (AutomaticBackupUiState) -> Unit,
    private val codec: EncryptedMetadataSnapshotCodec = EncryptedMetadataSnapshotCodec(),
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
) : AutoCloseable {
    private val closed = AtomicBoolean(false)

    @Volatile
    private var pendingPassword: CharArray? = null

    init {
        refresh()
    }

    fun prepareSetup(password: CharArray, confirmation: CharArray): Boolean {
        val passwordValid = isPasswordValid(password)
        val passwordsMatch = password.contentEquals(confirmation)
        if (!passwordValid || !passwordsMatch) {
            password.clearSensitive()
            confirmation.clearSensitive()
            publish(
                currentUi(
                    AutomaticBackupSetupPhase.ERROR,
                    if (!passwordValid) "PASSWORD_INVALID" else "PASSWORDS_DO_NOT_MATCH",
                ),
            )
            return false
        }
        pendingPassword?.clearSensitive()
        pendingPassword = password.copyOf()
        password.clearSensitive()
        confirmation.clearSensitive()
        publish(currentUi(AutomaticBackupSetupPhase.WAITING_FOR_DIRECTORY))
        return true
    }

    fun completeSetup(treeUri: String) {
        val password = pendingPassword.also { pendingPassword = null } ?: run {
            publish(currentUi(AutomaticBackupSetupPhase.ERROR, "PASSWORD_INVALID"))
            return
        }
        publish(currentUi(AutomaticBackupSetupPhase.SETTING_UP))
        executor.execute {
            synchronized(AutomaticBackupProcessLock.monitor) {
                val previous = stateStore.load()
                var masterKey: ByteArray? = null
                try {
                    if (!treeStore.hasPersistedWritePermission(treeUri)) {
                        publish(currentUi(AutomaticBackupSetupPhase.ERROR, "TARGET_PERMISSION_LOST"))
                        return@execute
                    }
                    val setup = codec.createHybridSetup(password)
                    masterKey = setup.masterKey
                    val sealed = keyVault.seal(masterKey)
                        ?: return@execute publish(
                            currentUi(AutomaticBackupSetupPhase.ERROR, "KEY_UNAVAILABLE"),
                        )
                    val candidate = AutomaticBackupProfileState(
                        treeUri = treeUri,
                        recoveryMaterial = setup.recoveryMaterial,
                        sealedLocalMasterKey = sealed,
                        status = AutomaticBackupStatusSnapshot(
                            enabled = true,
                            runState = AutomaticBackupRunState.READY,
                        ),
                    )
                    if (!stateStore.save(candidate)) {
                        publish(currentUi(AutomaticBackupSetupPhase.ERROR, "STATE_UNAVAILABLE"))
                        return@execute
                    }
                    val engine = AutomaticBackupEngine(
                        stateStore,
                        keyVault,
                        treeStore,
                        snapshotProvider,
                        codec,
                    )
                    when (val result = engine.run(
                        AutomaticBackupTrigger.IMPORTANT_OPERATION,
                        password,
                    )) {
                        is AutomaticBackupRunResult.Success -> {
                            if (!scheduler.scheduleDaily()) {
                                restorePrevious(previous)
                                publish(currentUi(AutomaticBackupSetupPhase.ERROR, "SCHEDULE_FAILED"))
                            } else {
                                publish(result.state.toUi(AutomaticBackupSetupPhase.READY))
                            }
                        }
                        is AutomaticBackupRunResult.Failure -> {
                            restorePrevious(previous)
                            publish(currentUi(AutomaticBackupSetupPhase.ERROR, result.code.name))
                        }
                    }
                } catch (_: RuntimeException) {
                    restorePrevious(previous)
                    publish(currentUi(AutomaticBackupSetupPhase.ERROR, "SETUP_FAILED"))
                } finally {
                    password.clearSensitive()
                    masterKey?.fill(0)
                }
            }
        }
    }

    fun cancelSetup() {
        pendingPassword?.clearSensitive()
        pendingPassword = null
        refresh()
    }

    fun disable() {
        if (closed.get()) return
        executor.execute {
            synchronized(AutomaticBackupProcessLock.monitor) {
                scheduler.cancelAll()
                val stateCleared = stateStore.clear()
                val keyCleared = keyVault.delete()
                if (stateCleared && keyCleared) {
                    publish(AutomaticBackupUiState())
                } else {
                    publish(currentUi(AutomaticBackupSetupPhase.ERROR, "DISABLE_FAILED"))
                }
            }
        }
    }

    fun refresh() {
        if (closed.get()) return
        val state = stateStore.load()
        publish(state?.toUi(AutomaticBackupSetupPhase.READY) ?: AutomaticBackupUiState())
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        pendingPassword?.clearSensitive()
        pendingPassword = null
        executor.shutdownNow()
    }

    private fun restorePrevious(previous: AutomaticBackupProfileState?) {
        if (previous == null) stateStore.clear() else stateStore.save(previous)
    }

    private fun currentUi(
        phase: AutomaticBackupSetupPhase,
        failure: String? = null,
    ): AutomaticBackupUiState = stateStore.load()?.toUi(phase, failure)
        ?: AutomaticBackupUiState(phase = phase, lastFailureCode = failure)

    private fun AutomaticBackupProfileState.toUi(
        phase: AutomaticBackupSetupPhase,
        failure: String? = null,
    ) = AutomaticBackupUiState(
        phase = phase,
        status = status,
        verifiedBackupCount = verifiedBackups.size,
        lastFailureCode = failure ?: status.lastFailureCode,
    )

    private fun publish(state: AutomaticBackupUiState) {
        if (!closed.get()) publishState(state)
    }

    private fun isPasswordValid(password: CharArray): Boolean =
        password.size in 12..1024 && password.any { !it.isWhitespace() }
}

private fun CharArray.clearSensitive() = fill('\u0000')
