package com.juncare.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {
    private val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    const val MIN = 60_000L

    /** 모든 약의 다음 알림을 다시 예약 (앱 실행·재부팅 때) */
    fun scheduleAll(c: Context) {
        for (m in Store.meds(c)) for (t in m.times) scheduleDaily(c, m, t)
    }

    fun scheduleDaily(c: Context, m: Med, time: String) {
        setAlarm(c, dueCode(m.id, time), nextOccurrence(time), dueIntent(c, m.id, time))
    }

    fun cancelMed(c: Context, m: Med) {
        val am = c.getSystemService(AlarmManager::class.java)
        for (t in m.times) {
            val pi = PendingIntent.getBroadcast(c, dueCode(m.id, t), dueIntent(c, m.id, t), FLAGS)
            am.cancel(pi)
        }
    }

    private fun dueCode(medId: String, time: String): Int = ("due|$medId|$time").hashCode()

    fun setAlarm(c: Context, code: Int, at: Long, intent: Intent) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = PendingIntent.getBroadcast(c, code, intent, FLAGS)
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            // 정확한 알람 권한이 없으면 몇 분 늦을 수 있는 방식으로 예약
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun canExact(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        return c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
    }

    /** "08:00" → 다음에 돌아오는 그 시각 */
    fun nextOccurrence(time: String): Long {
        val parts = time.split(":")
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, parts[0].toInt())
        cal.set(Calendar.MINUTE, parts[1].toInt())
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis() + 1000) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun dueIntent(c: Context, medId: String, time: String): Intent =
        Intent(c, AlarmReceiver::class.java)
            .putExtra("type", "due")
            .putExtra("medId", medId)
            .putExtra("time", time)

    fun keyIntent(c: Context, type: String, key: String, stage: Int): Intent =
        Intent(c, AlarmReceiver::class.java)
            .putExtra("type", type)
            .putExtra("key", key)
            .putExtra("stage", stage)

    /** "HH:mm" 형식으로 맞추기. 잘못된 형식이면 null */
    fun normalizeTime(raw: String): String? {
        val m = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$").find(raw.trim()) ?: return null
        val h = m.groupValues[1].toInt()
        val mm = m.groupValues[2]
        return String.format("%02d:%s", h, mm)
    }
}
