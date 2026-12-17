package com.jhotpot.alarm

import android.app.*
import android.content.*
import org.json.*
import java.io.File
import java.util.Calendar

data class Alarm(val id: Int, val group: Int, val min: Int, val daily: Boolean, var on: Boolean,
    val vib: Boolean, val snooze: Int, val del: Boolean, val sound: String, var skip: Long = 0,
    val days: Int = 127, val label: String = "") {
    fun time(): String = "%d:%02d %s".format((min / 60 + 11) % 12 + 1, min % 60, if (min < 720) "AM" else "PM")
    fun next(): Long {
        val base = maxOf(System.currentTimeMillis(), skip)
        val c = Calendar.getInstance().apply {
            timeInMillis = base
            set(Calendar.HOUR_OF_DAY, min / 60); set(Calendar.MINUTE, min % 60)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= base) c.add(Calendar.DATE, 1)
        while (daily && days != 0 && days and (1 shl (c.get(Calendar.DAY_OF_WEEK) - 1)) == 0) c.add(Calendar.DATE, 1)
        return c.timeInMillis
    }
    fun json() = JSONObject().put("id", id).put("g", group).put("m", min).put("d", daily).put("on", on)
        .put("v", vib).put("s", snooze).put("del", del).put("snd", sound).put("skip", skip).put("days", days).put("l", label)
}

fun Context.safe(): Context = createDeviceProtectedStorageContext()
fun Context.prefs(): SharedPreferences = safe().getSharedPreferences("a", 0)
fun Context.wallpaper() = File(safe().filesDir, "wall")

fun Context.load(): MutableList<Alarm> {
    val a = JSONArray(prefs().getString("list", "[]"))
    return MutableList(a.length()) {
        val o = a.getJSONObject(it)
        Alarm(o.getInt("id"), o.getInt("g"), o.getInt("m"), o.getBoolean("d"), o.getBoolean("on"),
            o.getBoolean("v"), o.getInt("s"), o.getBoolean("del"), o.getString("snd"), o.optLong("skip"), o.optInt("days", 127), o.optString("l"))
    }
}
fun Context.save(list: List<Alarm>) {
    prefs().edit().putString("list", JSONArray(list.map { it.json() }).toString()).commit()
}

fun Context.pending(code: Int, i: Intent = Intent(this, AlarmReceiver::class.java)): PendingIntent =
    PendingIntent.getBroadcast(this, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

fun Context.exact(at: Long, code: Int, i: Intent) {
    val show = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    try {
        getSystemService(AlarmManager::class.java).setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pending(code, i))
    } catch (e: SecurityException) {
        android.widget.Toast.makeText(this, "Please allow exact alarms", 1).show()
    }
}
fun Context.cancel(code: Int) = getSystemService(AlarmManager::class.java).cancel(pending(code))
fun Context.set(a: Alarm) {
    if (a.on) exact(a.next(), a.id, Intent(this, AlarmReceiver::class.java).putExtra("id", a.id))
    else cancel(a.id)
}
