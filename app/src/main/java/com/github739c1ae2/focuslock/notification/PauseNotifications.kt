package com.github739c1ae2.focuslock.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.github739c1ae2.focuslock.MainActivity
import com.github739c1ae2.focuslock.R
import com.github739c1ae2.focuslock.engine.PauseCountdown
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class PauseNotificationAvailability(
    val notificationsEnabled: Boolean,
    val promotedEnabled: Boolean,
)

/** 通知平台能力和界面授权入口共用的刷新信号。 */
@Singleton
class PauseNotifications @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    companion object {
        const val CHANNEL_ID = "pause_countdown"
        const val NOTIFICATION_ID = 1001
        const val ACTION_DISMISSED = "com.github739c1ae2.focuslock.PAUSE_NOTIFICATION_DISMISSED"
        const val EXTRA_DEADLINE = "pause_deadline"
    }

    private val manager = context.getSystemService(NotificationManager::class.java)
    private val compatManager = NotificationManagerCompat.from(context)
    private val refreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val refreshRequests = refreshEvents.asSharedFlow()

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.pause_notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW,
                ).apply {
                    description = context.getString(R.string.pause_notification_channel_description)
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                }
            )
        }
    }

    fun availability(): PauseNotificationAvailability {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val channelEnabled = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
        return PauseNotificationAvailability(
            notificationsEnabled = permissionGranted && compatManager.areNotificationsEnabled() && channelEnabled,
            promotedEnabled = Build.VERSION.SDK_INT < 36 || manager.canPostPromotedNotifications(),
        )
    }

    fun refresh() {
        refreshEvents.tryEmit(Unit)
    }

    fun settingsIntent(): Intent = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
            if (compatManager.areNotificationsEnabled()) {
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, CHANNEL_ID)
            } else {
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", context.packageName, null))
    }

    fun promotedSettingsIntent(): Intent = if (Build.VERSION.SDK_INT >= 36) {
        Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else settingsIntent()

    internal fun buildNotification(countdown: PauseCountdown, remainingMillis: Long, nowMillis: Long): Notification {
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            MainActivity.homeIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // 每次暂停拥有独立的 PendingIntent，旧通知的移除回调不能影响新暂停。
        val deleteIntent = PendingIntent.getBroadcast(
            context,
            countdown.deadlineElapsedRealtimeMillis.hashCode(),
            Intent(ACTION_DISMISSED)
                .setPackage(context.packageName)
                .putExtra(EXTRA_DEADLINE, countdown.deadlineElapsedRealtimeMillis),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_pause_notification)
            .setContentTitle(context.getString(R.string.pause_notification_title))
            .setContentText(context.getString(R.string.pause_notification_text))
            .setContentIntent(contentIntent)
            .setDeleteIntent(deleteIntent)
            .setWhen(nowMillis + remainingMillis)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            // 避免 setSilent 隐式分组，让倒计时保持独立通知。
            // Android 8+ 通过静默渠道控制提醒，旧系统使用低优先级和空提醒参数。
            .setDefaults(0)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setTimeoutAfter(remainingMillis)
            .apply {
                if (Build.VERSION.SDK_INT >= 36) setRequestPromotedOngoing(true)
            }
        val notification = builder.build()
        if (Build.VERSION.SDK_INT == 36 && !notification.hasPromotableCharacteristics()) {
            // Android 16 早期版本要求请求 colorized，后续版本更改了这项资格规则。
            // 由平台自身判断资格，仅在旧规则下采用此兼容设置。
            val legacyNotification = builder.setColorized(true).build()
            if (legacyNotification.hasPromotableCharacteristics()) return legacyNotification
        }
        return notification
    }

    @SuppressLint("MissingPermission") // 每次发布前重新检查运行时权限及渠道状态。
    fun post(countdown: PauseCountdown, remainingMillis: Long, nowMillis: Long): Boolean {
        return availability().notificationsEnabled && try {
            compatManager.notify(NOTIFICATION_ID, buildNotification(countdown, remainingMillis, nowMillis))
            true
        } catch (_: SecurityException) {
            // 检查后权限仍可能被系统撤回，通知不可用不能中断锁定引擎。
            false
        }
    }

    fun cancel() {
        compatManager.cancel(NOTIFICATION_ID)
    }
}
