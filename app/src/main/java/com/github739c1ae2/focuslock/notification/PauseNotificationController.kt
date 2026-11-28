package com.github739c1ae2.focuslock.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.github739c1ae2.focuslock.engine.EngineState
import com.github739c1ae2.focuslock.engine.PauseCountdown
import com.github739c1ae2.focuslock.engine.pauseCountdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** 生命周期跟随无障碍服务，仅在暂停或系统能力变化时更新通知。所有回调运行在主线程。 */
class PauseNotificationController(
    private val context: Context,
    private val notifications: PauseNotifications,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private var states: StateFlow<EngineState>? = null
    private var observationJob: Job? = null
    private var currentCountdown: PauseCountdown? = null
    private var postedCountdown: PauseCountdown? = null
    private var dismissedDeadline: Long? = null

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == PauseNotifications.ACTION_DISMISSED) {
                val deadline = intent.getLongExtra(PauseNotifications.EXTRA_DEADLINE, Long.MIN_VALUE)
                if (deadline == states?.value?.pauseCountdown()?.deadlineElapsedRealtimeMillis) {
                    dismissedDeadline = deadline
                }
            }
            render(force = true)
        }
    }

    init {
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter().apply {
                addAction(PauseNotifications.ACTION_DISMISSED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
            },
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scope.launch {
            notifications.refreshRequests.collect { render(force = true) }
        }
    }

    fun bind(states: StateFlow<EngineState>) {
        observationJob?.cancel()
        notifications.cancel()
        this.states = states
        currentCountdown = null
        postedCountdown = null
        dismissedDeadline = null
        observationJob = scope.launch { states.collect { render() } }
    }

    private fun render(force: Boolean = false) {
        val countdown = states?.value?.pauseCountdown()
        if (countdown != currentCountdown) {
            currentCountdown = countdown
            dismissedDeadline = null
        }
        val now = System.currentTimeMillis()
        val remaining = countdown?.remainingMillis(SystemClock.elapsedRealtime(), now) ?: 0L
        if (countdown == null || remaining <= 0L ||
            dismissedDeadline == countdown.deadlineElapsedRealtimeMillis ||
            !notifications.availability().notificationsEnabled) {
            notifications.cancel()
            postedCountdown = null
            return
        }
        if (!force && postedCountdown == countdown) return
        if (notifications.post(countdown, remaining, now)) postedCountdown = countdown
    }

    fun close() {
        context.unregisterReceiver(receiver)
        scope.cancel()
        notifications.cancel()
        states = null
    }
}
