package com.juncare.app

import android.content.Context

/**
 * 알림 문구. v0.1은 미리 정해둔 문장을 씁니다.
 * (기획서의 "AI가 말투를 한 번 만들어 저장" 기능은 다음 버전에서 이 자리에 들어갑니다)
 */
object Messages {

    fun doseTitle(c: Context, stage: Int): String {
        val name = Store.name(c)
        val h = Store.honorific(c)
        return if (Store.dogTone(c)) {
            when (stage) {
                0 -> "$h! 나 약 먹을 시간이야 🐾"
                1 -> "$h… 나 아직 약 안 먹었어"
                else -> "$h~ 약 잊은 거 아니지? 🥺"
            }
        } else {
            when (stage) {
                0 -> "${name} 약 먹을 시간이에요"
                1 -> "${Josa.eunNeun(name)} 아직 약을 먹지 않았어요"
                else -> "${name}의 약 시간이 지났어요"
            }
        }
    }

    fun doseBody(medName: String, timeLabel: String): String = "$medName · $timeLabel"

    fun givenToast(c: Context, medName: String): String =
        if (Store.dogTone(c)) "고마워 ${Store.honorific(c)}! 꼬리 붕붕 🐶"
        else "${Josa.iGa(Store.name(c))} ${Josa.eulReul(medName)} 먹었어요"

    fun missedTitle(c: Context, medName: String): String =
        "${Josa.eulReul(medName)} 놓친 약으로 기록했어요"

    /** 화면 위 강아지 말풍선 (항상 강아지 말투) */
    fun overlayBeg(c: Context, stage: Int): String {
        val h = Store.honorific(c)
        return when (stage) {
            0 -> "약 시간이야! 💊"
            1 -> "$h… 나 약…"
            else -> "잊은 거 아니지? 🥺"
        }
    }

    fun overlayThanks(c: Context): String = "고마워 ${Store.honorific(c)}! 💕"
}
