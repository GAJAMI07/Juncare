package com.juncare.app

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar
import kotlin.random.Random

/**
 * 다른 앱 위를 돌아다니는 강아지.
 * - 평소: 걷기 / 앉기 / 자기 / 발라당 을 번갈아 함 (밤 11시~아침 7시엔 주로 잠)
 * - 약 시간: 약봉투를 물고 앞발 톡톡, 말풍선으로 조름 → 누르면 [먹였어요][10분 뒤][건너뛰기]
 * - "먹였어요" 직후: 꼬리 흔들며 기뻐함
 */
class PetOverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var root: LinearLayout
    private lateinit var bubble: TextView
    private lateinit var actionRow: LinearLayout
    private lateinit var pet: PetView
    private lateinit var lp: WindowManager.LayoutParams
    private var added = false

    private val handler = Handler(Looper.getMainLooper())
    private var tick = 0L
    private var x = 0f
    private var dir = 1
    private var pose = Pose.STAND
    private var poseUntil = 0L
    private var tapText: String? = null
    private var tapTextUntil = 0L
    private var shownBubble: String? = null
    private var pendingKey: String? = null
    private var hiddenByApp = false
    private var touchable = true
    private var launcherPkgs: Set<String> = emptySet()
    private var appliedScale = -1f
    private var onHomeNow = false
    // 잔디밭 위젯 드나들기
    private var goingGarden = false
    private var inGarden = false
    private var gardenUntil = 0L

    private val loop = object : Runnable {
        override fun run() {
            step()
            handler.postDelayed(this, 83L) // 약 12fps
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val n = Notifier.petForeground(this)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifier.PET_NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifier.PET_NOTIF_ID, n)
        }
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        wm = getSystemService(WindowManager::class.java)
        buildViews()

        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            // NOT_FOCUSABLE + ALT_FOCUSABLE_IM: 키보드가 올라오면 강아지는 키보드 "뒤"로 가서 터치를 가로채지 않음
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM or Gravity.START
        lp.x = 0
        lp.y = dp(72)
        wm.addView(root, lp)
        added = true
        launcherPkgs = ForegroundApp.launchers(this)

        x = resources.displayMetrics.widthPixels / 3f
        // 화면 위로 나왔으니 잔디밭은 비워 둠
        Store.setDogInGarden(this, false)
        GardenWidget.refresh(this)
        handler.post(loop)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        if (added) {
            wm.removeView(root)
            added = false
        }
        // 화면 위 강아지를 끄면 강아지는 잔디밭에서 지냄
        Store.setDogInGarden(this, true)
        GardenWidget.refresh(this)
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
    private fun dpf(v: Float): Float = v * resources.displayMetrics.density

    private fun roundBg(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.WHITE)
        cornerRadius = dpf(12f)
        setStroke(dp(1), 0xFFE0C8B8.toInt())
    }

    private fun buildViews() {
        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER_HORIZONTAL

        bubble = TextView(this)
        bubble.textSize = 12f
        bubble.setTextColor(0xFF5A3E32.toInt())
        bubble.setPadding(dp(10), dp(4), dp(10), dp(4))
        bubble.background = roundBg()
        bubble.visibility = View.GONE

        actionRow = LinearLayout(this)
        actionRow.orientation = LinearLayout.HORIZONTAL
        actionRow.background = roundBg()
        actionRow.visibility = View.GONE
        val acts = listOf(
            Actions.GIVEN to "먹였어요",
            Actions.SNOOZE to "10분 뒤",
            Actions.SKIP to "건너뛰기"
        )
        for ((act, label) in acts) {
            val b = Button(this)
            b.text = label
            b.textSize = 11f
            b.isAllCaps = false
            b.setOnClickListener {
                val key = pendingKey
                if (key != null) Actions.handle(this, act, key)
                actionRow.visibility = View.GONE
            }
            actionRow.addView(b)
        }

        pet = PetView(this, pixelPxFor(Store.petScale(this)))
        appliedScale = Store.petScale(this)
        pet.setOnClickListener { onPetTap() }

        root.addView(bubble)
        root.addView(actionRow)
        root.addView(pet)
    }

    private fun updatePlacement() {
        val access = ForegroundApp.hasAccess(this)
        val pkg = if (access) ForegroundApp.current(this) else null
        // 권한이 없으면 어떤 앱인지 몰라서 "바탕화면이 아닌 곳"으로 취급 (보이되 터치는 통과)
        val onHome = pkg != null && pkg in launcherPkgs
        onHomeNow = onHome
        val inHiddenApp = pkg != null && Store.hideInApps(this) && pkg in Store.hiddenApps(this)

        val show = when {
            !access -> true
            Store.showWhere(this) == "home" -> onHome
            else -> !inHiddenApp
        }
        val canTouch = Store.touchWhere(this) == "everywhere" || onHome

        val hide = !show
        if (hide != hiddenByApp) {
            hiddenByApp = hide
            applyVisibility()
        }
        if (canTouch != touchable && added) {
            touchable = canTouch
            lp.flags = if (canTouch) {
                lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
            } else {
                lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            }
            if (!canTouch) actionRow.visibility = View.GONE
            wm.updateViewLayout(root, lp)
        }
    }

    private fun applyVisibility() {
        root.visibility = if (hiddenByApp || inGarden) View.GONE else View.VISIBLE
    }

    /** 잔디밭 위젯의 가운데로 가려면 강아지 왼쪽 끝이 있어야 할 자리 */
    private fun gardenTargetX(): Float {
        val maxX = (resources.displayMetrics.widthPixels - pet.width).toFloat().coerceAtLeast(0f)
        return (Store.gardenX(this) - pet.width / 2f).coerceIn(0f, maxX)
    }

    private fun enterGarden(now: Long) {
        goingGarden = false
        inGarden = true
        gardenUntil = now + Random.nextLong(20_000, 60_000)
        actionRow.visibility = View.GONE
        applyVisibility()
        Store.setDogInGarden(this, true)
        GardenWidget.refresh(this)
    }

    private fun leaveGarden(now: Long) {
        inGarden = false
        Store.setDogInGarden(this, false)
        GardenWidget.refresh(this)
        pose = Pose.SIT
        poseUntil = now + 3000
        applyVisibility()
    }

    /** 크기 비율 → 도트 한 칸의 픽셀 수 (처음 크기 = 3.5dp) */
    private fun pixelPxFor(scale: Float): Int =
        Math.round(3.5f * scale * resources.displayMetrics.density).coerceAtLeast(2)

    private fun onPetTap() {
        if (Store.allowSquish(this)) pet.squish()
        if (pendingKey != null) {
            actionRow.visibility = if (actionRow.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        } else {
            tapText = "♥"
            tapTextUntil = System.currentTimeMillis() + 1500
            if (pose == Pose.SLEEP || pose == Pose.BELLY) {
                pose = Pose.SIT
                poseUntil = System.currentTimeMillis() + 3000
            }
        }
    }

    private fun step() {
        val now = System.currentTimeMillis()
        tick++

        // 크기 설정이 바뀌었으면 바로 반영
        val scale = Store.petScale(this)
        if (scale != appliedScale) {
            appliedScale = scale
            pet.pixelPx = pixelPxFor(scale)
        }

        // 약 1초마다: 지금 켜진 앱을 보고 보일지 / 만질 수 있을지 결정
        if (tick % 12 == 1L) updatePlacement()
        if (hiddenByApp) return

        val pd = Store.activePending(this, now)
        pendingKey = pd?.key
        if (pd == null && actionRow.visibility == View.VISIBLE) actionRow.visibility = View.GONE
        val happy = Store.happyUntil(this) > now

        // 잔디밭에서 쉬는 중: 시간이 다 되거나, 약 시간이거나, 칭찬받으면 나옴
        if (inGarden) {
            if (pd != null || happy || now > gardenUntil) leaveGarden(now) else return
        }
        if (goingGarden && (pd != null || happy || !onHomeNow || Store.gardenX(this) < 0)) goingGarden = false

        val wantBubble: String? = when {
            pd != null -> Messages.overlayBeg(this, pd.stage)
            happy -> Messages.overlayThanks(this)
            tapTextUntil > now -> tapText
            pose == Pose.SLEEP -> "z z z"
            else -> null
        }

        when {
            pd != null -> pose = Pose.BEG
            happy -> pose = Pose.HAPPY
            goingGarden -> pose = Pose.WALK
            pose == Pose.BEG || pose == Pose.HAPPY || now > poseUntil -> pickNextPose(now)
        }

        if (goingGarden) {
            val tx = gardenTargetX()
            if (Math.abs(x - tx) <= dpf(2f)) {
                x = tx
                enterGarden(now)
                return
            }
            dir = if (tx > x) 1 else -1
        }

        if (pose == Pose.WALK) {
            x += dir * dpf(1.6f)
            val maxX = (resources.displayMetrics.widthPixels - pet.width).toFloat().coerceAtLeast(0f)
            if (x < 0f) {
                x = 0f
                dir = 1
            }
            if (x > maxX) {
                x = maxX
                dir = -1
            }
        }

        // 말풍선은 바뀔 때만 갱신
        if (wantBubble != shownBubble) {
            shownBubble = wantBubble
            if (wantBubble == null) {
                bubble.visibility = View.GONE
            } else {
                bubble.text = wantBubble
                bubble.visibility = View.VISIBLE
            }
        }

        pet.pose = pose
        // 걸을 때는 4단계 다리 움직임을 더 촘촘하게 (약 0.17초마다)
        pet.frame = (if (pose == Pose.WALK) tick / 2 else tick / 4).toInt()
        pet.facingRight = dir > 0
        pet.invalidate()

        val rootW = if (root.width > 0) root.width else pet.width
        val newX = (x + pet.width / 2f - rootW / 2f).toInt().coerceAtLeast(0)
        if (added && newX != lp.x) {
            lp.x = newX
            wm.updateViewLayout(root, lp)
        }
    }

    private fun pickNextPose(now: Long) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val night = hour >= 23 || hour < 7
        val r = Random.nextInt(100)
        pose = when {
            night && r < 70 -> Pose.SLEEP
            r < 45 -> Pose.WALK
            r < 65 -> Pose.SIT
            r < 85 -> Pose.SLEEP
            Store.allowBelly(this) -> Pose.BELLY
            else -> Pose.SIT
        }
        // 바탕화면에서 쉬고 싶어지면 가끔 잔디밭으로 걸어감
        val rest = pose == Pose.SIT || pose == Pose.SLEEP || pose == Pose.BELLY
        if (rest && onHomeNow && Store.gardenX(this) >= 0 && Random.nextInt(100) < 35) {
            goingGarden = true
            pose = Pose.WALK
            poseUntil = now + 60_000
            return
        }
        if (pose == Pose.WALK && Random.nextInt(3) == 0) dir = -dir
        val dur = when (pose) {
            Pose.WALK -> Random.nextLong(3000, 8000)
            Pose.SLEEP -> Random.nextLong(8000, 15000)
            else -> Random.nextLong(3000, 6000)
        }
        poseUntil = now + dur
    }
}
