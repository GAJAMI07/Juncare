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
    /** 사각형을 비스듬히 기울인 모양 (다리용): 위쪽 x범위 → 아래쪽 x범위 */
    private class Leg(
        val tl: Float, val tr: Float, val top: Float,
        val bl: Float, val br: Float, val bottom: Float,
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
            is Leg -> {
                val path = Path()
                path.moveTo(s.tl, s.top)
                path.lineTo(s.tr, s.top)
                path.lineTo(s.br, s.bottom)
                path.lineTo(s.bl, s.bottom)
                path.close()
                cv.drawPath(path, p)
            }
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

    /** 스피츠 귀: 밑이 넓고 끝이 살짝 바깥으로 벌어진 삼각형 두 개. (dx, dy)만큼 옮겨 씀 */
    private fun ears(dx: Float, dy: Float, flat: Boolean = false): List<S> {
        val h = if (flat) 3f else 0f   // 잘 때는 귀가 살짝 누움
        return listOf(
            Tr(20f + dx, 6f + dy, 21f + dx, 0f + dy + h, 24.5f + dx, 4f + dy),
            Tr(24.5f + dx, 4f + dy, 28.5f + dx, 0f + dy + h, 29f + dx, 6f + dy)
        )
    }

    private fun earPink(cv: Canvas, dx: Float, dy: Float, flat: Boolean = false) {
        val h = if (flat) 2f else 0f
        tri(cv, 21.5f + dx, 4.5f + dy, 21.8f + dx, 2f + dy + h, 23.5f + dx, 4.5f + dy, PINK)
        tri(cv, 25.5f + dx, 4.5f + dy, 27.7f + dx, 2f + dy + h, 28f + dx, 4.5f + dy, PINK)
    }

    /**
     * 걷기 4단계. 대각선 다리끼리 같이 움직입니다 (뒷다리 앞쪽 + 앞다리 뒤쪽이 한 짝).
     * 0: 한 짝은 앞으로, 다른 짝은 뒤로 벌림 / 1: 한 짝이 들려서 지나감 (몸이 살짝 위로)
     * 2: 반대로 벌림 / 3: 다른 짝이 들려서 지나감
     */
    private fun legSwing(phase: Int, pairA: Boolean): Pair<Float, Float> {
        // 반환: (발끝 x 오프셋, 들림 정도)
        val p = if (pairA) phase else (phase + 2) % 4
        return when (p) {
            0 -> 2f to 0f
            1 -> 0f to 2f
            2 -> -2f to 0f
            else -> 0f to 0f
        }
    }

    private fun walkLegs(walking: Boolean, frame: Int): Pair<List<S>, List<S>> {
        val phase = if (walking) frame % 4 else -1
        fun leg(hipL: Float, pairA: Boolean, color: Int): S {
            val (off, lift) = if (phase < 0) 0f to 0f else legSwing(phase, pairA)
            return Leg(hipL, hipL + 2.5f, 15f, hipL + off, hipL + off + 2.5f, 22f - lift, color)
        }
        // 먼 쪽 다리(그림자색, 몸 뒤) / 가까운 쪽 다리(흰색, 몸 앞)
        val far = listOf(leg(12f, false, SHADE), leg(21f, true, SHADE))
        val near = listOf(leg(9.5f, true, FUR), leg(18.5f, false, FUR))
        return far to near
    }

    /**
     * 꼬리 흔들림: 몸이 들썩일 때 꼬리는 한 박자 늦게 따라와서 (몸만 올라가고 꼬리는 그대로)
     * 통통 튀는 느낌이 나고, 걸을 땐 좌우로 1칸씩 살랑여요.
     */
    private fun tailOffset(pose: Pose, frame: Int): Pair<Float, Float> {
        if (pose != Pose.WALK) return 0f to 0f
        val x = if (frame % 4 < 2) 0f else 1f
        val y = if (frame % 4 == 2) -1f else 0f
        return x to y
    }

    private fun bob(pose: Pose, frame: Int): Float =
        if (pose == Pose.WALK && frame % 2 == 1) -1f else 0f

    private fun silhouette(pose: Pose, frame: Int): List<S> = when (pose) {
        Pose.STAND, Pose.WALK -> {
            val (far, near) = walkLegs(pose == Pose.WALK, frame)
            val b = bob(pose, frame)
            val (tx, ty) = tailOffset(pose, frame)
            far + near + listOf(
                Ov(8f, 9f + b, 23f, 19f + b),                        // 몸
                Ov(6f + tx, 4f + ty, 15f + tx, 12f + ty),           // 등 위로 말려 올라간 꼬리
                Ov(5f + tx, 6f + ty, 9f + tx, 10f + ty)             // 꼬리 끝 털 뭉치
            ) + ears(0f, b) + listOf(
                Ov(19f, 2f + b, 30f, 13f + b),                       // 머리
                Ov(26f, 7f + b, 33f, 12f + b)                        // 주둥이
            )
        }
        Pose.SIT, Pose.BEG, Pose.HAPPY -> {
            val pawUp = pose == Pose.BEG && frame % 2 == 1
            val wag = if (pose == Pose.HAPPY) (if (frame % 2 == 0) -1f else 1f) else 0f
            listOf(
                Ov(9f, 11f, 20f, 23f),                                  // 엉덩이
                Ov(6f + wag, 7f, 15f + wag, 15f),                       // 엉덩이 위로 말린 꼬리 (기쁠 때 좌우로)
                Ov(5f + wag, 9f, 9f + wag, 13f),
                Ov(13f, 8f, 23f, 20f),                                  // 가슴
                Leg(18f, 20.5f, 15f, 18.5f, 21f, 23f),                  // 앞다리
                if (pawUp) Leg(21f, 23.5f, 12f, 22f, 24.5f, 16f) else Leg(21f, 23.5f, 15f, 21.5f, 24f, 23f)
            ) + ears(-1f, -1f) + listOf(
                Ov(18f, 1f, 29f, 12f),
                Ov(25f, 6f, 32f, 11f)
            )
        }
        Pose.SLEEP -> listOf(
            Ov(2f, 13f, 10f, 20f),
            Ov(5f, 13f, 25f, 23f)
        ) + ears(-1f, 8f, flat = true) + listOf(
            Ov(18f, 10f, 29f, 21f),
            Ov(25f, 15f, 32f, 20f)
        )
        Pose.BELLY -> {
            val w = (frame % 2).toFloat()   // 다리 꼼지락
            listOf(
                Ov(2f, 13f, 9f, 19f),
                Leg(9f, 11.5f, 13f, 8f + w, 10.5f + w, 6f),
                Leg(12f, 14.5f, 13f, 12.5f, 15f, 5f + w),
                Leg(16f, 18.5f, 13f, 16f - w, 18.5f - w, 5f),
                Leg(19f, 21.5f, 13f, 20f, 22.5f, 6f + w),
                Ov(6f, 11f, 24f, 21f)
            ) + ears(2f, 9f, flat = true) + listOf(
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
                val b = bob(pose, frame)
                shadeInside(cv, RectF(8f, 9f + b, 23f, 19f + b), 8f, 16f + b, 23f, 19f + b)
                earPink(cv, 0f, b)
                val (tx, ty) = tailOffset(pose, frame)
                shadeInside(cv, RectF(6f + tx, 4f + ty, 15f + tx, 12f + ty), 7f + tx, 10f + ty, 15f + tx, 12f + ty)
                px(cv, 25f, 6f + b, 26f, 8f + b, DARK)     // 눈
                px(cv, 31f, 8f + b, 33f, 10f + b, DARK)    // 코
                px(cv, 22f, 9f + b, 24f, 10f + b, PINK)    // 볼
            }
            Pose.SIT, Pose.BEG, Pose.HAPPY -> {
                shadeInside(cv, RectF(9f, 11f, 20f, 23f), 9f, 19f, 20f, 23f)
                earPink(cv, -1f, -1f)
                val wag = if (pose == Pose.HAPPY) (if (frame % 2 == 0) -1f else 1f) else 0f
                shadeInside(cv, RectF(6f + wag, 7f, 15f + wag, 15f), 7f + wag, 13f, 15f + wag, 15f)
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
                earPink(cv, -1f, 8f, flat = true)
                px(cv, 22f, 15f, 25f, 16f, DARK)   // 감은 눈
                px(cv, 30f, 16f, 32f, 18f, DARK)
            }
            Pose.BELLY -> {
                fill.color = BELLY
                cv.drawOval(RectF(10f, 12f, 20f, 17f), fill)
                earPink(cv, 2f, 9f, flat = true)
                px(cv, 25f, 15f, 28f, 16f, DARK)   // 감은 눈
                px(cv, 32f, 16f, 34f, 18f, DARK)
                px(cv, 30f, 19f, 32f, 21f, PINK)   // 혀 빼꼼
            }
        }
    }
}
