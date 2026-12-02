package com.ven.app.util

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.ven.app.data.api.SessionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * JobScheduler periodik bawaan Android (API 25+) untuk memeriksa notifikasi baru
 * saat aplikasi berada di latar belakang dan memicu notifikasi push lokal native.
 */
class NotificationPollJobService : JobService() {

    private var jobScope: CoroutineScope? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        if (!SessionManager.getInstance(applicationContext).isLoggedIn()) {
            jobFinished(params, false)
            return false
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        jobScope = scope
        scope.launch {
            try {
                FcmTokenManager.pollAndNotify(applicationContext)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        jobScope?.cancel()
        jobScope = null
        return true
    }

    companion object {
        private const val JOB_ID = 4102
        private const val PERIODIC_INTERVAL_MS = 15L * 60L * 1000L

        fun schedule(context: Context) {
            val appCtx = context.applicationContext
            if (!SessionManager.getInstance(appCtx).isLoggedIn()) return
            val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.allPendingJobs.any { it.id == JOB_ID }) return

            val info = JobInfo.Builder(
                JOB_ID,
                ComponentName(appCtx, NotificationPollJobService::class.java),
            )
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(PERIODIC_INTERVAL_MS)
                .build()

            runCatching { scheduler.schedule(info) }
        }

        fun cancel(context: Context) {
            val scheduler = context.applicationContext
                .getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            runCatching { scheduler.cancel(JOB_ID) }
        }
    }
}
