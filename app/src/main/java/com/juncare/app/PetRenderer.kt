package com.juncare.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

enum class Pose { STAND, WALK, SIT, BEG, HAPPY, SLEEP, BELLY }

/**
 * 임시 도트 강아지 (하얀 스피츠 느낌).
 * 34x24 크기의 작은 그림을 도형으로 그린 뒤, 화면에서 확대해 도트처럼 보이게 합니다.
 * 나중에 블렌더 모델 렌더링으로 교체할 자리입니다.
 */
object PetRenderer {
    const val W = 34
    const val H = 24

    private val FUR = 0xFFFFF8EC.toInt()      // 크림빛 흰 털
    private val SHADE = 0xFFE6D5BF.toInt()    // 그림자
    private val OUT = 0xFF9A6E58.toInt()      // 외곽선 (검은색 대신 진한 갈색)
    private val PINK = 0xFFF2A7A0.toInt()     // 귀 안쪽, 혀
    private val DARK = 0xFF4A3428.toInt()     // 눈, 코
    private val BELLY = 0xFFFFE9E4.toInt()    // 배
    private val BAG = 0xFFE46A5E.toInt()      // 약봉투

    private sealed class S {
        abstract val color: Int
    }

    private class Ov(val l: Float, val t: Float, val r: Float, val b: Float, override val color: Int = FUR) : S()
    private class Rc(val l: Float, val t: Float, val r: Float, val b: Float, override val color: Int = FUR) : S()
    private class Tr(
        val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x3: Float, val y3: Float,
        override val color: Int = FUR
    ) : S()

    private val outline = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 2f
        color = OUT
    }
    private val fill = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }

    fun render(bmp: Bitmap, pose: Pose, frame: Int) {
        bmp.eraseColor(Color.TRANSPARENT)
        val cv = Canvas(bmp)
        val parts = silhouette(pose, frame)
        // 1) 모든 부위의 외곽선을 먼저, 2) 그 위에 털색을 칠하면 하나로 이어진 외곽선이 됩니다
        for (s in parts) draw(cv, s, outline)
        for (s in parts) {
            fill.color = s.color
            draw(cv, s, fill)
        }
        details(cv, pose, frame)
    }

    private fun draw(cv: Canvas, s: S, p: Paint) {
        when (s) {
            is Ov -> cv.drawOval(RectF(s.l, s.t, s.r, s.b), p)
            is Rc -> cv.drawRect(s.l, s.t, s.r, s.b, p)
            is Tr -> {
                val path = Path()
                path.moveTo(s.x1, s.y1)
                path.lineTo(s.x2, s.y2)
                path.lineTo(s.x3, s.y3)
                path.close()
                cv.drawPath(path, p)
            }
        }
    }

    private fun silhouette(pose: Pose, frame: Int): List<S> = when (pose) {
        Pose.STAND, Pose.WALK -> {
            val lift = if (pose == Pose.WALK) frame % 2 else -1
            listOf(
                Ov(4f, 4f, 13f, 13f),                                   // 말린 꼬리
                Rc(10f, 15f, 12f, if (lift == 0) 21f else 22f),          // 뒷다리
                Rc(14f, 15f, 16f, if (lift == 1) 21f else 22f),
                Rc(18f, 15f, 20f, if (lift == 1) 21f else 22f),          // 앞다리
                Rc(21f, 15f, 23f, if (lift == 0) 21f else 22f),
                Ov(8f, 9f, 23f, 19f),                                   // 몸
                Tr(20f, 5f, 22f, 0f, 24f, 4f),                          // 귀
                Tr(25f, 4f, 27f, 0f, 29f, 5f),
                Ov(19f, 2f, 30f, 13f),                                  // 머리
                Ov(26f, 7f, 33f, 12f)                                   // 주둥이
            )
        }
        Pose.SIT, Pose.BEG, Pose.HAPPY -> {
            val tailTop = if (pose == Pose.HAPPY) (if (frame % 2 == 0) 6f else 9f) else 8f
            val pawUp = pose == Pose.BEG && frame % 2 == 1
            listOf(
                Ov(5f, tailTop, 13f, tailTop + 8f),                     // 꼬리 (기쁠 때 흔들림)
                Ov(9f, 11f, 20f, 23f),                                  // 엉덩이
                Ov(13f, 8f, 23f, 20f),                                  // 가슴
                Rc(18f, 15f, 20f, 23f),                                 // 앞다리
                if (pawUp) Rc(21f, 12f, 23f, 17f) else Rc(21f, 15f, 23f, 23f), // 조를 때 앞발 톡톡
                Tr(19f, 4f, 21f, 0f, 23f, 3f),
                Tr(24f, 3f, 26f, 0f, 28f, 4f),
                Ov(18f, 1f, 29f, 12f),
                Ov(25f, 6f, 32f, 11f)
            )
        }
        Pose.SLEEP -> listOf(
            Ov(2f, 13f, 10f, 20f),
            Ov(5f, 13f, 25f, 23f),
            Tr(19f, 13f, 21f, 9f, 23f, 12f),
            Tr(24f, 12f, 26f, 9f, 28f, 13f),
            Ov(18f, 10f, 29f, 21f),
            Ov(25f, 15f, 32f, 20f)
        )
        Pose.BELLY -> {
            val w = (frame % 2).toFloat()   // 다리 꼼지락
            listOf(
                Ov(2f, 13f, 9f, 19f),
                Rc(9f, 6f + w, 11f, 13f),
                Rc(12f, 5f, 14f, 13f),
                Rc(16f, 5f + w, 18f, 13f),
                Rc(19f, 6f, 21f, 13f),
                Ov(6f, 11f, 24f, 21f),
                Tr(22f, 13f, 24f, 9f, 26f, 13f),
                Tr(27f, 13f, 29f, 9f, 31f, 13f),
                Ov(21f, 11f, 32f, 22f),
                Ov(27f, 15f, 34f, 20f)
            )
        }
    }

    private fun px(cv: Canvas, l: Float, t: Float, r: Float, b: Float, color: Int) {
        fill.color = color
        cv.drawRect(l, t, r, b, fill)
    }

    private fun shadeInside(cv: Canvas, oval: RectF, l: Float, t: Float, r: Float, b: Float) {
        cv.save()
        val clip = Path()
        clip.addOval(oval, Path.Direction.CW)
        cv.clipPath(clip)
        px(cv, l, t, r, b, SHADE)
        cv.restore()
    }

    private fun tri(cv: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, color: Int) {
        fill.color = color
        val path = Path()
        path.moveTo(x1, y1)
        path.lineTo(x2, y2)
        path.lineTo(x3, y3)
        path.close()
        cv.drawPath(path, fill)
    }

    private fun details(cv: Canvas, pose: Pose, frame: Int) {
        when (pose) {
            Pose.STAND, Pose.WALK -> {
                shadeInside(cv, RectF(8f, 9f, 23f, 19f), 8f, 16f, 23f, 19f)
                tri(cv, 21f, 4f, 22f, 2f, 23f, 4f, PINK)
                tri(cv, 26f, 4f, 27f, 2f, 28f, 4f, PINK)
                px(cv, 25f, 6f, 26f, 8f, DARK)     // 눈
                px(cv, 31f, 8f, 33f, 10f, DARK)    // 코
                px(cv, 22f, 9f, 24f, 10f, PINK)    // 볼
            }
            Pose.SIT, Pose.BEG, Pose.HAPPY -> {
                shadeInside(cv, RectF(9f, 11f, 20f, 23f), 9f, 19f, 20f, 23f)
                tri(cv, 20f, 3f, 21f, 1f, 22f, 3f, PINK)
                tri(cv, 25f, 3f, 26f, 1f, 27f, 3f, PINK)
                px(cv, 30f, 7f, 32f, 9f, DARK)     // 코
                if (pose == Pose.HAPPY) {
                    // 웃는 눈 ^
                    px(cv, 23f, 6f, 24f, 7f, DARK)
                    px(cv, 24f, 5f, 25f, 6f, DARK)
                    px(cv, 25f, 6f, 26f, 7f, DARK)
                    px(cv, 28f, 10f, 30f, 13f, PINK) // 혀
                } else {
                    px(cv, 24f, 5f, 25f, 7f, DARK)
                }
                if (pose == Pose.BEG) {
                    // 약봉투를 물고 있음
                    px(cv, 26f, 8f, 34f, 15f, OUT)
                    px(cv, 27f, 9f, 33f, 14f, BAG)
                    px(cv, 29f, 11f, 31f, 12f, Color.WHITE)
                    px(cv, 29.5f, 10f, 30.5f, 13f, Color.WHITE)
                }
            }
            Pose.SLEEP -> {
                shadeInside(cv, RectF(5f, 13f, 25f, 23f), 5f, 20f, 25f, 23f)
                tri(cv, 20f, 12f, 21f, 10f, 22f, 12f, PINK)
                tri(cv, 25f, 12f, 26f, 10f, 27f, 12f, PINK)
                px(cv, 22f, 15f, 25f, 16f, DARK)   // 감은 눈
                px(cv, 30f, 16f, 32f, 18f, DARK)
            }
            Pose.BELLY -> {
                fill.color = BELLY
                cv.drawOval(RectF(10f, 12f, 20f, 17f), fill)
                tri(cv, 23f, 12f, 24f, 10f, 25f, 12f, PINK)
                tri(cv, 28f, 12f, 29f, 10f, 30f, 12f, PINK)
                px(cv, 25f, 15f, 28f, 16f, DARK)   // 감은 눈
                px(cv, 32f, 16f, 34f, 18f, DARK)
                px(cv, 30f, 19f, 32f, 21f, PINK)   // 혀 빼꼼
            }
        }
    }
}
