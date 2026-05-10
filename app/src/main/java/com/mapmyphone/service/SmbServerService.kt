package com.mapmyphone.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.mapmyphone.MainActivity
import com.mapmyphone.R
import com.mapmyphone.smb.SmbServerEngine

class SmbServerService : Service() {

    companion object {
        const val ACTION_START = "ACTION_START"
        const val ACTION_STOP = "ACTION_STOP"
        const val EXTRA_URI = "EXTRA_URI"
        const val EXTRA_IP = "EXTRA_IP"
        const val NOTIFICATION_ID = 1
        const val CHANNEL_ID = "smb_server_channel"
    }

    private var engine: SmbServerEngine? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val uriString = intent.getStringExtra(EXTRA_URI) ?: return START_NOT_STICKY
                val ip = intent.getStringExtra(EXTRA_IP) ?: "?"
                val uri = Uri.parse(uriString)
                startEngine(uri, ip)
            }
            ACTION_STOP -> {
                stopEngine()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startEngine(uri: Uri, ip: String) {
        engine = SmbServerEngine(this, uri)
        engine?.start()
        startForegroundNotification(ip, engine?.port ?: 8080)
    }

    private fun stopEngine() {
        engine?.stop()
        engine = null
    }

    private fun startForegroundNotification(ip: String, port: Int) {
        val channel = NotificationChannel(CHANNEL_ID, "WebDAV Server", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val stopIntent = Intent(this, SmbServerService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(this, 0, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val address = if (port == 80) "http://$ip/" else "http://$ip:$port/"
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_share)
            .setContentTitle("WebDAV Server running")
            .setContentText("Connect: $address")
            .setContentIntent(openPending)
            .addAction(android.R.drawable.ic_delete, "Stop", stopPending)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        stopEngine()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
