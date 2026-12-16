// SPDX-FileCopyrightText: 2026 Saalim Quadri <danascape@gmail.com>
// SPDX-License-Identifier: AGPL-3.0-or-later

package org.prauga.assistant.model

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.prauga.assistant.ApplicationScope
import org.prauga.assistant.LoadedUnderstanding
import org.prauga.assistant.memory.RoomHabits
import org.prauga.assistant.understanding.model.Adapter
import org.prauga.assistant.understanding.model.Refit
import timber.log.Timber

/**
 * Learns the user's phrasings from their corrections while the phone charges, sits idle and has
 * battery to spare, on the application scope's background threads. Most nights it finds too few new
 * corrections and does nothing.
 */
@AndroidEntryPoint
class LearningJob : JobService() {
    @Inject lateinit var understanding: LoadedUnderstanding

    @Inject lateinit var habits: RoomHabits

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = scope.launch {
            try {
                val counts =
                    habits.current.value.associate {
                        Adapter.key(it.intentId, it.action) to it.count
                    }
                when (val refit = understanding.refit(counts)) {
                    is Refit.Learned ->
                        Timber.i("Learned from ${refit.adapter.examples}: ${refit.exam}")
                    is Refit.Rejected -> Timber.i("Adapter failed its exam: ${refit.exam}")
                    Refit.NotDue,
                    null -> Unit
                }
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return false
    }
}

/** Keeps [LearningJob] scheduled nightly while Veya may learn from the user's choices. */
@Singleton
class LearningSchedule
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val settings: LearningSettings,
    @ApplicationScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch { settings.fromChoices.collect(::update) }
    }

    private fun update(enabled: Boolean) {
        val jobs = context.getSystemService(JobScheduler::class.java) ?: return
        val pending = jobs.getPendingJob(JOB_ID) != null
        if (!enabled) {
            if (pending) jobs.cancel(JOB_ID)
            return
        }
        // Scheduling again would restart the period, so a phone opened daily would never learn.
        if (pending) return
        jobs.schedule(
            JobInfo.Builder(JOB_ID, ComponentName(context, LearningJob::class.java))
                .setRequiresCharging(true)
                .setRequiresDeviceIdle(true)
                .setRequiresBatteryNotLow(true)
                .setPeriodic(TimeUnit.DAYS.toMillis(1))
                .build(),
        )
    }

    private companion object {
        const val JOB_ID = 2
    }
}
