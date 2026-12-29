package com.gozcu.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class AlarmService : Service() {

    private var player: MediaPlayer? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel("gozcu_ch", "GÖZCÜ Alarm", NotificationManager.IMPORTANCE_HIGH)
            getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
        val notif: Notification = NotificationCompat.Builder(this, "gozcu_ch")
            .setContentTitle("GÖZCÜ Aktif")
            .setContentText("Güvenlik izleme servisi çalışıyor.")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .build()
        startForeground(101, notif)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "PLAY_SIREN" -> {
                val option = intent.getIntExtra("sound_option", 0)
                startSiren(option)
            }
            "STOP_SIREN" -> stopSiren()
        }
        return START_STICKY
    }

    private fun startSiren(option: Int) {
        stopSiren()
        val uri = when (option) {
            1 -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            2 -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            else -> RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)

        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        audioManager.setStreamVolume(AudioManager.STREAM_ALARM, maxVol, 0)

        player = MediaPlayer().apply {
            setDataSource(this@AlarmService, uri)
            setAudioStreamType(AudioManager.STREAM_ALARM)
            isLooping = true
            prepare()
            start()
        }
    }

    private fun stopSiren() {
        player?.runCatching {
            stop()
            release()
        }
        player = null
    }

    override fun onDestroy() {
        stopSiren()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
