package io.github.kurdojotaro.picadoosh.core.storage

import io.github.kurdojotaro.picadoosh.core.contracts.BackupIdentityStatus
import io.github.kurdojotaro.picadoosh.core.contracts.BackupMediaIdentity
import io.github.kurdojotaro.picadoosh.core.contracts.CURRENT_METADATA_SCHEMA_VERSION
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataBackupRecord
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataEntityType
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshot
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotIssue
import io.github.kurdojotaro.picadoosh.core.contracts.MetadataSnapshotReadResult
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class EncryptedMetadataSnapshotCodec internal constructor(
    private val policy: MetadataCryptoPolicy,
    private val entropy: SnapshotEntropySource,
) {
    constructor() : this(MetadataCryptoPolicy.production(), SecureSnapshotEntropy())

    fun encrypt(snapshot: MetadataSnapshot, recoveryPassword: CharArray): ByteArray =
        encryptInternal(snapshot, recoveryPassword, requireCurrentSchema = true)

    /**
     * Creates the password-recoverable master key used by automatic backups. The password is not
     * retained. Callers must immediately protect [HybridBackupSetup.masterKey] with Android
     * Keystore and clear the returned byte array after use.
     */
    fun createHybridSetup(recoveryPassword: CharArray): HybridBackupSetup {
        validatePassword(recoveryPassword)
        val salt = entropy.nextBytes(SALT_BYTES)
        val nonce = entropy.nextBytes(GCM_NONCE_BYTES)
        val masterKey = entropy.nextBytes(AES_256_BYTES)
        val passwordKey = derivePasswordKey(
            recoveryPassword,
            salt,
            policy.pbkdf2Iterations,
        )
        return try {
            val material = HybridRecoveryMaterial(
                kdfId = KDF_ID,
                iterations = policy.pbkdf2Iterations,
                salt = salt,
                nonce = nonce,
                wrappedMasterKey = aesGcm(
                    mode = Cipher.ENCRYPT_MODE,
                    key = passwordKey,
                    nonce = nonce,
                    aad = encodeRecoveryAad(KDF_ID, policy.pbkdf2Iterations, salt, nonce),
                    input = masterKey,
                ),
            )
            HybridBackupSetup(masterKey.copyOf(), material)
        } finally {
            passwordKey.fill(0)
            masterKey.fill(0)
        }
    }

    fun encryptHybrid(
        snapshot: MetadataSnapshot,
        masterKey: ByteArray,
        recoveryMaterial: HybridRecoveryMaterial,
    ): ByteArray {
        require(snapshot.schemaVersion == CURRENT_METADATA_SCHEMA_VERSION) {
            "Only the current metadata schema can be encrypted"
        }
        validateMasterKey(masterKey)
        validateRecoveryMaterial(recoveryMaterial)
        val dataKeyWrapNonce = entropy.nextBytes(GCM_NONCE_BYTES)
        val payloadNonce = entropy.nextBytes(GCM_NONCE_BYTES)
        require(!dataKeyWrapNonce.contentEquals(payloadNonce)) { "GCM nonces must be distinct" }
        val dataEncryptionKey = entropy.nextBytes(AES_256_BYTES)
        val header = encodeHybridHeader(recoveryMaterial, dataKeyWrapNonce, payloadNonce)
        return try {
            val wrappedDataKey = aesGcm(
                mode = Cipher.ENCRYPT_MODE,
                key = masterKey,
                nonce = dataKeyWrapNonce,
                aad = header + recoveryMaterial.wrappedMasterKey + DATA_KEY_WRAP_AAD,
                input = dataEncryptionKey,
            )
            val wrappedKeys = encodeHybridWrappedKeys(
                recoveryMaterial.wrappedMasterKey,
                wrappedDataKey,
            )
            val ciphertext = aesGcm(
                mode = Cipher.ENCRYPT_MODE,
                key = dataEncryptionKey,
                nonce = payloadNonce,
                aad = header + wrappedKeys + PAYLOAD_AAD,
                input = MetadataPayloadCodec.encode(snapshot),
            )
            require(ciphertext.size <= MAX_CIPHERTEXT_BYTES) { "Encrypted snapshot is too large" }
            encodeEnvelope(header, wrappedKeys, ciphertext)
        } finally {
            dataEncryptionKey.fill(0)
        }
    }

    internal fun encryptUnsupportedSchemaForTest(
        snapshot: MetadataSnapshot,
        recoveryPassword: CharArray,
    ): ByteArray = encryptInternal(snapshot, recoveryPassword, requireCurrentSchema = false)

    private fun encryptInternal(
        snapshot: MetadataSnapshot,
        recoveryPassword: CharArray,
        requireCurrentSchema: Boolean,
    ): ByteArray {
        require(!requireCurrentSchema || snapshot.schemaVersion == CURRENT_METADATA_SCHEMA_VERSION) {
            "Only the current metadata schema can be encrypted"
        }
        validatePassword(recoveryPassword)
        val salt = entropy.nextBytes(SALT_BYTES)
        val wrapNonce = entropy.nextBytes(GCM_NONCE_BYTES)
        val payloadNonce = entropy.nextBytes(GCM_NONCE_BYTES)
        val dataEncryptionKey = entropy.nextBytes(AES_256_BYTES)
        val header = encodeHeader(
            formatVersion = BACKUP_FORMAT_VERSION,
            encryptionVersion = ENCRYPTION_FORMAT_VERSION,
            iterations = policy.pbkdf2Iterations,
            salt = salt,
            wrapNonce = wrapNonce,
            payloadNonce = payloadNonce,
        )
        val passwordKey = derivePasswordKey(recoveryPassword, salt, policy.pbkdf2Iterations)
        return try {
            val wrappedKey = aesGcm(
                mode = Cipher.ENCRYPT_MODE,
                key = passwordKey,
                nonce = wrapNonce,
                aad = header + KEY_WRAP_AAD,
                input = dataEncryptionKey,
            )
            val payload = MetadataPayloadCodec.encode(snapshot)
            val ciphertext = aesGcm(
                mode = Cipher.ENCRYPT_MODE,
                key = dataEncryptionKey,
                nonce = payloadNonce,
                aad = header + wrappedKey + PAYLOAD_AAD,
                input = payload,
            )
            require(ciphertext.size <= MAX_CIPHERTEXT_BYTES) { "Encrypted snapshot is too large" }
            ByteArrayOutputStream().use { buffer ->
                DataOutputStream(buffer).use { output ->
                    output.writeInt(header.size)
                    output.write(header)
                    output.writeInt(wrappedKey.size)
                    output.write(wrappedKey)
                    output.writeInt(ciphertext.size)
                    output.write(ciphertext)
                }
                buffer.toByteArray()
            }
        } finally {
            passwordKey.fill(0)
            dataEncryptionKey.fill(0)
        }
    }

    fun decrypt(
        encryptedSnapshot: ByteArray,
        recoveryPassword: CharArray,
    ): MetadataSnapshotReadResult {
        if (encryptedSnapshot.isEmpty() || encryptedSnapshot.size > MAX_ENVELOPE_BYTES) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        }
        if (!isPasswordShapeValid(recoveryPassword)) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED)
        }
        val envelope = try {
            decodeEnvelope(encryptedSnapshot)
        } catch (_: IllegalArgumentException) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } catch (_: IOException) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        }
        if (envelope.header is HybridSnapshotHeader) {
            return decryptHybridWithPassword(envelope, recoveryPassword)
        }
        val header = envelope.header as? LegacySnapshotHeader
            ?: return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_FORMAT)
        if (header.formatVersion != BACKUP_FORMAT_VERSION ||
            header.encryptionVersion != ENCRYPTION_FORMAT_VERSION ||
            header.kdfId != KDF_ID ||
            header.iterations < policy.minimumAcceptedIterations
        ) return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_FORMAT)
        val passwordKey = try {
            derivePasswordKey(
                recoveryPassword,
                header.salt,
                header.iterations,
            )
        } catch (_: GeneralSecurityException) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        }
        var dataEncryptionKey: ByteArray? = null
        return try {
            dataEncryptionKey = aesGcm(
                mode = Cipher.DECRYPT_MODE,
                key = passwordKey,
                nonce = header.wrapNonce,
                aad = envelope.headerBytes + KEY_WRAP_AAD,
                input = envelope.wrappedKey,
            )
            if (dataEncryptionKey.size != AES_256_BYTES) {
                return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
            }
            val plaintext = aesGcm(
                mode = Cipher.DECRYPT_MODE,
                key = dataEncryptionKey,
                nonce = header.payloadNonce,
                aad = envelope.headerBytes + envelope.wrappedKey + PAYLOAD_AAD,
                input = envelope.ciphertext,
            )
            val snapshot = MetadataPayloadCodec.decode(plaintext)
            if (snapshot.schemaVersion != CURRENT_METADATA_SCHEMA_VERSION) {
                MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_SCHEMA)
            } else {
                MetadataSnapshotReadResult.Success(snapshot)
            }
        } catch (_: AEADBadTagException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED)
        } catch (_: GeneralSecurityException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } catch (_: IllegalArgumentException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } finally {
            passwordKey.fill(0)
            dataEncryptionKey?.fill(0)
        }
    }

    fun decryptHybridWithMasterKey(
        encryptedSnapshot: ByteArray,
        masterKey: ByteArray,
    ): MetadataSnapshotReadResult {
        if (encryptedSnapshot.isEmpty() || encryptedSnapshot.size > MAX_ENVELOPE_BYTES) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        }
        if (masterKey.size != AES_256_BYTES) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED)
        }
        val envelope = try {
            decodeEnvelope(encryptedSnapshot)
        } catch (_: IllegalArgumentException) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } catch (_: IOException) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        }
        if (envelope.header !is HybridSnapshotHeader) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_FORMAT)
        }
        return decryptHybridPayload(envelope, masterKey)
    }

    private fun decryptHybridWithPassword(
        envelope: EncryptedEnvelope,
        recoveryPassword: CharArray,
    ): MetadataSnapshotReadResult {
        val header = envelope.header as HybridSnapshotHeader
        if (header.formatVersion != HYBRID_BACKUP_FORMAT_VERSION ||
            header.encryptionVersion != HYBRID_ENCRYPTION_FORMAT_VERSION ||
            header.kdfId != KDF_ID ||
            header.iterations < policy.minimumAcceptedIterations
        ) return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_FORMAT)
        val passwordKey = try {
            derivePasswordKey(recoveryPassword, header.salt, header.iterations)
        } catch (_: GeneralSecurityException) {
            return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        }
        var masterKey: ByteArray? = null
        return try {
            val wrappedKeys = decodeHybridWrappedKeys(envelope.wrappedKey)
            masterKey = aesGcm(
                mode = Cipher.DECRYPT_MODE,
                key = passwordKey,
                nonce = header.recoveryWrapNonce,
                aad = encodeRecoveryAad(
                    header.kdfId,
                    header.iterations,
                    header.salt,
                    header.recoveryWrapNonce,
                ),
                input = wrappedKeys.recoveryWrappedMasterKey,
            )
            if (masterKey.size != AES_256_BYTES) {
                MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
            } else {
                decryptHybridPayload(envelope, masterKey)
            }
        } catch (_: AEADBadTagException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED)
        } catch (_: GeneralSecurityException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } catch (_: IllegalArgumentException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } finally {
            passwordKey.fill(0)
            masterKey?.fill(0)
        }
    }

    private fun decryptHybridPayload(
        envelope: EncryptedEnvelope,
        masterKey: ByteArray,
    ): MetadataSnapshotReadResult {
        val header = envelope.header as HybridSnapshotHeader
        var dataEncryptionKey: ByteArray? = null
        return try {
            val wrappedKeys = decodeHybridWrappedKeys(envelope.wrappedKey)
            dataEncryptionKey = aesGcm(
                mode = Cipher.DECRYPT_MODE,
                key = masterKey,
                nonce = header.dataKeyWrapNonce,
                aad = envelope.headerBytes +
                    wrappedKeys.recoveryWrappedMasterKey + DATA_KEY_WRAP_AAD,
                input = wrappedKeys.wrappedDataKey,
            )
            if (dataEncryptionKey.size != AES_256_BYTES) {
                return MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
            }
            val plaintext = aesGcm(
                mode = Cipher.DECRYPT_MODE,
                key = dataEncryptionKey,
                nonce = header.payloadNonce,
                aad = envelope.headerBytes + envelope.wrappedKey + PAYLOAD_AAD,
                input = envelope.ciphertext,
            )
            val snapshot = MetadataPayloadCodec.decode(plaintext)
            if (snapshot.schemaVersion != CURRENT_METADATA_SCHEMA_VERSION) {
                MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.UNSUPPORTED_SCHEMA)
            } else {
                MetadataSnapshotReadResult.Success(snapshot)
            }
        } catch (_: AEADBadTagException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.AUTHENTICATION_FAILED)
        } catch (_: GeneralSecurityException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } catch (_: IllegalArgumentException) {
            MetadataSnapshotReadResult.Rejected(MetadataSnapshotIssue.MALFORMED)
        } finally {
            dataEncryptionKey?.fill(0)
        }
    }

    private fun encodeHeader(
        formatVersion: Int,
        encryptionVersion: Int,
        iterations: Int,
        salt: ByteArray,
        wrapNonce: ByteArray,
        payloadNonce: ByteArray,
    ): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.write(MAGIC)
            output.writeInt(formatVersion)
            output.writeInt(encryptionVersion)
            output.writeBoundedString(KDF_ID)
            output.writeInt(iterations)
            output.writeBoundedBytes(salt)
            output.writeBoundedBytes(wrapNonce)
            output.writeBoundedBytes(payloadNonce)
        }
        buffer.toByteArray()
    }

    private fun encodeHybridHeader(
        material: HybridRecoveryMaterial,
        dataKeyWrapNonce: ByteArray,
        payloadNonce: ByteArray,
    ): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.write(MAGIC)
            output.writeInt(HYBRID_BACKUP_FORMAT_VERSION)
            output.writeInt(HYBRID_ENCRYPTION_FORMAT_VERSION)
            output.writeBoundedString(material.kdfId)
            output.writeInt(material.iterations)
            output.writeBoundedBytes(material.salt)
            output.writeBoundedBytes(material.nonce)
            output.writeBoundedBytes(dataKeyWrapNonce)
            output.writeBoundedBytes(payloadNonce)
        }
        buffer.toByteArray()
    }

    private fun encodeRecoveryAad(
        kdfId: String,
        iterations: Int,
        salt: ByteArray,
        nonce: ByteArray,
    ): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.write(RECOVERY_AAD_PREFIX)
            output.writeBoundedString(kdfId)
            output.writeInt(iterations)
            output.writeBoundedBytes(salt)
            output.writeBoundedBytes(nonce)
        }
        buffer.toByteArray()
    }

    private fun encodeHybridWrappedKeys(
        recoveryWrappedMasterKey: ByteArray,
        wrappedDataKey: ByteArray,
    ): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.writeBoundedBytes(recoveryWrappedMasterKey)
            output.writeBoundedBytes(wrappedDataKey)
        }
        buffer.toByteArray()
    }

    private fun decodeHybridWrappedKeys(bytes: ByteArray): HybridWrappedKeys =
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            val recoveryWrappedMasterKey = input.readBoundedBytes(MAX_WRAPPED_KEY_BYTES)
            val wrappedDataKey = input.readBoundedBytes(MAX_WRAPPED_KEY_BYTES)
            require(input.available() == 0) { "Trailing hybrid wrapped-key bytes" }
            require(recoveryWrappedMasterKey.size in 1..MAX_WRAPPED_KEY_BYTES)
            require(wrappedDataKey.size in 1..MAX_WRAPPED_KEY_BYTES)
            HybridWrappedKeys(recoveryWrappedMasterKey, wrappedDataKey)
        }

    private fun encodeEnvelope(
        header: ByteArray,
        wrappedKeys: ByteArray,
        ciphertext: ByteArray,
    ): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.writeBoundedBytes(header)
            output.writeBoundedBytes(wrappedKeys)
            output.writeBoundedBytes(ciphertext)
        }
        buffer.toByteArray()
    }

    private fun decodeEnvelope(bytes: ByteArray): EncryptedEnvelope = DataInputStream(
        ByteArrayInputStream(bytes),
    ).use { input ->
        val headerBytes = input.readBoundedBytes(MAX_HEADER_BYTES)
        val header = decodeHeader(headerBytes)
        val wrappedKey = input.readBoundedBytes(MAX_WRAPPED_KEY_BYTES)
        val ciphertext = input.readBoundedBytes(MAX_CIPHERTEXT_BYTES)
        require(input.available() == 0) { "Trailing encrypted snapshot bytes" }
        EncryptedEnvelope(headerBytes, header, wrappedKey, ciphertext)
    }

    private fun decodeHeader(bytes: ByteArray): SnapshotHeader = DataInputStream(
        ByteArrayInputStream(bytes),
    ).use { input ->
        val magic = ByteArray(MAGIC.size)
        input.readFully(magic)
        require(magic.contentEquals(MAGIC)) { "Unknown snapshot magic" }
        val formatVersion = input.readInt()
        val encryptionVersion = input.readInt()
        val kdfId = input.readBoundedString()
        val iterations = input.readInt()
        require(iterations in 1..MAX_PBKDF2_ITERATIONS)
        val salt = input.readBoundedBytes(SALT_BYTES).also { require(it.size == SALT_BYTES) }
        if (formatVersion == HYBRID_BACKUP_FORMAT_VERSION) {
            val recoveryWrapNonce = input.readBoundedBytes(GCM_NONCE_BYTES)
            val dataKeyWrapNonce = input.readBoundedBytes(GCM_NONCE_BYTES)
            val payloadNonce = input.readBoundedBytes(GCM_NONCE_BYTES)
            require(recoveryWrapNonce.size == GCM_NONCE_BYTES)
            require(dataKeyWrapNonce.size == GCM_NONCE_BYTES)
            require(payloadNonce.size == GCM_NONCE_BYTES)
            require(!dataKeyWrapNonce.contentEquals(payloadNonce)) { "GCM nonces must be distinct" }
            require(input.available() == 0) { "Trailing snapshot header bytes" }
            HybridSnapshotHeader(
                formatVersion,
                encryptionVersion,
                kdfId,
                iterations,
                salt,
                recoveryWrapNonce,
                dataKeyWrapNonce,
                payloadNonce,
            )
        } else {
            val wrapNonce = input.readBoundedBytes(GCM_NONCE_BYTES)
            val payloadNonce = input.readBoundedBytes(GCM_NONCE_BYTES)
            require(wrapNonce.size == GCM_NONCE_BYTES)
            require(payloadNonce.size == GCM_NONCE_BYTES)
            require(!wrapNonce.contentEquals(payloadNonce)) { "GCM nonces must be distinct" }
            require(input.available() == 0) { "Trailing snapshot header bytes" }
            LegacySnapshotHeader(
                formatVersion,
                encryptionVersion,
                kdfId,
                iterations,
                salt,
                wrapNonce,
                payloadNonce,
            )
        }
    }

    private fun validateMasterKey(masterKey: ByteArray) {
        require(masterKey.size == AES_256_BYTES) { "Master key must be 256 bits" }
    }

    private fun validateRecoveryMaterial(material: HybridRecoveryMaterial) {
        require(material.kdfId == KDF_ID)
        require(material.iterations in policy.minimumAcceptedIterations..MAX_PBKDF2_ITERATIONS)
        require(material.salt.size == SALT_BYTES)
        require(material.nonce.size == GCM_NONCE_BYTES)
        require(material.wrappedMasterKey.size in 1..MAX_WRAPPED_KEY_BYTES)
    }

    private fun derivePasswordKey(
        password: CharArray,
        salt: ByteArray,
        iterations: Int,
    ): ByteArray {
        val passwordCopy = password.copyOf()
        val spec = PBEKeySpec(passwordCopy, salt, iterations, AES_256_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ID).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            passwordCopy.fill('\u0000')
        }
    }

    private fun aesGcm(
        mode: Int,
        key: ByteArray,
        nonce: ByteArray,
        aad: ByteArray,
        input: ByteArray,
    ): ByteArray = Cipher.getInstance(AES_GCM).run {
        init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(GCM_TAG_BITS, nonce))
        updateAAD(aad)
        doFinal(input)
    }

    private fun validatePassword(password: CharArray) {
        require(isPasswordShapeValid(password)) {
            "Recovery password must contain between $MIN_PASSWORD_CHARS and $MAX_PASSWORD_CHARS characters"
        }
    }

    private fun isPasswordShapeValid(password: CharArray): Boolean =
        password.size in MIN_PASSWORD_CHARS..MAX_PASSWORD_CHARS && password.any { !it.isWhitespace() }

    companion object {
        const val BACKUP_FORMAT_VERSION = 1
        const val ENCRYPTION_FORMAT_VERSION = 1
        const val HYBRID_BACKUP_FORMAT_VERSION = 2
        const val HYBRID_ENCRYPTION_FORMAT_VERSION = 2
        const val KDF_ID = "PBKDF2WithHmacSHA256"
        const val AES_GCM = "AES/GCM/NoPadding"
        const val PRODUCTION_PBKDF2_ITERATIONS = 600_000

        private val MAGIC = byteArrayOf(0x50, 0x49, 0x43, 0x41, 0x44, 0x30, 0x33, 0x00)
        private val KEY_WRAP_AAD = "PICADOOSH-DEK-WRAP".toByteArray(StandardCharsets.UTF_8)
        private val RECOVERY_AAD_PREFIX = "PICADOOSH-RECOVERY-MASTER".toByteArray(StandardCharsets.UTF_8)
        private val DATA_KEY_WRAP_AAD = "PICADOOSH-HYBRID-DEK-WRAP".toByteArray(StandardCharsets.UTF_8)
        private val PAYLOAD_AAD = "PICADOOSH-METADATA".toByteArray(StandardCharsets.UTF_8)
        private const val SALT_BYTES = 16
        private const val GCM_NONCE_BYTES = 12
        private const val AES_256_BYTES = 32
        private const val AES_256_BITS = 256
        private const val GCM_TAG_BITS = 128
        private const val MIN_PASSWORD_CHARS = 12
        private const val MAX_PASSWORD_CHARS = 1024
        private const val MAX_HEADER_BYTES = 4 * 1024
        private const val MAX_WRAPPED_KEY_BYTES = 1024
        private const val MAX_CIPHERTEXT_BYTES = 32 * 1024 * 1024
        const val MAX_ENVELOPE_BYTES = MAX_CIPHERTEXT_BYTES + 16 * 1024
        private const val MAX_PBKDF2_ITERATIONS = 10_000_000
    }
}

data class HybridRecoveryMaterial(
    val kdfId: String,
    val iterations: Int,
    val salt: ByteArray,
    val nonce: ByteArray,
    val wrappedMasterKey: ByteArray,
) {
    val profileId: String
        get() = MessageDigest.getInstance("SHA-256").digest(
            kdfId.toByteArray(StandardCharsets.UTF_8) +
                iterations.toString().toByteArray(StandardCharsets.UTF_8) +
                salt + nonce + wrappedMasterKey,
        ).joinToString("") { "%02X".format(it) }

    override fun equals(other: Any?): Boolean = other is HybridRecoveryMaterial &&
        kdfId == other.kdfId && iterations == other.iterations &&
        salt.contentEquals(other.salt) && nonce.contentEquals(other.nonce) &&
        wrappedMasterKey.contentEquals(other.wrappedMasterKey)

    override fun hashCode(): Int = listOf(
        kdfId.hashCode(), iterations, salt.contentHashCode(), nonce.contentHashCode(),
        wrappedMasterKey.contentHashCode(),
    ).fold(1) { result, value -> 31 * result + value }
}

data class HybridBackupSetup(
    val masterKey: ByteArray,
    val recoveryMaterial: HybridRecoveryMaterial,
)

internal data class MetadataCryptoPolicy(
    val pbkdf2Iterations: Int,
    val minimumAcceptedIterations: Int,
) {
    init {
        require(pbkdf2Iterations >= minimumAcceptedIterations)
        require(minimumAcceptedIterations > 0)
    }

    companion object {
        fun production() = MetadataCryptoPolicy(
            pbkdf2Iterations = EncryptedMetadataSnapshotCodec.PRODUCTION_PBKDF2_ITERATIONS,
            minimumAcceptedIterations = EncryptedMetadataSnapshotCodec.PRODUCTION_PBKDF2_ITERATIONS,
        )
    }
}

internal fun interface SnapshotEntropySource {
    fun nextBytes(size: Int): ByteArray
}

private class SecureSnapshotEntropy : SnapshotEntropySource {
    private val random = SecureRandom()

    override fun nextBytes(size: Int): ByteArray = ByteArray(size).also(random::nextBytes)
}

private sealed interface SnapshotHeader {
    val formatVersion: Int
    val encryptionVersion: Int
    val kdfId: String
    val iterations: Int
}

private data class LegacySnapshotHeader(
    override val formatVersion: Int,
    override val encryptionVersion: Int,
    override val kdfId: String,
    override val iterations: Int,
    val salt: ByteArray,
    val wrapNonce: ByteArray,
    val payloadNonce: ByteArray,
) : SnapshotHeader

private data class HybridSnapshotHeader(
    override val formatVersion: Int,
    override val encryptionVersion: Int,
    override val kdfId: String,
    override val iterations: Int,
    val salt: ByteArray,
    val recoveryWrapNonce: ByteArray,
    val dataKeyWrapNonce: ByteArray,
    val payloadNonce: ByteArray,
) : SnapshotHeader

private data class HybridWrappedKeys(
    val recoveryWrappedMasterKey: ByteArray,
    val wrappedDataKey: ByteArray,
)

private data class EncryptedEnvelope(
    val headerBytes: ByteArray,
    val header: SnapshotHeader,
    val wrappedKey: ByteArray,
    val ciphertext: ByteArray,
)

private object MetadataPayloadCodec {
    private const val PAYLOAD_FORMAT_VERSION = 1
    private const val MAX_STRING_BYTES = 4 * 1024 * 1024
    private const val MAX_RECORDS = 100_000

    fun encode(snapshot: MetadataSnapshot): ByteArray = ByteArrayOutputStream().use { buffer ->
        DataOutputStream(buffer).use { output ->
            output.writeInt(PAYLOAD_FORMAT_VERSION)
            output.writeInt(snapshot.schemaVersion)
            output.writeLong(snapshot.createdAtEpochMillis)
            output.writeBoundedString(snapshot.sourceInstallationId)
            val records = snapshot.canonicalRecords()
            output.writeInt(records.size)
            records.forEach { record ->
                output.writeBoundedString(record.entityType.name)
                output.writeBoundedString(record.entityId)
                output.writeLong(record.revision)
                output.writeBoundedString(record.payload)
                output.writeBoolean(record.mediaIdentity != null)
                record.mediaIdentity?.let { identity ->
                    output.writeBoundedString(identity.mediaUuid)
                    output.writeBoundedString(identity.volumeName)
                    output.writeNullableLong(identity.mediaStoreIdAtBackup)
                    output.writeNullableString(identity.contentSha256)
                    output.writeBoundedString(identity.status.name)
                }
            }
        }
        buffer.toByteArray()
    }

    fun decode(bytes: ByteArray): MetadataSnapshot = DataInputStream(
        ByteArrayInputStream(bytes),
    ).use { input ->
        require(input.readInt() == PAYLOAD_FORMAT_VERSION) { "Unsupported payload format" }
        val schemaVersion = input.readInt()
        val createdAt = input.readLong()
        val sourceInstallationId = input.readBoundedString(MAX_STRING_BYTES)
        val count = input.readInt()
        require(count in 0..MAX_RECORDS) { "Invalid metadata record count" }
        val records = buildList(count) {
            repeat(count) {
                val type = enumValueOf<MetadataEntityType>(input.readBoundedString())
                val entityId = input.readBoundedString(MAX_STRING_BYTES)
                val revision = input.readLong()
                val payload = input.readBoundedString(MAX_STRING_BYTES)
                val identity = if (input.readBoolean()) {
                    BackupMediaIdentity(
                        mediaUuid = input.readBoundedString(MAX_STRING_BYTES),
                        volumeName = input.readBoundedString(MAX_STRING_BYTES),
                        mediaStoreIdAtBackup = input.readNullableLong(),
                        contentSha256 = input.readNullableString(MAX_STRING_BYTES),
                        status = enumValueOf(input.readBoundedString()),
                    )
                } else {
                    null
                }
                add(MetadataBackupRecord(type, entityId, revision, payload, identity))
            }
        }
        require(input.available() == 0) { "Trailing metadata payload bytes" }
        MetadataSnapshot(schemaVersion, createdAt, sourceInstallationId, records)
    }
}

private fun DataOutputStream.writeBoundedString(value: String) {
    val bytes = value.toByteArray(StandardCharsets.UTF_8)
    require(bytes.size <= 4 * 1024 * 1024) { "String is too large" }
    writeBoundedBytes(bytes)
}

private fun DataOutputStream.writeBoundedBytes(value: ByteArray) {
    writeInt(value.size)
    write(value)
}

private fun DataOutputStream.writeNullableString(value: String?) {
    writeBoolean(value != null)
    if (value != null) writeBoundedString(value)
}

private fun DataOutputStream.writeNullableLong(value: Long?) {
    writeBoolean(value != null)
    if (value != null) writeLong(value)
}

private fun DataInputStream.readBoundedBytes(maxBytes: Int): ByteArray {
    val size = readInt()
    require(size in 0..maxBytes) { "Invalid byte array length" }
    return ByteArray(size).also(::readFully)
}

private fun DataInputStream.readBoundedString(maxBytes: Int = 4 * 1024 * 1024): String =
    String(readBoundedBytes(maxBytes), StandardCharsets.UTF_8)

private fun DataInputStream.readNullableString(maxBytes: Int): String? =
    if (readBoolean()) readBoundedString(maxBytes) else null

private fun DataInputStream.readNullableLong(): Long? = if (readBoolean()) readLong() else null
