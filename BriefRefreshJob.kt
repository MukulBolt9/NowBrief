package com.kakao.taxi.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.kakao.taxi.data.repository.NowBriefRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject

private const val PERIODIC = 4101
private const val ONCE = 4102

class BriefRefreshJob : JobService() {
    private val repository: NowBriefRepository by inject()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = mutableMapOf<Int, Job>()

    override fun onStartJob(params: JobParameters): Boolean {
        running[params.jobId] = scope.launch {
            try {
                repository.refreshWidget()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.w("BriefRefreshJob", "refresh failed", e)
            }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running.remove(params.jobId)?.cancel()
        return true
    }

    companion object {
        private fun job(c: Context, id: Int) =
            JobInfo.Builder(id, ComponentName(c, BriefRefreshJob::class.java))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)

        fun schedule(c: Context) {
            val scheduler = c.getSystemService(JobScheduler::class.java)
            if (scheduler.getPendingJob(PERIODIC) == null) {
                scheduler.schedule(job(c, PERIODIC).setPeriodic(60 * 60 * 1000L).build())
                scheduler.schedule(job(c, ONCE).build())
            }
        }

        fun cancel(c: Context) {
            val scheduler = c.getSystemService(JobScheduler::class.java)
            scheduler.cancel(PERIODIC)
            scheduler.cancel(ONCE)
        }
    }
}
