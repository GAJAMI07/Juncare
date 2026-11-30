package com.juncare.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.SystemClock
import android.view.View
import kotlin.math.cos
import kotlin.math.exp

/** 도트 강아지를 확대해서 그리는 화면. 누르면 말랑하게 됴잉됴잉 */
class PetView(context: Context, initialPixelPx: Int) : View(context) {

    /** 도트 한 칸이 화면에서 몇 픽셀인지 (정수여야 도트가 고르게 보임) */
    var pixelPx: Int = initialPixelPx
        set(v) {
            if (field != v) {
                field = v
                requestLayout()
            }
        }

    var pose: Pose = Pose.STAND
    var frame: Int = 0
    var facingRight: Boolean = true

    private val bmp: Bitmap = Bitmap.createBitmap(PetRenderer.W, PetRenderer.H, Bitmap.Config.ARGB_8888)
    private val paint = Paint().apply {
        isFilterBitmap = false   // 확대할 때 흐려지지 않게 (도트 유지)
        isAntiAlias = false
    }
    private val dst = Rect()
    private var squishStart = 0L

    fun squish() {
        squishStart = SystemClock.uptimeMillis()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(PetRenderer.W * pixelPx, PetRenderer.H * pixelPx)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        PetRenderer.render(bmp, pose, frame)
        canvas.save()

        // 말랑 반응: 눌렸다가 출렁출렁 돌아옴
        val t = (SystemClock.uptimeMillis() - squishStart) / 1000f
        if (squishStart > 0 && t < 1f) {
            val amp = (exp(-5f * t) * cos(22f * t))
            val sy = 1f - 0.22f * amp
            val sx = 1f + 0.18f * amp
            canvas.scale(sx, sy, width / 2f, height.toFloat())
        }
        if (!facingRight) canvas.scale(-1f, 1f, width / 2f, height / 2f)

        dst.set(0, 0, width, height)
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
    }
}
