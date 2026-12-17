package com.jhotpot.alarm

import android.app.*
import android.content.*
import android.media.*
import android.net.Uri
import android.os.*
import android.provider.Settings

const val SNOOZE = 1000000

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val list = c.load()
        if (i.action != null) { list.forEach { c.set(it) }; return }
        val ring = Intent(c, RingService::class.java)
        if (i.getBooleanExtra("snoozed", false)) ring.putExtras(i)
        else {
            val a = list.find { it.id == i.getIntExtra("id", 0) && it.on } ?: return
            ring.putExtra("id", a.id).putExtra("g", a.group).putExtra("v", a.vib)
                .putExtra("l", a.label).putExtra("s", a.snooze).putExtra("snd", a.sound)
            if (a.daily) c.set(a) else if (a.del) list.remove(a) else a.on = false
            c.save(list)
        }
        c.startForegroundService(ring)
    }
}

class RingService : Service() {
    companion object { var ringing = false; var snooze = 5; var label = ""; var group = 0 }
    private var player: MediaPlayer? = null
    private var data = Intent()
    private val handler = Handler(Looper.getMainLooper())
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, sid: Int): Int {
        when (i?.action) {
            "stop" -> stopSelf()
            "snooze" -> {
                val next = Intent(this, AlarmReceiver::class.java).putExtras(data).putExtra("snoozed", true)
                exact(System.currentTimeMillis() + (i?.getIntExtra("m", snooze) ?: snooze) * 60000L,
                    SNOOZE + data.getIntExtra("id", 0), next)
                stopSelf()
            }
            "all" -> { stopGroup(data.getIntExtra("g", 0)); stopSelf() }
            else -> if (i != null) ring(i)
        }
        return START_NOT_STICKY
    }

    private fun stopGroup(g: Int) {
        val list = load()
        val soon = System.currentTimeMillis() + 12 * 3600000L
        list.filter { it.group == g }.forEach { a ->
            cancel(SNOOZE + a.id)
            if (a.on && a.next() < soon) {
                if (a.daily) a.skip = a.next() else { a.on = false; if (a.del) list.remove(a) }
                set(a)
            }
        }
        save(list)
    }

    private fun ring(i: Intent) {
        data = i; ringing = true; group = i.getIntExtra("g", 0)
        snooze = i.getIntExtra("s", 5); label = i.getStringExtra("l").orEmpty()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("alarm", "Alarm", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) })
        val open = PendingIntent.getActivity(this, 1, Intent(this, RingActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        fun action(name: String, label: String, code: Int) = Notification.Action.Builder(null, label,
            PendingIntent.getService(this, code, Intent(this, RingService::class.java).setAction(name),
                PendingIntent.FLAG_IMMUTABLE)).build()
        val note = Notification.Builder(this, "alarm")
            .setSmallIcon(R.drawable.ic_stat).setContentTitle("Alarm ringing")
            .setCategory(Notification.CATEGORY_ALARM).setContentIntent(open).setFullScreenIntent(open, true)
            .addAction(action("stop", "Dismiss", 3))
            .setOngoing(true)
        if (snooze > 0) note.addAction(action("snooze", "Snooze", 2))
        startForeground(1, note.build())
        silence()
        val custom = i.getStringExtra("snd").orEmpty()
        for (uri in listOf(if (custom.isEmpty()) Settings.System.DEFAULT_ALARM_ALERT_URI else Uri.parse(custom),
                Settings.System.DEFAULT_ALARM_ALERT_URI, Settings.System.DEFAULT_RINGTONE_URI)) {
            val m = MediaPlayer()
            try {
                m.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
                m.setDataSource(this, uri); m.isLooping = true
                m.setWakeMode(this, PowerManager.PARTIAL_WAKE_LOCK)
                m.prepare(); m.start(); player = m
                break
            } catch (e: Exception) { m.release() }
        }
        if (i.getBooleanExtra("v", true)) getSystemService(Vibrator::class.java).vibrate(
            VibrationEffect.createWaveform(longArrayOf(0, 600, 400), 0),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ stopSelf() }, 10 * 60000L)
    }

    private fun silence() {
        player?.release(); player = null
        getSystemService(Vibrator::class.java).cancel()
    }
    override fun onDestroy() { ringing = false; handler.removeCallbacksAndMessages(null); silence() }
}
