package com.qurani.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.widget.RemoteViews

// Keeps recitation alive outside the app and shows the one-row player notification.
class PlaybackService : Service() {
    companion object {
        private const val CHANNEL = "playback"
        private const val ID = 16
        private const val TOGGLE = "com.qurani.app.TOGGLE"
        private const val CLOSE = "com.qurani.app.CLOSE"
        const val SHOW_PLAYER = "show_player"

        // The player lives in the ViewModel of the single activity.
        var vm: PlayerViewModel? = null
        private var instance: PlaybackService? = null

        fun sync(context: Context) {
            val running = instance
            val active = vm?.ayahs?.isNotEmpty() == true
            when {
                running != null -> if (active) running.show() else running.finish()
                active -> try {
                    val intent = Intent(context, PlaybackService::class.java)
                    if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
                    else context.startService(intent)
                } catch (e: IllegalStateException) {
                    // The system refused a start from the background.
                }
            }
        }
    }

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL, "التلاوة", NotificationManager.IMPORTANCE_LOW)
            )
        }
        // Keeps the pause between ayahs running while the screen is off.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "qurani:playback")
            .apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // A foreground start must always reach startForeground, even to stop at once.
        show()
        when (intent?.action) {
            TOGGLE -> vm?.togglePlay()
            CLOSE -> vm?.closeFromNotification()
        }
        if (vm?.ayahs?.isNotEmpty() != true) finish()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        wakeLock?.release()
        instance = null
        super.onDestroy()
    }

    private fun finish() {
        instance = null
        stopForeground(true)
        stopSelf()
    }

    private fun show() {
        instance = this
        startForeground(ID, build())
        if (vm?.isPlaying == true) wakeLock?.acquire() else wakeLock?.release()
    }

    private fun action(name: String): PendingIntent = PendingIntent.getService(
        this, 0, Intent(this, PlaybackService::class.java).setAction(name),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun build(): Notification {
        val model = vm
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
        val dark = when (model?.themeMode) {
            PlayerViewModel.THEME_LIGHT, PlayerViewModel.THEME_MIXED -> false
            PlayerViewModel.THEME_DARK -> true
            else -> night
        }
        val icon = (if (dark) 0xFF8FD49A else 0xFF1B5E20).toInt()
        val danger = (if (dark) 0xFFF2B8B5 else 0xFFB3261E).toInt()
        val ink = (if (dark) 0xFFE8ECE6 else 0xFF1A1A1A).toInt()
        val playing = model?.isPlaying == true

        val views = RemoteViews(packageName, R.layout.notification_player).apply {
            // Each slot has its own background; the two 2dp divider views stay
            // transparent so the notification card shows through as real gaps.
            setInt(R.id.close, "setBackgroundResource",
                if (dark) R.drawable.notif_slot_start_dark else R.drawable.notif_slot_start_light)
            setInt(R.id.title, "setBackgroundResource",
                if (dark) R.drawable.notif_slot_mid_dark else R.drawable.notif_slot_mid_light)
            setInt(R.id.play, "setBackgroundResource",
                if (dark) R.drawable.notif_slot_end_dark else R.drawable.notif_slot_end_light)
            setInt(R.id.close_icon, "setBackgroundResource",
                if (dark) R.drawable.notif_circle_dark else R.drawable.notif_circle_light)
            setInt(R.id.close_icon, "setColorFilter", danger)
            setInt(R.id.play_icon, "setBackgroundResource",
                if (dark) R.drawable.notif_circle_dark else R.drawable.notif_circle_light)
            setInt(R.id.play_icon, "setColorFilter", icon)
            setImageViewResource(R.id.play_icon,
                if (playing) R.drawable.ic_pause else R.drawable.ic_play)
            setContentDescription(R.id.play, if (playing) "إيقاف مؤقت" else "تشغيل")
            setTextViewText(R.id.title, model?.sourceTitle ?: "")
            setTextColor(R.id.title, ink)
            setOnClickPendingIntent(R.id.close, action(CLOSE))
            setOnClickPendingIntent(R.id.play, action(TOGGLE))
            setOnClickPendingIntent(R.id.title, PendingIntent.getActivity(
                this@PlaybackService, 0,
                Intent(this@PlaybackService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(SHOW_PLAYER, true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            ))
        }

        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        // Only a custom content view: no big view and no actions, so nothing expands.
        return builder
            .setCustomContentView(views)
            .setSmallIcon(R.drawable.ic_book)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
    }
}
