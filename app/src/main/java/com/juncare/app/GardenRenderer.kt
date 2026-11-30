package com.juncare.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF

/**
 * 잔디밭 위젯 그림. 48x32 작은 도트 그림을 16장 만들어 번갈아 보여 줍니다.
 * 배경은 투명하고, 아래쪽 잔디 언덕 + 강아지 + 노란 나비만 그립니다.
 */
object GardenRenderer {
    const val W = 48
    const val H = 32
    const val FRAMES = 16
    private const val SCALE = 2   // 위젯으로 보낼 수 있는 그림 용량 한도 때문에 2배까지만

    private val GRASS_OUT = 0xFF4F7A3C.toInt()
    private val GRASS = 0xFF9CCB7A.toInt()
    private val BLADE = 0xFF6E9E54.toInt()
    private val WING = 0xFFFFD84D.toInt()
    private val WING_OUT = 0xFFC9962A.toInt()
    private val BODY = 0xFF6B4E1F.toInt()

    private val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }

    // 강아지 코끝 근처 (SIT 기준 코: x30~32, y7~9 → 위젯에서는 강아지를 (6,2)에 그림)
    private const val NOSE_X = 37
    private const val NOSE_Y = 8

    /** 나비 길: 왼쪽 위에서 팔랑팔랑 → 코끝에 앉음 (6~10) → 재채기에 놀라 날아감 */
    private val pathWithDog = listOf(
        2 to 4, 6 to 2, 10 to 5, 15 to 2, 20 to 4, 26 to 1,
        NOSE_X to NOSE_Y - 2, NOSE_X to NOSE_Y - 2, NOSE_X to NOSE_Y - 2, NOSE_X to NOSE_Y - 2, NOSE_X to NOSE_Y - 2,
        40 to 1, 44 to 3, 47 to 0, -4 to 0, -4 to 0
    )
    /** 강아지가 없을 때: 잔디 위를 혼자 날아다님 */
    private val pathAlone = listOf(
        4 to 12, 8 to 9, 12 to 12, 16 to 8, 20 to 11, 24 to 7, 28 to 10, 32 to 6,
        34 to 9, 30 to 5, 26 to 8, 22 to 5, 18 to 9, 14 to 6, 10 to 10, 6 to 8
    )

    fun frames(dogIn: Boolean, night: Boolean): List<Bitmap> =
        (0 until FRAMES).map { frame(it, dogIn, night) }

    private fun frame(f: Int, dogIn: Boolean, night: Boolean): Bitmap {
        val small = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        small.eraseColor(Color.TRANSPARENT)
        val cv = Canvas(small)

        grass(cv, f, back = true)

        if (dogIn) {
            val pose = when {
                night -> Pose.SLEEP
                f == 11 -> Pose.HAPPY        // 나비가 떠날 때 움찔 (재채기)
                else -> Pose.SIT
            }
            val dog = Bitmap.createBitmap(PetRenderer.W, PetRenderer.H, Bitmap.Config.ARGB_8888)
            PetRenderer.render(dog, pose, f / 2)
            cv.drawBitmap(dog, 6f, 2f, null)
            dog.recycle()
        }

        grass(cv, f, back = false)

        if (!night) {
            val path = if (dogIn) pathWithDog else pathAlone
            val (bx, by) = path[f % path.size]
            val sitting = dogIn && f in 6..10
            // 앉아 있을 땐 천천히 날개를 접었다 폈다, 날 땐 빠르게 팔랑
            val open = if (sitting) (f % 3 != 0) else (f % 2 == 0)
            butterfly(cv, bx, by, open)
        } else if (dogIn) {
            // 밤에는 Zzz 대신 작은 별 하나
            if (f % 4 < 2) {
                p.color = 0xFFFFF3B0.toInt()
                cv.drawRect(30f, 3f, 31f, 4f, p)
            }
        }

        val big = Bitmap.createScaledBitmap(small, W * SCALE, H * SCALE, false)
        small.recycle()
        return big
    }

    private fun grass(cv: Canvas, f: Int, back: Boolean) {
        if (back) {
            // 언덕 (위쪽 반만 보이는 타원)
            p.color = GRASS_OUT
            cv.drawOval(RectF(0f, 22f, 48f, 42f), p)
            p.color = GRASS
            cv.drawOval(RectF(1f, 23f, 47f, 42f), p)
            // 작은 꽃
            dot(cv, 8, 27, Color.WHITE); dot(cv, 30, 28, 0xFFF7A8C4.toInt()); dot(cv, 41, 26, 0xFFFFE27A.toInt())
            dot(cv, 19, 29, Color.WHITE)
        }
        // 바람: 풀잎이 왼쪽→오른쪽으로 파도처럼 기울어짐
        val blades = if (back) listOf(4, 13, 24, 35, 44) else listOf(2, 10, 17, 27, 33, 39, 46)
        val baseY = if (back) 25 else 29
        for (bx in blades) {
            val wave = ((f - bx / 4) % 8 + 8) % 8
            val lean = if (wave < 3) 1 else 0
            val by = baseY - (if (bx % 3 == 0) 1 else 0) + if (bx < 6 || bx > 42) 2 else 0
            p.color = BLADE
            cv.drawRect(bx.toFloat(), by.toFloat(), bx + 1f, by + 2f, p)
            cv.drawRect((bx + lean).toFloat(), by - 1f, bx + lean + 1f, by.toFloat(), p)
        }
    }

    private fun dot(cv: Canvas, x: Int, y: Int, c: Int) {
        p.color = c
        cv.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
        p.color = 0xFFFFC94A.toInt()
        cv.drawRect(x.toFloat(), y + 1f, x + 1f, y + 1f, p)
    }

    private fun butterfly(cv: Canvas, x: Int, y: Int, open: Boolean) {
        if (x < -2 || x > W) return
        val fx = x.toFloat(); val fy = y.toFloat()
        if (open) {
            p.color = WING_OUT
            cv.drawRect(fx - 2f, fy - 1f, fx, fy + 2f, p)
            cv.drawRect(fx + 1f, fy - 1f, fx + 3f, fy + 2f, p)
            p.color = WING
            cv.drawRect(fx - 2f, fy - 1f, fx - 0f, fy + 1f, p)
            cv.drawRect(fx + 1f, fy - 1f, fx + 3f, fy + 1f, p)
        } else {
            p.color = WING
            cv.drawRect(fx - 1f, fy - 2f, fx, fy + 1f, p)
            cv.drawRect(fx + 1f, fy - 2f, fx + 2f, fy + 1f, p)
        }
        p.color = BODY
        cv.drawRect(fx, fy - 1f, fx + 1f, fy + 2f, p)
    }

    @Suppress("unused")
    private fun flip(b: Bitmap): Bitmap {
        val m = Matrix().apply { preScale(-1f, 1f) }
        return Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, false)
    }
}
