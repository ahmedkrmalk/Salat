package com.salatiplus.app.alarms

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.salatiplus.app.MainActivity

class AdhanService : Service() {
    private var player: MediaPlayer? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prayer = intent?.getStringExtra("prayer") ?: "الصلاة"
        val pre = intent?.getBooleanExtra("preAlert", false) ?: false
        AlarmScheduler.createChannel(this)
        val stop = PendingIntent.getService(this, 7001, Intent(this, AdhanService::class.java).setAction("STOP"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open = PendingIntent.getActivity(this, 7002, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = if (pre) "اقترب موعد صلاة $prayer" else "حان الآن موعد صلاة $prayer"
        val notification = NotificationCompat.Builder(this, AlarmScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title)
            .setContentText(if (pre) "باقي 15 دقيقة على الصلاة" else "حي على الصلاة")
            .setCategory(NotificationCompat.CATEGORY_ALARM).setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true).setContentIntent(open)
            .addAction(android.R.drawable.ic_media_pause, "إيقاف التنبيه", stop).build()
        startForeground(5001, notification)
        if (intent?.action == "STOP") { stopAlarm(); return START_NOT_STICKY }
        playAlarmTone(pre)
        return START_NOT_STICKY
    }
    private fun playAlarmTone(preAlert: Boolean) {
        try {
            player?.release()
            val type = if (preAlert) RingtoneManager.TYPE_NOTIFICATION else RingtoneManager.TYPE_ALARM
            val saved = getSharedPreferences("salati_settings", MODE_PRIVATE).getString("adhan_uri", null)
            val customUri = if (!preAlert && !saved.isNullOrBlank()) android.net.Uri.parse(saved) else null
            val uri = customUri ?: RingtoneManager.getDefaultUri(type) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            player = MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(if (preAlert) AudioAttributes.USAGE_NOTIFICATION else AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@AdhanService, uri)
                isLooping = !preAlert
                setOnPreparedListener { it.start() }
                if (preAlert) setOnCompletionListener { stopAlarm() }
                prepareAsync()
            }
        } catch (_: Exception) { }
    }
    private fun stopAlarm() {
        try { player?.stop() } catch (_: Exception) { }
        player?.release(); player = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onDestroy() { try { player?.release() } catch (_: Exception) { }; player = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
