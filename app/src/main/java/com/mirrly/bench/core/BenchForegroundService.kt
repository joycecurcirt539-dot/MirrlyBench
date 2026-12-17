package com.mirrly.bench.core

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.mirrly.bench.MainActivity
import com.mirrly.bench.R

class BenchForegroundService : Service() {

    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        val label = intent?.getStringExtra(EXTRA_LABEL) ?: "Benchmark"
        val requestedMs = intent?.getLongExtra(EXTRA_WAKE_TIMEOUT_MS, DEFAULT_WAKE_MS) ?: DEFAULT_WAKE_MS
        val timeoutMs = requestedMs.coerceIn(60_000L, MAX_WAKE_MS)
        val notif = buildNotification(label)
        startForeground(NOTIF_ID, notif)

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (wakeLock == null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MirrlyBench::RunLock")
        }
        wakeLock?.acquire(timeoutMs)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        serviceActive.set(false)
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID)
        }
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        getString(R.string.channel_bench),
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }

    private fun buildNotification(text: String): Notification {
        val pi = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("MirrlyBench")
            .setContentText(text)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "mirrly_bench_run"
        private const val NOTIF_ID = 7041
        private const val EXTRA_LABEL = "label"
        private const val EXTRA_WAKE_TIMEOUT_MS = "wake_timeout_ms"
        private const val DEFAULT_WAKE_MS = 15 * 60 * 1000L
        private const val MAX_WAKE_MS = 6 * 60 * 60 * 1000L
        private val serviceActive = java.util.concurrent.atomic.AtomicBoolean(false)

        fun start(context: Context, label: String, wakeTimeoutMs: Long = DEFAULT_WAKE_MS) {
            serviceActive.set(true)
            val intent = Intent(context, BenchForegroundService::class.java)
                .putExtra(EXTRA_LABEL, label)
                .putExtra(EXTRA_WAKE_TIMEOUT_MS, wakeTimeoutMs.coerceIn(60_000L, MAX_WAKE_MS))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun updateProgress(context: Context, label: String) {
            if (!serviceActive.get()) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val pi = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, CHANNEL_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }
            val notif = builder
                .setContentTitle("MirrlyBench")
                .setContentText(label)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true)
                .build()
            if (serviceActive.get()) {
                nm.notify(NOTIF_ID, notif)
            }
        }

        fun stop(context: Context) {
            serviceActive.set(false)
            runCatching {
                context.stopService(Intent(context, BenchForegroundService::class.java))
            }
            runCatching {
                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.cancel(NOTIF_ID)
            }
        }
    }
}
