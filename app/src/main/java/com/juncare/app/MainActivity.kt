package com.juncare.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * v0.1 설정 화면 (디자인은 임시, 기능 확인용)
 */
class MainActivity : Activity() {

    private lateinit var header: TextView
    private lateinit var medList: LinearLayout
    private lateinit var logView: TextView
    private lateinit var overlayBtn: Button
    private lateinit var exactBtn: Button
    private lateinit var usageBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannels(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Scheduler.scheduleAll(this)
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun section(parent: LinearLayout, title: String) {
        val t = TextView(this)
        t.text = title
        t.textSize = 17f
        t.setTypeface(null, Typeface.BOLD)
        t.setPadding(0, dp(20), 0, dp(6))
        parent.addView(t)
    }

    private fun note(parent: LinearLayout, text: String) {
        val t = TextView(this)
        t.text = text
        t.textSize = 12f
        t.setTextColor(0xFF8A7468.toInt())
        parent.addView(t)
    }

    private fun edit(parent: LinearLayout, hint: String, value: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(value)
        e.inputType = InputType.TYPE_CLASS_TEXT
        parent.addView(e)
        return e
    }

    private fun button(parent: LinearLayout, label: String, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = label
        b.isAllCaps = false
        b.setOnClickListener { onClick() }
        parent.addView(b)
        return b
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun buildUi(): View {
        val scroll = ScrollView(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(16), dp(20), dp(40))
        scroll.addView(col)

        header = TextView(this)
        header.textSize = 22f
        header.setTypeface(null, Typeface.BOLD)
        col.addView(header)
        note(col, "테스트 버전 0.5 · 기록은 이 폰 안에만 저장돼요")

        // ---------- 프로필 ----------
        section(col, "프로필")
        val nameE = edit(col, "이름 (예: 쭌)", Store.name(this))
        val nickE = edit(col, "별명 (선택, 예: 돼지)", Store.nickname(this))
        val honE = edit(col, "나를 부르는 호칭 (예: 언니, 엄마, 이모)", Store.honorific(this))

        val toneGroup = RadioGroup(this)
        toneGroup.orientation = LinearLayout.HORIZONTAL
        val dogRb = RadioButton(this)
        dogRb.id = View.generateViewId()
        dogRb.text = "강아지 말투"
        val sysRb = RadioButton(this)
        sysRb.id = View.generateViewId()
        sysRb.text = "시스템 말투"
        toneGroup.addView(dogRb)
        toneGroup.addView(sysRb)
        toneGroup.check(if (Store.dogTone(this)) dogRb.id else sysRb.id)
        col.addView(toneGroup)

        button(col, "프로필 저장") {
            val name = nameE.text.toString().trim().ifEmpty { "쭌" }
            val hon = honE.text.toString().trim().ifEmpty { "언니" }
            Store.saveProfile(this, name, nickE.text.toString().trim(), hon, toneGroup.checkedRadioButtonId == dogRb.id)
            toast("저장했어요")
            refresh()
        }

        // ---------- 약 알림 ----------
        section(col, "약 알림")
        medList = LinearLayout(this)
        medList.orientation = LinearLayout.VERTICAL
        col.addView(medList)

        val medNameE = edit(col, "약 이름 (예: 심장약)", "")
        val medTimeE = edit(col, "먹는 시간 (예: 08:00, 20:00)", "")
        button(col, "약 추가") {
            val name = medNameE.text.toString().trim()
            val raw = medTimeE.text.toString().split(",", " ").map { it.trim() }.filter { it.isNotEmpty() }
            val times = raw.mapNotNull { Scheduler.normalizeTime(it) }.distinct().sorted()
            when {
                name.isEmpty() -> toast("약 이름을 적어주세요")
                times.isEmpty() || times.size != raw.size -> toast("시간은 08:00 처럼 적어주세요")
                else -> {
                    val m = Store.addMed(this, name, times)
                    for (t in m.times) Scheduler.scheduleDaily(this, m, t)
                    medNameE.setText("")
                    medTimeE.setText("")
                    toast("${name} 알림을 예약했어요")
                    refresh()
                }
            }
        }
        exactBtn = button(col, "정확한 시간에 울리도록 허용하기") {
            if (Build.VERSION.SDK_INT >= 31) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            }
        }
        note(col, "'지금 테스트'를 누르면 바로 알림이 오고, 처리하지 않으면 1분·2분 뒤 더 조르고 4분 뒤 놓친 약으로 기록돼요. (실제 알림은 30분·1시간·2시간)")

        // ---------- 화면 위 펫 ----------
        section(col, "강아지가 돌아다니는 곳")
        note(col, "기본은 바탕화면에 놓은 잔디밭 위젯 안에서만 돌아다녀요. 원하면 화면 여기저기로 꺼내 줄 수 있어요.")
        overlayBtn = button(col, "") { toggleOverlay() }
        val belly = CheckBox(this)
        belly.text = "발라당 동작 허용"
        belly.isChecked = Store.allowBelly(this)
        belly.setOnCheckedChangeListener { _, v -> Store.setAllowBelly(this, v) }
        col.addView(belly)
        val squish = CheckBox(this)
        squish.text = "누르면 말랑하게 반응"
        squish.isChecked = Store.allowSquish(this)
        squish.setOnCheckedChangeListener { _, v -> Store.setAllowSquish(this, v) }
        col.addView(squish)
        note(col, "아래 설정은 화면 여기저기 모드에서 쓰여요. 처음 켤 때 '다른 앱 위에 표시' 권한 화면이 열려요. 허용한 뒤 다시 눌러주세요.")

        // ---------- 보이는 곳 / 만지는 곳 ----------
        section(col, "강아지가 보이는 곳")
        radioRow(col, listOf("바탕화면에서만" to "home", "모든 앱에서 (숨길 앱 제외)" to "everywhere"),
            Store.showWhere(this)) { Store.setShowWhere(this, it) }
        section(col, "강아지를 만질 수 있는 곳")
        radioRow(col, listOf("바탕화면에서만" to "home", "어디서나" to "everywhere"),
            Store.touchWhere(this)) { Store.setTouchWhere(this, it) }
        note(col, "만질 수 없는 곳에서는 강아지를 눌러도 뒤에 있는 앱이 눌려요. 바탕화면인지 알려면 아래 '확인 허용'이 필요해요.")

        // ---------- 크기 ----------
        section(col, "강아지 크기")
        val sizeGroup = RadioGroup(this)
        sizeGroup.orientation = LinearLayout.HORIZONTAL
        val sizes = listOf("아주 작게" to 0.4f, "작게" to 0.5f, "보통" to 0.67f, "크게" to 1.0f)
        val current = Store.petScale(this)
        for ((label, v) in sizes) {
            val rb = RadioButton(this)
            rb.id = View.generateViewId()
            rb.text = label
            sizeGroup.addView(rb)
            if (Math.abs(v - current) < 0.01f) sizeGroup.check(rb.id)
            rb.setOnClickListener { Store.setPetScale(this, v) }
        }
        col.addView(sizeGroup)

        // ---------- 숨길 앱 ----------
        section(col, "강아지를 숨길 앱")
        note(col, "키보드가 올라오면 강아지는 키보드 뒤로 숨어서 터치를 방해하지 않아요.")
        val hideCb = CheckBox(this)
        hideCb.text = "고른 앱이 켜져 있을 땐 숨기기"
        hideCb.isChecked = Store.hideInApps(this)
        hideCb.setOnCheckedChangeListener { _, v -> Store.setHideInApps(this, v) }
        col.addView(hideCb)
        button(col, "숨길 앱 고르기 (메신저·문자 기본 포함)") { pickHiddenApps() }
        usageBtn = button(col, "바탕화면·앱 확인 허용하기 (필요)") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            toast("목록에서 '쭌이 돌봄'을 찾아 허용해 주세요")
        }

        // ---------- 잔디밭 위젯 ----------
        section(col, "잔디밭 위젯")
        note(col, "바탕화면 빈 곳을 길게 누르기 → 위젯 → 쭌이 돌봄 → 잔디밭을 놓아 주세요. 강아지가 그 안에서 걸어 다니고 앉아 쉬어요. 약 시간이 되면 약봉투를 물고 기다려요.\n" +
            "화면 여기저기 모드일 때는 잔디밭을 한 번 눌러 두면 위치를 기억해서, 강아지가 쉬고 싶을 때 그쪽으로 걸어가 들어가요.")

        // ---------- 기록 ----------
        section(col, "기록")
        logView = TextView(this)
        logView.textSize = 13f
        logView.setLineSpacing(0f, 1.3f)
        col.addView(logView)

        return scroll
    }

    private fun radioRow(parent: LinearLayout, options: List<Pair<String, String>>, current: String, onPick: (String) -> Unit) {
        val g = RadioGroup(this)
        g.orientation = LinearLayout.VERTICAL
        for ((label, value) in options) {
            val rb = RadioButton(this)
            rb.id = View.generateViewId()
            rb.text = label
            g.addView(rb)
            if (value == current) g.check(rb.id)
            rb.setOnClickListener { onPick(value) }
        }
        parent.addView(g)
    }

    @Suppress("DEPRECATION")
    private fun pickHiddenApps() {
        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val hidden = Store.hiddenApps(this).toMutableSet()
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .distinctBy { it.first }
            .filter { it.first != packageName }
            .sortedWith(compareByDescending<Pair<String, String>> { it.first in hidden }.thenBy { it.second })
        if (apps.isEmpty()) {
            toast("앱 목록을 불러오지 못했어요")
            return
        }
        val labels = apps.map { it.second }.toTypedArray()
        val checked = apps.map { it.first in hidden }.toBooleanArray()
        AlertDialog.Builder(this)
            .setTitle("강아지를 숨길 앱")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                if (isChecked) hidden.add(apps[which].first) else hidden.remove(apps[which].first)
            }
            .setPositiveButton("저장") { _, _ ->
                Store.setHiddenApps(this, hidden)
                toast("저장했어요")
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun toggleOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            toast("권한을 허용한 뒤 다시 눌러주세요")
            return
        }
        val svc = Intent(this, PetOverlayService::class.java)
        if (Store.overlayOn(this)) {
            stopService(svc)
            Store.setOverlayOn(this, false)
        } else {
            startForegroundService(svc)
            Store.setOverlayOn(this, true)
        }
        GardenWidget.refresh(this)
        refresh()
    }

    private fun refresh() {
        val name = Store.name(this)
        val nick = Store.nickname(this)
        header.text = if (nick.isNotBlank()) "🐾 $name ($nick)" else "🐾 $name"

        medList.removeAllViews()
        val meds = Store.meds(this)
        if (meds.isEmpty()) note(medList, "아직 등록한 약이 없어요")
        for (m in meds) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            val t = TextView(this)
            t.text = "💊 ${m.name}  ${m.times.joinToString(", ")}"
            t.textSize = 15f
            t.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            row.addView(t)
            val test = Button(this)
            test.text = "지금 테스트"
            test.isAllCaps = false
            test.setOnClickListener {
                sendBroadcast(Scheduler.dueIntent(this, m.id, m.times.first()).putExtra("test", true))
                toast("테스트 알림을 보냈어요")
            }
            row.addView(test)
            val del = Button(this)
            del.text = "삭제"
            del.setOnClickListener {
                Scheduler.cancelMed(this, m)
                Store.removeMed(this, m.id)
                refresh()
            }
            row.addView(del)
            medList.addView(row)
        }

        exactBtn.visibility = if (Scheduler.canExact(this)) View.GONE else View.VISIBLE
        usageBtn.visibility = if (ForegroundApp.hasAccess(this)) View.GONE else View.VISIBLE

        overlayBtn.text = if (Store.overlayOn(this)) "잔디밭 안에서만 돌아다니게 하기" else "화면 여기저기 돌아다니게 하기 (선택)"

        val lines = Store.logLines(this)
        logView.text = if (lines.isEmpty()) "아직 기록이 없어요" else lines.take(30).joinToString("\n")
    }
}
