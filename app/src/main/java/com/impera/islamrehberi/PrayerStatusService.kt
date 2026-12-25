package com.impera.islamrehberi

import android.app.*
import android.content.*
import android.os.*
import androidx.core.app.NotificationCompat
import java.text.SimpleDateFormat
import java.util.*

class PrayerStatusService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val channelId = "prayer_status"
    private val tick = object : Runnable {
        override fun run() {
            updateNotification()
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "Sonraki namaz vakti", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Sıradaki namaz vaktine kalan süre"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        startForeground(731, buildNotification())
        handler.post(tick)
    }

    private fun nextPrayer(): Pair<String, Long>? {
        val raw = getSharedPreferences("prayer_data", MODE_PRIVATE).getString("times", null) ?: return null
        val now = System.currentTimeMillis()
        return raw.split("|").mapNotNull { item ->
            val parts = item.split(",")
            if (parts.size != 2) return@mapNotNull null
            val hm = parts[1].split(":")
            if (hm.size != 2) return@mapNotNull null
            val c = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hm[0].toInt())
                set(Calendar.MINUTE, hm[1].toInt())
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
            parts[0] to c.timeInMillis
        }.minByOrNull { it.second }
    }

    private fun buildNotification(): Notification {
        val next = nextPrayer()
        val line = if (next == null) "Namaz vakitleri internetten bekleniyor" else {
            val seconds = ((next.second - System.currentTimeMillis()).coerceAtLeast(0L) / 1000L)
            val remain = String.format(Locale.getDefault(), "%02d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60)
            "${next.first} vaktine $remain kaldı"
        }
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("İslam Rehberi • Namaz vakitleri")
            .setContentText(line)
            .setStyle(NotificationCompat.BigTextStyle().bigText(line))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(731, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?) = null
    override fun onDestroy() { handler.removeCallbacks(tick); super.onDestroy() }
}
