package com.smusic.app.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.smusic.app.AppLog
import com.smusic.app.CrashLogger
import com.smusic.app.MainActivity
import com.smusic.app.R

/**
 * 播放服务（Media3 MediaSessionService）。
 *
 * 关键修复（v3.2-beta）：使用 Context.startForegroundService() 启动后，系统要求服务在极短时间内
 * 调用 startForeground()，否则会抛 ForegroundServiceDidNotStartInTimeException 直接导致进程闪退。
 * Media3 只有在播放真正进入「进行中」状态时才提升为前台，一旦网络慢、解析/缓冲时间长，
 * 就会在 10~30 秒后触发系统崩溃。因此这里在 onCreate 里立即用占位通知调用 startForeground()，
 * 并让 Media3 后续更新同一个通知 ID（1001）与同一个通知渠道，彻底消除该闪退。
 */
@UnstableApi
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    @Volatile
    private var promoted = false

    override fun onCreate() {
        super.onCreate()
        AppLog.log("service", "PlaybackService.onCreate")
        try {
            ensureChannel()
            promoteToForeground()

            val provider = DefaultMediaNotificationProvider.Builder(this)
                .setNotificationId(NOTIFICATION_ID)
                .setChannelId(CHANNEL_ID)
                .build()
            provider.setSmallIcon(R.drawable.ic_notification)
            setMediaNotificationProvider(provider)

            val basePlayer = PlayerManager.player
            val forwardingPlayer = object : ForwardingPlayer(basePlayer) {
                override fun seekToNext() {
                    PlayerManager.next()
                }

                override fun seekToNextMediaItem() {
                    PlayerManager.next()
                }

                override fun seekToPrevious() {
                    PlayerManager.previous()
                }

                override fun seekToPreviousMediaItem() {
                    PlayerManager.previous()
                }

                override fun getAvailableCommands(): Player.Commands {
                    return super.getAvailableCommands().buildUpon()
                        .add(Player.COMMAND_SEEK_TO_NEXT)
                        .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                        .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                        .build()
                }
            }

            session = MediaSession.Builder(this, forwardingPlayer).build()
            AppLog.log("service", "MediaSession 已创建")
        } catch (t: Throwable) {
            // 播放服务初始化失败不能让整个进程崩溃，记录日志后停止服务
            AppLog.log("service", "PlaybackService 初始化失败: ${t.stackTraceToString()}")
            CrashLogger.saveNonFatal("playback-service", t)
            stopSelf()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return try {
            if (session == null) {
                AppLog.log("service", "onStartCommand 时 session 为空，停止服务")
                stopSelf()
                return START_NOT_STICKY
            }
            // 若还没提升为前台，先补一次，避免 ForegroundServiceDidNotStartInTimeException
            if (!promoted) runCatching { promoteToForeground() }
            super.onStartCommand(intent, flags, startId)
        } catch (t: Throwable) {
            AppLog.log("service", "onStartCommand 异常: ${t.stackTraceToString()}")
            CrashLogger.saveNonFatal("playback-service-start", t)
            stopSelf()
            START_NOT_STICKY
        }
    }

    /** 始终允许 Media3 将本服务保持在前台（暂停时也保留通知），避免系统判定未及时进入前台。 */
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        try {
            super.onUpdateNotification(session, true)
            promoted = true
        } catch (t: Throwable) {
            AppLog.log("service", "onUpdateNotification 异常: ${t.message}")
            runCatching { super.onUpdateNotification(session, startInForegroundRequired) }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        AppLog.log("service", "前台服务超时（startId=$startId），主动停止")
        stopSelf()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        runCatching {
            val player = PlayerManager.player
            if (!player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
                stopSelf()
            }
        }.onFailure {
            AppLog.log("service", "onTaskRemoved: ${it.message}")
            stopSelf()
        }
    }

    override fun onDestroy() {
        AppLog.log("service", "PlaybackService.onDestroy")
        runCatching { session?.release() }
        session = null
        super.onDestroy()
    }

    // ── 前台通知占位 ─────────────────────────────────────

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "播放控制",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "显示正在播放的歌曲与播放控制按钮"
                    setShowBadge(false)
                    setSound(null, null)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun promoteToForeground() {
        val notification = buildPlaceholderNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        )
        promoted = true
        AppLog.log("service", "已调用 startForeground（占位通知）")
    }

    private fun buildPlaceholderNotification(): Notification {
        val launch = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            this,
            0,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("S-Music")
            .setContentText("正在准备播放…")
            .setContentIntent(pending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .build()
    }

    companion object {
        /** 与 Media3 DefaultMediaNotificationProvider 默认通知 ID / 渠道保持一致，方便其原地更新。 */
        const val NOTIFICATION_ID = 1001
        const val CHANNEL_ID = "default_channel_id"
    }
}
