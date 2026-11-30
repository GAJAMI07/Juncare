package com.juncare.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 약 알림 흐름
 *  due  : 약 시간 → 알림 + 화면 위 강아지가 약봉투 물고 조르기 시작
 *  nag  : 30분·1시간 지나도 처리 안 하면 한 단계씩 더 조르기
 *  miss : 2시간 지나면 조르기를 멈추고 "놓친 약"으로 기록
 *  snooze: "10분 뒤에"를 눌렀을 때 다시 알리기
 * 테스트 버튼으로 울린 알림은 1분 단위로 빠르게 진행됩니다.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(c: Context, i: Intent) {
        val type = i.getStringExtra("type") ?: return
        val now = System.currentTimeMillis()

        when (type) {
            "due" -> {
                val medId = i.getStringExtra("medId") ?: return
                val time = i.getStringExtra("time") ?: return
                val med = Store.med(c, medId) ?: return
                val isTest = i.getBooleanExtra("test", false)

                val key = if (isTest) "$medId|test|$now" else "$medId|$time|${Store.dayStamp(now)}"
                val label = if (isTest) "테스트" else time

                if (Store.getPending(c, key) == null) {
                    val pd = Pending(key, medId, med.name, label, now, 0L, 0)
                    Store.putPending(c, pd)
                    Notifier.showDose(c, pd)

                    val unit = if (isTest) Scheduler.MIN else 30 * Scheduler.MIN
                    Scheduler.setAlarm(c, ("nag1|$key").hashCode(), now + unit, Scheduler.keyIntent(c, "nag", key, 1))
                    Scheduler.setAlarm(c, ("nag2|$key").hashCode(), now + 2 * unit, Scheduler.keyIntent(c, "nag", key, 2))
                    Scheduler.setAlarm(c, ("miss|$key").hashCode(), now + 4 * unit, Scheduler.keyIntent(c, "miss", key, 0))
                }
                // 내일 같은 시간 다시 예약
                if (!isTest) Scheduler.scheduleDaily(c, med, time)
            }

            "nag" -> {
                val key = i.getStringExtra("key") ?: return
                val pd = Store.getPending(c, key) ?: return
                if (pd.snoozeUntil > now) return
                val np = pd.copy(stage = i.getIntExtra("stage", 1))
                Store.putPending(c, np)
                Notifier.showDose(c, np)
            }

            "snooze" -> {
                val key = i.getStringExtra("key") ?: return
                val pd = Store.getPending(c, key) ?: return
                val np = pd.copy(snoozeUntil = 0L)
                Store.putPending(c, np)
                Notifier.showDose(c, np)
            }

            "miss" -> {
                val key = i.getStringExtra("key") ?: return
                val pd = Store.getPending(c, key) ?: return
                Store.removePending(c, key)
                Store.log(c, pd.medName, "놓침")
                Notifier.cancel(c, key)
                Notifier.simple(c, Messages.missedTitle(c, pd.medName), "기록에 남겨뒀어요")
            }
        }
            // 잔디밭 강아지도 약봉투를 물거나 내려놓게
        GardenWidget.refresh(c)
    }
}
