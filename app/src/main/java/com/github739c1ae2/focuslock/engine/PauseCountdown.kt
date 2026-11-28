package com.github739c1ae2.focuslock.engine

/** 通知使用稳定的截止时间，不随引擎每秒更新剩余时间而重新发布。 */
data class PauseCountdown(
    val deadlineElapsedRealtimeMillis: Long,
    val sessionEndTimeMillis: Long,
) {
    fun remainingMillis(elapsedRealtimeMillis: Long, wallTimeMillis: Long): Long =
        minOf(
            deadlineElapsedRealtimeMillis - elapsedRealtimeMillis,
            sessionEndTimeMillis - wallTimeMillis,
        ).coerceAtLeast(0L)
}

fun EngineState.pauseCountdown(): PauseCountdown? {
    val state = this as? EngineState.InSession ?: return null
    val paused = state.sessionState as? SessionState.Paused ?: return null
    return PauseCountdown(paused.deadlineElapsedRealtimeMillis, state.session.endTimeMillis)
}
