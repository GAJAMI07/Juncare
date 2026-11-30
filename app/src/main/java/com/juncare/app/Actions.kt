package com.juncare.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/** 알림 버튼과 화면 위 강아지 버튼이 함께 쓰는 처리 로직 */
object Actions {
    const val GIVEN = "com.juncare.app.GIVEN"
    const val SNOOZE = "com.juncare.app.SNOOZE"
    const val SKIP = "com.juncare.app.SKIP"

    fun handle(c: Context, act: String, key: String) {
        val now = System.currentTimeMillis()
        val pd = Store.getPending(c, key)
        if (pd == null) {
            Notifier.cancel(c, key)
            return
        }
        when (act) {
            GIVEN -> {
                Store.removePending(c, key)
                Store.log(c, pd.medName, "먹였어요")
                Notifier.cancel(c, key)
                Store.setHappyUntil(c, now + 5000)
                Toast.makeText(c, Messages.givenToast(c, pd.medName), Toast.LENGTH_SHORT).show()
            }
            SNOOZE -> {
                Store.putPending(c, pd.copy(snoozeUntil = now + 10 * Scheduler.MIN))
                Store.log(c, pd.medName, "10분 뒤에")
                Notifier.cancel(c, key)
                Scheduler.setAlarm(
                    c, ("snooze|$key").hashCode(), now + 10 * Scheduler.MIN,
                    Scheduler.keyIntent(c, "snooze", key, pd.stage)
                )
            }
            SKIP -> {
                Store.removePending(c, key)
                Store.log(c, pd.medName, "건너뜀")
                Notifier.cancel(c, key)
            }
        }
        GardenWidget.refresh(c)
    }
}

class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val act = i.action ?: return
        val key = i.getStringExtra("key") ?: return
        Actions.handle(c, act, key)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED) Scheduler.scheduleAll(c)
    }
}
