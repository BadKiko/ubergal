package ru.badkiko.ubergal

import android.app.*
import android.content.*
import android.media.*
import android.net.Uri
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.*
import java.time.ZonedDateTime

object AlarmEngine {
    const val FIRE = "ru.badkiko.ubergal.FIRE"
    const val SNOOZE_FIRE = "ru.badkiko.ubergal.SNOOZE_FIRE"
    const val STOP = "ru.badkiko.ubergal.STOP"
    const val SNOOZE = "ru.badkiko.ubergal.SNOOZE"
    private const val NEXT = 10
    private const val SNOOZE_ID = 11
    private fun manager(c: Context) = c.getSystemService(AlarmManager::class.java)
    fun allowed(c: Context) = Build.VERSION.SDK_INT < 31 || manager(c).canScheduleExactAlarms()
    private fun fire(c: Context, snooze: Boolean) = PendingIntent.getBroadcast(
        c, if (snooze) SNOOZE_ID else NEXT,
        Intent(c, AlarmReceiver::class.java).setAction(if (snooze) SNOOZE_FIRE else FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    private fun show(c: Context) = PendingIntent.getActivity(c, 12, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun schedule(c: Context, p: Plan) {
        val manager = manager(c)
        manager.cancel(fire(c, false))
        if (!p.workEnabled && !p.freeEnabled) manager.cancel(fire(c, true))
        val next = p.nextAlarm() ?: return
        if (!allowed(c)) return
        runCatching { manager.setAlarmClock(AlarmManager.AlarmClockInfo(next.toInstant().toEpochMilli(), show(c)), fire(c, false)) }
    }
    fun snooze(c: Context) {
        if (allowed(c)) runCatching {
            manager(c).setAlarmClock(AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 5 * 60_000L, show(c)), fire(c, true))
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            AlarmEngine.FIRE, AlarmEngine.SNOOZE_FIRE -> {
                context.startForegroundService(Intent(context, RingService::class.java))
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        AlarmEngine.schedule(context, Store(context).read())
                        UberWidget().updateAll(context)
                    } finally { pending.finish() }
                }
            }
        }
    }
}
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                AlarmEngine.schedule(context, Store(context).read())
                UberWidget().updateAll(context)
            } finally { pending.finish() }
        }
    }
}

class RingService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var started = false
    private val handler = Handler(Looper.getMainLooper())
    private val timeout = Runnable { stopSelf() }
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            AlarmEngine.STOP -> { stopSelf(); return START_NOT_STICKY }
            AlarmEngine.SNOOZE -> { AlarmEngine.snooze(this); stopSelf(); return START_NOT_STICKY }
        }
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ring", "Будильник", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Активный сигнал будильника"
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        val open = PendingIntent.getActivity(this, 21, Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun control(action: String, request: Int) = PendingIntent.getService(this, request, Intent(this, RingService::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, "ring")
            .setSmallIcon(R.drawable.icon_mono)
            .setContentTitle("Пора вставать!")
            .setContentText("Будильник UberGal")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true).setContentIntent(open).setFullScreenIntent(open, true)
            .addAction(0, "Ещё 5 мин", control(AlarmEngine.SNOOZE, 22))
            .addAction(0, "Выключить", control(AlarmEngine.STOP, 23))
            .build()
        startForeground(37, notification)
        if (!started) {
            started = true
            handler.postDelayed(timeout, 10 * 60_000L)
            scope.launch {
                val p = Store(this@RingService).read()
                val defaultUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                fun play(uri: Uri): MediaPlayer {
                    val m = MediaPlayer()
                    try {
                        m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                        m.setDataSource(this@RingService, uri)
                        m.isLooping = true
                        m.setWakeMode(this@RingService, PowerManager.PARTIAL_WAKE_LOCK)
                        m.prepare()
                        m.start()
                        return m
                    } catch (e: Exception) { m.release(); throw e }
                }
                player = runCatching { play(if (p.ringtone.isBlank()) defaultUri else Uri.parse(p.ringtone)) }
                    .recoverCatching { play(defaultUri) }.getOrNull()
                if (p.vibrate) {
                    vibrator = if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator else {
                        @Suppress("DEPRECATION")
                        getSystemService(Vibrator::class.java)
                    }
                    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 700, 500, 700, 1000), 0))
                }
            }
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        scope.cancel()
        handler.removeCallbacks(timeout)
        player?.release()
        vibrator?.cancel()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
