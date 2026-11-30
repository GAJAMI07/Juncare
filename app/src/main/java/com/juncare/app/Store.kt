package com.juncare.app

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** 약 하나: 이름과 하루 중 먹는 시간들("08:00" 형식) */
data class Med(val id: String, val name: String, val times: List<String>)

/** 아직 처리(먹였어요/건너뛰기)되지 않은 약 알림 */
data class Pending(
    val key: String,
    val medId: String,
    val medName: String,
    val timeLabel: String,
    val due: Long,
    val snoozeUntil: Long,
    val stage: Int
)

/**
 * v0.1 저장소. 폰 안(SharedPreferences)에만 저장하고 서버로 보내지 않습니다.
 */
object Store {
    private fun p(c: Context): SharedPreferences =
        c.getSharedPreferences("care", Context.MODE_PRIVATE)

    // ---------- 프로필 ----------
    fun name(c: Context): String = p(c).getString("name", "쭌") ?: "쭌"
    fun nickname(c: Context): String = p(c).getString("nickname", "") ?: ""
    fun honorific(c: Context): String = p(c).getString("honorific", "언니") ?: "언니"
    fun dogTone(c: Context): Boolean = p(c).getBoolean("dogTone", true)

    fun saveProfile(c: Context, name: String, nickname: String, honorific: String, dogTone: Boolean) {
        p(c).edit()
            .putString("name", name)
            .putString("nickname", nickname)
            .putString("honorific", honorific)
            .putBoolean("dogTone", dogTone)
            .apply()
    }

    // ---------- 화면 위 펫 설정 ----------
    fun overlayOn(c: Context): Boolean = p(c).getBoolean("overlayOn", false)
    fun setOverlayOn(c: Context, v: Boolean) = p(c).edit().putBoolean("overlayOn", v).apply()

    fun allowBelly(c: Context): Boolean = p(c).getBoolean("allowBelly", true)
    fun setAllowBelly(c: Context, v: Boolean) = p(c).edit().putBoolean("allowBelly", v).apply()

    fun allowSquish(c: Context): Boolean = p(c).getBoolean("allowSquish", true)
    fun setAllowSquish(c: Context, v: Boolean) = p(c).edit().putBoolean("allowSquish", v).apply()

    /** 강아지 크기 비율 (1.0 = 처음 크기) */
    fun petScale(c: Context): Float = p(c).getFloat("petScale", 0.67f)
    fun setPetScale(c: Context, v: Float) = p(c).edit().putFloat("petScale", v).apply()

    /** 강아지가 보이는 곳: "home"(바탕화면에서만) / "everywhere"(모든 앱, 숨길 앱 제외) */
    fun showWhere(c: Context): String = p(c).getString("showWhere", "home") ?: "home"
    fun setShowWhere(c: Context, v: String) = p(c).edit().putString("showWhere", v).apply()

    /** 강아지를 만질 수 있는 곳: "home" / "everywhere" */
    fun touchWhere(c: Context): String = p(c).getString("touchWhere", "home") ?: "home"
    fun setTouchWhere(c: Context, v: String) = p(c).edit().putString("touchWhere", v).apply()

    /** 고른 앱이 켜져 있을 때 강아지 숨기기 */
    fun hideInApps(c: Context): Boolean = p(c).getBoolean("hideInApps", true)
    fun setHideInApps(c: Context, v: Boolean) = p(c).edit().putBoolean("hideInApps", v).apply()

    /** 기본으로 숨기는 메신저·문자 앱 */
    val DEFAULT_HIDDEN: Set<String> = setOf(
        "com.kakao.talk",
        "com.samsung.android.messaging",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "jp.naver.line.android",
        "org.telegram.messenger",
        "com.facebook.orca",
        "com.instagram.android",
        "com.discord",
        "com.nhn.android.band"
    )

    fun hiddenApps(c: Context): Set<String> = p(c).getStringSet("hiddenApps", null) ?: DEFAULT_HIDDEN
    fun setHiddenApps(c: Context, v: Set<String>) = p(c).edit().putStringSet("hiddenApps", HashSet(v)).apply()

    /** 잔디밭 위젯: 강아지가 지금 잔디밭에 있는지, 위젯의 화면 위치(가로 중심, 픽셀) */
    fun dogInGarden(c: Context): Boolean = p(c).getBoolean("dogInGarden", true)
    fun setDogInGarden(c: Context, v: Boolean) = p(c).edit().putBoolean("dogInGarden", v).apply()
    fun gardenX(c: Context): Int = p(c).getInt("gardenX", -1)
    fun setGardenX(c: Context, v: Int) = p(c).edit().putInt("gardenX", v).apply()

    /** "먹였어요"를 누른 직후 강아지가 기뻐하는 시간 */
    fun happyUntil(c: Context): Long = p(c).getLong("happyUntil", 0L)
    fun setHappyUntil(c: Context, v: Long) = p(c).edit().putLong("happyUntil", v).apply()

    // ---------- 약 목록 ----------
    fun meds(c: Context): List<Med> {
        val arr = JSONArray(p(c).getString("meds", "[]") ?: "[]")
        val out = ArrayList<Med>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val t = o.getJSONArray("times")
            val times = ArrayList<String>()
            for (j in 0 until t.length()) times.add(t.getString(j))
            out.add(Med(o.getString("id"), o.getString("name"), times))
        }
        return out
    }

    private fun saveMeds(c: Context, list: List<Med>) {
        val arr = JSONArray()
        for (m in list) {
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("name", m.name)
                    .put("times", JSONArray(m.times))
            )
        }
        p(c).edit().putString("meds", arr.toString()).apply()
    }

    fun addMed(c: Context, name: String, times: List<String>): Med {
        val m = Med(UUID.randomUUID().toString().take(8), name, times)
        saveMeds(c, meds(c) + m)
        return m
    }

    fun removeMed(c: Context, id: String) = saveMeds(c, meds(c).filter { it.id != id })

    fun med(c: Context, id: String): Med? = meds(c).firstOrNull { it.id == id }

    // ---------- 처리 대기 중인 약 ----------
    private fun pendingObj(c: Context): JSONObject =
        JSONObject(p(c).getString("pending", "{}") ?: "{}")

    private fun savePendingObj(c: Context, o: JSONObject) =
        p(c).edit().putString("pending", o.toString()).apply()

    fun pendingList(c: Context): List<Pending> {
        val o = pendingObj(c)
        val out = ArrayList<Pending>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val j = o.getJSONObject(k)
            out.add(
                Pending(
                    key = k,
                    medId = j.getString("medId"),
                    medName = j.getString("medName"),
                    timeLabel = j.getString("timeLabel"),
                    due = j.getLong("due"),
                    snoozeUntil = j.optLong("snoozeUntil", 0L),
                    stage = j.optInt("stage", 0)
                )
            )
        }
        return out
    }

    fun getPending(c: Context, key: String): Pending? = pendingList(c).firstOrNull { it.key == key }

    fun putPending(c: Context, pd: Pending) {
        val o = pendingObj(c)
        o.put(
            pd.key,
            JSONObject()
                .put("medId", pd.medId)
                .put("medName", pd.medName)
                .put("timeLabel", pd.timeLabel)
                .put("due", pd.due)
                .put("snoozeUntil", pd.snoozeUntil)
                .put("stage", pd.stage)
        )
        savePendingObj(c, o)
    }

    fun removePending(c: Context, key: String) {
        val o = pendingObj(c)
        o.remove(key)
        savePendingObj(c, o)
    }

    /** 지금 조르고 있어야 하는 약 (10분 뒤로 미룬 건 제외) */
    fun activePending(c: Context, now: Long): Pending? =
        pendingList(c).filter { it.snoozeUntil <= now }.minByOrNull { it.due }

    // ---------- 기록 ----------
    fun log(c: Context, medName: String, status: String) {
        val old = JSONArray(p(c).getString("log", "[]") ?: "[]")
        old.put(
            JSONObject()
                .put("t", System.currentTimeMillis())
                .put("med", medName)
                .put("status", status)
        )
        // 최근 200개만 보관
        val start = maxOf(0, old.length() - 200)
        val trimmed = JSONArray()
        for (i in start until old.length()) trimmed.put(old.getJSONObject(i))
        p(c).edit().putString("log", trimmed.toString()).apply()
    }

    fun logLines(c: Context): List<String> {
        val arr = JSONArray(p(c).getString("log", "[]") ?: "[]")
        val fmt = SimpleDateFormat("MM/dd HH:mm", Locale.KOREA)
        val out = ArrayList<String>()
        for (i in arr.length() - 1 downTo 0) {
            val o = arr.getJSONObject(i)
            out.add("${fmt.format(Date(o.getLong("t")))}  ${o.getString("med")} · ${o.getString("status")}")
        }
        return out
    }

    fun dayStamp(t: Long): String = SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(Date(t))
}
