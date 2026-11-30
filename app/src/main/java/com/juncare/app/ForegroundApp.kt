package com.juncare.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process

/**
 * 지금 화면에 켜져 있는 앱 알아내기 ("사용 정보 접근" 권한 필요).
 * 숨길 앱 목록에 있는 앱이 켜지면 화면 위 강아지를 숨기는 데 씁니다.
 */
object ForegroundApp {
    private var lastPkg: String? = null
    private var lastQuery = 0L

    @Suppress("DEPRECATION")
    fun hasAccess(c: Context): Boolean {
        val ops = c.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        } else {
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** 바탕화면(런처) 앱 목록 */
    @Suppress("DEPRECATION")
    fun launchers(c: Context): Set<String> {
        val home = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_HOME)
        return c.packageManager.queryIntentActivities(home, 0)
            .map { it.activityInfo.packageName }
            .toSet()
    }

    @Suppress("DEPRECATION")
    fun current(c: Context): String? {
        if (!hasAccess(c)) return null
        val usm = c.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val from = if (lastQuery == 0L) now - 60 * 60_000L else lastQuery - 2000L
        val events = usm.queryEvents(from, now)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) lastPkg = e.packageName
        }
        lastQuery = now
        return lastPkg
    }
}
