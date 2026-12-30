package io.github.kurdojotaro.picadoosh

import android.app.job.JobParameters
import android.app.job.JobService
import java.util.concurrent.Executors
import java.util.concurrent.FutureTask
import java.util.concurrent.atomic.AtomicReference

/** Only the ST-01 test APK can install this service. It has no backup profile of its own. */
class St01BackupProbeJobService : JobService() {
    private var running: FutureTask<*>? = null

    override fun onStartJob(params: JobParameters): Boolean {
        if (params.jobId != JOB_ID) return false
        val task = nextTask.getAndSet(null) ?: return false
        running = task
        worker.execute {
            task.run()
            mainExecutor.execute {
                if (running == task) {
                    running = null
                    jobFinished(params, false)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel(true)
        running = null
        return false
    }

    internal companion object {
        const val JOB_ID = 240_202
        val nextTask = AtomicReference<FutureTask<*>?>()
        private val worker = Executors.newSingleThreadExecutor()
    }
}
