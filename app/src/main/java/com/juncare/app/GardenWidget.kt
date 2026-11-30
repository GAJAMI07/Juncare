package com.juncare.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import java.util.Calendar

/** 바탕화면 잔디밭 위젯. 강아지가 쉬러 들어오는 곳 */
class GardenWidget : AppWidgetProvider() {

    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        refresh(c)
    }

    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == ACTION_TAP) {
            val b = i.sourceBounds
            if (b != null) Store.setGardenX(c, b.centerX())
            val name = Store.name(c)
            Toast.makeText(c, "여기가 ${name}의 잔디밭이에요", Toast.LENGTH_SHORT).show()
            refresh(c)
        }
    }

    companion object {
        const val ACTION_TAP = "com.juncare.app.GARDEN_TAP"

        fun refresh(c: Context) {
            val mgr = AppWidgetManager.getInstance(c)
            val ids = mgr.getAppWidgetIds(ComponentName(c, GardenWidget::class.java))
            if (ids.isEmpty()) return
            val dogIn = Store.dogInGarden(c) || !Store.overlayOn(c)
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val night = hour >= 23 || hour < 7

            val rv = RemoteViews(c.packageName, R.layout.widget_garden)
            rv.removeAllViews(R.id.flipper)
            for (bmp in GardenRenderer.frames(dogIn, night)) {
                val fr = RemoteViews(c.packageName, R.layout.widget_frame)
                fr.setImageViewBitmap(R.id.frame, bmp)
                rv.addView(R.id.flipper, fr)
            }
            // 눌린 위치(sourceBounds)를 받으려면 변경 가능한 PendingIntent여야 합니다
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val tap = PendingIntent.getBroadcast(
                c, 41, Intent(c, GardenWidget::class.java).setAction(ACTION_TAP), flags
            )
            rv.setOnClickPendingIntent(R.id.root, tap)
            mgr.updateAppWidget(ids, rv)
        }
    }
}
