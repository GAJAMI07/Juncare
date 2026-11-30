package com.juncare.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build

object Notifier {
    private const val CH_MED = "meds"
    private const val CH_PET = "pet"
    const val PET_NOTIF_ID = 7

    private val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    fun ensureChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_MED, "약·돌봄 알림", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_PET, "화면 위 반려동물", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun canNotify(c: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(c: Context): PendingIntent =
        PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), FLAGS)

    fun notifId(key: String): Int = key.hashCode()

    /** 약 알림: 알림 아래에 [먹였어요] [10분 뒤에] [건너뛰기] 버튼이 붙습니다 */
    fun showDose(c: Context, pd: Pending) {
        ensureChannels(c)
        if (!canNotify(c)) return
        val n = Notification.Builder(c, CH_MED)
            .setSmallIcon(R.drawable.ic_paw)
            .setContentTitle(Messages.doseTitle(c, pd.stage))
            .setContentText(Messages.doseBody(pd.medName, pd.timeLabel))
            .setContentIntent(openApp(c))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setAutoCancel(false)
            .addAction(action(c, pd.key, Actions.GIVEN, "먹였어요"))
            .addAction(action(c, pd.key, Actions.SNOOZE, "10분 뒤에"))
            .addAction(action(c, pd.key, Actions.SKIP, "건너뛰기"))
            .build()
        c.getSystemService(NotificationManager::class.java).notify(notifId(pd.key), n)
    }

    private fun action(c: Context, key: String, act: String, label: String): Notification.Action {
        val i = Intent(c, ActionReceiver::class.java)
            .setAction(act)
            .putExtra("key", key)
        val pi = PendingIntent.getBroadcast(c, (act + key).hashCode(), i, FLAGS)
        return Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_paw), label, pi).build()
    }

    fun cancel(c: Context, key: String) {
        c.getSystemService(NotificationManager::class.java).cancel(notifId(key))
    }

    fun simple(c: Context, title: String, text: String) {
        ensureChannels(c)
        if (!canNotify(c)) return
        val n = Notification.Builder(c, CH_MED)
            .setSmallIcon(R.drawable.ic_paw)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp(c))
            .setAutoCancel(true)
            .build()
        c.getSystemService(NotificationManager::class.java).notify((title + text).hashCode(), n)
    }

    /** 화면 위 펫이 켜져 있는 동안 표시되는 조용한 알림 (안드로이드 규칙상 필요) */
    fun petForeground(c: Context): Notification {
        ensureChannels(c)
        return Notification.Builder(c, CH_PET)
            .setSmallIcon(R.drawable.ic_paw)
            .setContentTitle("${Store.name(c)} 화면에서 노는 중")
            .setContentText("눌러서 설정 열기")
            .setContentIntent(openApp(c))
            .setOngoing(true)
            .build()
    }
}
