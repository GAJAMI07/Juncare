package com.juncare.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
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
            val pd = Store.activePending(c, System.currentTimeMillis())
            if (pd != null) {
                // 약봉투를 물고 있을 땐 알림을 다시 띄워서 바로 "먹였어요"를 누를 수 있게
                Notifier.showDose(c, pd)
            } else {
                Toast.makeText(c, "♥ ${name}의 잔디밭이에요", Toast.LENGTH_SHORT).show()
            }
            refresh(c)
        }
    }

    companion object {
        const val ACTION_TAP = "com.juncare.app.GARDEN_TAP"

        fun refresh(c: Context) {
            val mgr = AppWidgetManager.getInstance(c)
            val ids = mgr.getAppWidgetIds(ComponentName(c, GardenWidget::class.java))
            if (ids.isEmpty()) return
            val now = System.currentTimeMillis()
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val night = hour >= 23 || hour < 7
            // 화면 여기저기 모드에서 강아지가 밖에 나가 있으면 잔디밭은 비어 있음
            val dogHome = !Store.overlayOn(c) || Store.dogInGarden(c)
            val scene = when {
                !dogHome -> GardenScene.EMPTY
                Store.activePending(c, now) != null -> GardenScene.MEDS
                night -> GardenScene.NIGHT
                else -> GardenScene.PLAY
            }

            // 그림을 파일로 저장하고 주소만 위젯에 보냄 (바탕화면 앱이 캐시하지 않게 매번 새 이름)
            val dir = File(c.cacheDir, FrameProvider.DIR)
            dir.mkdirs()
            dir.listFiles()?.forEach { it.delete() }
            val stamp = now
            val rv = RemoteViews(c.packageName, R.layout.widget_garden)
            rv.removeAllViews(R.id.flipper)
            for (f in 0 until GardenRenderer.FRAMES) {
                val name = "g_${stamp}_$f.png"
                val bmp = GardenRenderer.frame(f, scene)
                FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bmp.recycle()
                val uri = Uri.parse("content://${FrameProvider.AUTH}/$name")
                val fr = RemoteViews(c.packageName, R.layout.widget_frame)
                fr.setImageViewUri(R.id.frame, uri)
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
