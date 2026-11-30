package com.juncare.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF

/** 잔디밭에 지금 어떤 장면을 보여줄지 */
enum class GardenScene { PLAY, MEDS, NIGHT, EMPTY }

/**
 * 잔디밭 위젯 그림. 64x32 작은 도트 그림을 32장 만들어 차례로 보여 줍니다 (한 바퀴 약 8초).
 * 배경은 투명하고, 아래쪽 잔디 언덕 + 강아지 + 노란 나비만 그립니다.
 *
 * PLAY: 오른쪽으로 걸어감 → 앉아서 쉼, 나비가 코끝에 앉음 → 재채기 → 왼쪽으로 걸어 돌아옴
 * MEDS: 약봉투를 물고 앞발 톡톡
 * NIGHT: 잔디 가운데서 잠, 별 반짝 (나비는 쉼)
 * EMPTY: 강아지가 화면으로 놀러 나가서 나비만 날아다님
 */
object GardenRenderer {
    const val W = 64
    const val H = 32
    const val FRAMES = 32
    const val SCALE = 6

    private val GRASS_OUT = 0xFF4F7A3C.toInt()
    private val GRASS = 0xFF9CCB7A.toInt()
    private val BLADE = 0xFF6E9E54.toInt()
    private val WING = 0xFFFFD84D.toInt()
    private val WING_OUT = 0xFFC9962A.toInt()
    private val BODY = 0xFF6B4E1F.toInt()

    private val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }

    private const val DOG_Y = 4f
    private const val LEFT_X = 2f
    private const val RIGHT_X = 28f

    fun frame(f: Int, scene: GardenScene): Bitmap {
        val small = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        small.eraseColor(Color.TRANSPARENT)
        val cv = Canvas(small)
        grass(cv, f, back = true)

        when (scene) {
            GardenScene.PLAY -> play(cv, f)
            GardenScene.MEDS -> dog(cv, Pose.BEG, f / 2, 15f, true)
            GardenScene.NIGHT -> {
                dog(cv, Pose.SLEEP, f / 4, 15f, true)
                if (f % 8 < 4) { p.color = 0xFFFFF3B0.toInt(); cv.drawRect(44f, 6f, 45f, 7f, p) }
                if ((f + 4) % 8 < 4) { p.color = 0xFFFFF3B0.toInt(); cv.drawRect(12f, 9f, 13f, 10f, p) }
            }
            GardenScene.EMPTY -> {}
        }

        grass(cv, f, back = false)
        if (scene == GardenScene.EMPTY) {
            val t = f / FRAMES.toDouble() * Math.PI * 2
            butterfly(cv, (32 + 22 * Math.sin(t)).toInt(), (12 + 5 * Math.sin(t * 3)).toInt(), f % 2 == 0)
        }

        val big = Bitmap.createScaledBitmap(small, W * SCALE, H * SCALE, false)
        small.recycle()
        return big
    }

    private fun play(cv: Canvas, f: Int) {
        val step = (RIGHT_X - LEFT_X) / 10f
        when {
            f < 10 -> dog(cv, Pose.WALK, f, LEFT_X + step * f, true)
            f < 20 -> {
                val pose = if (f == 18) Pose.HAPPY else Pose.SIT   // 18: 간지러워서 움찔
                dog(cv, pose, f, RIGHT_X, true)
            }
            f < 30 -> dog(cv, Pose.WALK, f, RIGHT_X - step * (f - 20), false)
            else -> dog(cv, Pose.SIT, f, LEFT_X, false)
        }
        // 나비: 왼쪽 위에서 팔랑팔랑 → 13~17 코끝에 앉음 → 날아감 → 잠깐 화면 밖
        val noseX = (RIGHT_X + 31).toInt()
        val noseY = (DOG_Y + 6).toInt()
        when {
            f <= 12 -> {
                val k = f / 12f
                val bx = (4 + (noseX - 4) * k).toInt()
                val by = (3 + (noseY - 3) * k + (if (f % 2 == 0) -1 else 1)).toInt()
                butterfly(cv, bx, by, f % 2 == 0)
            }
            f <= 17 -> butterfly(cv, noseX, noseY, f % 3 != 0)        // 천천히 날개 접었다 폈다
            f <= 23 -> butterfly(cv, noseX - (f - 17) * 3, noseY - (f - 17) * 2, f % 2 == 0)
            else -> {}
        }
    }

    private fun dog(cv: Canvas, pose: Pose, frame: Int, x: Float, facingRight: Boolean) {
        val d = Bitmap.createBitmap(PetRenderer.W, PetRenderer.H, Bitmap.Config.ARGB_8888)
        PetRenderer.render(d, pose, frame)
        if (facingRight) {
            cv.drawBitmap(d, x, DOG_Y, null)
        } else {
            val m = Matrix()
            m.preScale(-1f, 1f)
            m.postTranslate(x + PetRenderer.W, DOG_Y)
            cv.drawBitmap(d, m, null)
        }
        d.recycle()
    }

    private fun grass(cv: Canvas, f: Int, back: Boolean) {
        if (back) {
            p.color = GRASS_OUT
            cv.drawOval(RectF(0f, 23f, 64f, 43f), p)
            p.color = GRASS
            cv.drawOval(RectF(1f, 24f, 63f, 43f), p)
            dot(cv, 9, 28, Color.WHITE); dot(cv, 40, 29, 0xFFF7A8C4.toInt())
            dot(cv, 55, 27, 0xFFFFE27A.toInt()); dot(cv, 25, 30, Color.WHITE)
        }
        // 바람: 풀잎이 왼쪽→오른쪽으로 파도처럼 눕혔다 일어남
        val blades = if (back) listOf(5, 16, 30, 44, 57) else listOf(3, 12, 21, 34, 41, 50, 60)
        val baseY = if (back) 26 else 30
        for (bx in blades) {
            val wave = ((f / 2 - bx / 6) % 8 + 8) % 8
            val lean = if (wave < 3) 1 else 0
            val edge = if (bx < 7 || bx > 57) 2 else 0
            val by = baseY - (if (bx % 3 == 0) 1 else 0) + edge
            p.color = BLADE
            cv.drawRect(bx.toFloat(), by.toFloat(), bx + 1f, by + 2f, p)
            cv.drawRect((bx + lean).toFloat(), by - 1f, bx + lean + 1f, by.toFloat(), p)
        }
    }

    private fun dot(cv: Canvas, x: Int, y: Int, c: Int) {
        p.color = c
        cv.drawRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, p)
    }

    private fun butterfly(cv: Canvas, x: Int, y: Int, open: Boolean) {
        if (x < -3 || x > W + 3) return
        val fx = x.toFloat(); val fy = y.toFloat()
        if (open) {
            p.color = WING_OUT
            cv.drawRect(fx - 2f, fy - 1f, fx, fy + 2f, p)
            cv.drawRect(fx + 1f, fy - 1f, fx + 3f, fy + 2f, p)
            p.color = WING
            cv.drawRect(fx - 2f, fy - 1f, fx, fy + 1f, p)
            cv.drawRect(fx + 1f, fy - 1f, fx + 3f, fy + 1f, p)
        } else {
            p.color = WING
            cv.drawRect(fx - 1f, fy - 2f, fx, fy + 1f, p)
            cv.drawRect(fx + 1f, fy - 2f, fx + 2f, fy + 1f, p)
        }
        p.color = BODY
        cv.drawRect(fx, fy - 1f, fx + 1f, fy + 2f, p)
    }
}
