package dev.local.games.gsmartdraw

import android.Manifest
import android.animation.ValueAnimator
import android.media.MediaPlayer
import android.app.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import dev.local.gameapi.AudioSettings

val palette = listOf("#FF475D","#FF8B22","#FFCC16","#80CF30","#0ABB87",
    "#00BCD9","#3275FF","#9258ED","#FA55B7","#273352").map(Color::parseColor)

class GameActivity : ComponentActivity() {
    private lateinit var paper: Paper
    private lateinit var root: FrameLayout
    private lateinit var rail: LinearLayout
    private lateinit var audio: AudioSettings
    private var chooser: View? = null
    private var saving = false
    private var music: MediaPlayer? = null
    private var fadeIn: ValueAnimator? = null
    private val navy = Color.parseColor("#223659")
    private val mint = Color.parseColor("#D7F6ED")
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    private fun tile(fill: Int, radius: Int, edge: Int = 0) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        if (edge != 0) setStroke(dp(2), edge)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = AudioSettings(this)
        paper = Paper(this)
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#E2F6F4"))
            fitsSystemWindows = true
        }
        val row = LinearLayout(this).apply { setPadding(dp(6),dp(8),dp(8),dp(8)) }
        root.addView(row)
        rail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(rail)
        }
        row.addView(scroll, LinearLayout.LayoutParams(dp(66), -1))
        paper.background = tile(Color.WHITE, 18)
        paper.clipToOutline = true
        paper.elevation = dp(3).toFloat()
        paper.contentDescription = "画布，双击封闭区域填色"
        row.addView(paper, LinearLayout.LayoutParams(0,-1,1f).apply { marginStart = dp(6) })
        setContentView(root)
        onBackPressedDispatcher.addCallback(this) {
            paper.finishGesture()
            when {
                chooser != null -> closeOptions()
                !paper.dirty -> finish()
                else -> AlertDialog.Builder(this@GameActivity)
                    .setTitle("画作还没保存")
                    .setMessage("返回大厅会丢失未保存的画作。")
                    .setNegativeButton("继续画", null)
                    .setPositiveButton("离开") { _, _ -> finish() }.show()
            }
        }
        root.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
            if (r-l != oldR-oldL || b-t != oldB-oldT) closeOptions()
        }
        toolbar()
    }

    private fun button(label: String, symbol: String, selected: Boolean, action: () -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.VERTICAL
            minimumHeight = dp(54)
            background = tile(if (selected) mint else Color.WHITE, 16, if (selected) navy else 0)
            isSelected = selected
            contentDescription = label
            setOnClickListener {
                paper.flushTap()
                action()
            }
        }
        fun text(s: String, size: Float) = TextView(this).apply {
            text = s
            textSize = size
            setTextColor(navy)
            gravity = Gravity.CENTER
            includeFontPadding = false
            isSingleLine = true
        }
        if (symbol.isNotEmpty()) box.addView(text(symbol,26f))
        if (label.isNotEmpty()) box.addView(text(label,12f))
        return box
    }

    private fun toolbar() {
        rail.removeAllViews()
        fun item(name: String, symbol: String, selected: Boolean = false, action: () -> Unit) {
            val box = button(name,symbol,selected,action)
            if (name == "颜料") {
                box.addView(View(this).apply { background = tile(paper.ink,14) },0,LinearLayout.LayoutParams(dp(27),dp(27)))
            }
            rail.addView(box, LinearLayout.LayoutParams(-1,-2,1f).apply { setMargins(dp(2),dp(3),dp(2),dp(3)) })
        }
        item("铅笔","✏️",paper.tool == Tool.PENCIL) { choose(Tool.PENCIL) }
        item("刷子","🖌️",paper.tool == Tool.BRUSH) { brushOptions() }
        item("颜料","") { options(10) }
        item("图章","⭐",paper.tool == Tool.STAMP) { options(9) }
        item("橡皮擦","▰",paper.tool == Tool.ERASE) { choose(Tool.ERASE) }
        item("移动","✥",paper.tool == Tool.MOVE) { choose(Tool.MOVE) }
        item("撤销","↶") { if (!paper.undo()) notifyUser("还没有可以撤销的动作") }
        item("新画纸","📄") {
            AlertDialog.Builder(this).setTitle("换一张新画纸？")
                .setMessage("当前画面会清空，想保留请先保存到相册。")
                .setNegativeButton("继续画", null)
                .setPositiveButton("换新纸") { _, _ -> paper.clearPage() }.show()
        }
        item("保存","💾") { save() }
        syncSound()
    }

    private fun syncSound() {
        for (i in 0 until rail.childCount) rail.getChildAt(i).isSoundEffectsEnabled = audio.sound
    }

    private fun choose(tool: Tool) {
        paper.tool = tool
        closeOptions()
        toolbar()
        for (i in 0 until rail.childCount) {
            val v = rail.getChildAt(i)
            if (v.isSelected) {
                v.scaleX = .82f
                v.scaleY = .82f
                v.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
            }
        }
    }

    private fun closeOptions() {
        chooser?.let { root.removeView(it) }
        chooser = null
    }

    private fun options(count: Int) {
        val shade = FrameLayout(this).apply {
            setBackgroundColor(0x55223659)
            isSoundEffectsEnabled = audio.sound
            setOnClickListener { closeOptions() }
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = tile(Color.WHITE,24)
            setPadding(dp(12),dp(12),dp(12),dp(12))
        }
        val colors = count == 10

        val names = when {
            colors -> listOf("红","橙","黄","黄绿","绿","青","蓝","紫","粉","深蓝")

            else -> stampNames
        }
        val selected = when {
            colors -> palette.indexOf(paper.ink)

            else -> paper.shape
        }
        val columns = if (colors) 2 else 3
        val side = minOf(dp(80), (root.width - dp(44)) / columns, (root.height - dp(44)) / (count / columns))
        for (r in 0 until count / columns) {
            val line = LinearLayout(this)
            panel.addView(line)
            for (i in r * columns until (r + 1) * columns) {
                val box = button(if (colors) "" else names[i],"",i == selected) {
                    when {
                        colors -> {
                            paper.ink = palette[i]
                            choose(if (paper.tool == Tool.ERASE || paper.tool == Tool.MOVE) Tool.BRUSH else paper.tool)
                        }

                        else -> { paper.shape = i; choose(Tool.STAMP) }
                    }
                }
                box.isSoundEffectsEnabled = audio.sound
                box.contentDescription = names[i]
                box.addView(object : View(this) {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (colors) palette[i] else paper.ink }
                    override fun onDraw(canvas: Canvas) {
                        val x = width / 2f
                        val y = height / 2f
                        if (colors) canvas.drawCircle(x,y,y*.86f,paint)
                        else stamp(canvas,i,x,y,height.toFloat(),paint)
                    }
                },0,LinearLayout.LayoutParams(-1, (side * .59f).toInt()))
                line.addView(box,side,side)
            }
        }
        shade.addView(panel,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
        showOptions(shade)
    }

    private fun showOptions(shade: View) {
        chooser = shade
        root.addView(shade)
        shade.alpha = 0f
        shade.animate().alpha(1f).setDuration(150).start()
    }

    private fun brushOptions() {
        val shade = FrameLayout(this).apply {
            setBackgroundColor(0x55223659)
            isSoundEffectsEnabled = audio.sound
            setOnClickListener { closeOptions() }
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        val side = minOf(dp(82),(root.width-dp(52))/4)
        var thickness = paper.thickness
        var brush = paper.brush
        fun section(title: String, labels: List<String>, widths: Boolean) {
            val group = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = tile(Color.WHITE,20)
                setPadding(dp(8),dp(10),dp(8),dp(12))
                isClickable = true
                addView(TextView(this@GameActivity).apply {
                    text = title
                    textSize = 17f
                    setTextColor(navy)
                    gravity = Gravity.CENTER
                    setPadding(0,0,0,dp(8))
                })
            }
            val row = LinearLayout(this)
            fun refresh() {
                for (i in labels.indices) {
                    val selected = i == if (widths) thickness else brush
                    val v = row.getChildAt(i)
                    v.isSelected = selected
                    v.background = tile(if (selected) mint else Color.WHITE,16,if (selected) navy else 0)
                }
            }
            for (i in labels.indices) {
                val choice = button(labels[i],"",false) {
                    if (widths) thickness = i else brush = i
                    refresh()
                }
                choice.isSoundEffectsEnabled = audio.sound
                choice.addView(object : View(this) {
                    override fun onDraw(canvas: Canvas) {
                        val y = height/2f
                        val x = width/2f
                        if (widths) {
                            canvas.drawCircle(x,y,y*sizes[i]/42,Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper.ink })
                        } else {
                            val trace = Trace(i,y*.55f,paper.ink,x*.34f,y*1.38f)
                            for (k in 1..12) trace.extend(x*(.34f+k*.11f),y*(1.38f-k*.065f))
                            trace.draw(canvas)
                        }
                    }
                },0,LinearLayout.LayoutParams(-1,side/2))
                row.addView(choice,side,side)
            }
            refresh()
            group.addView(row)
            column.addView(group,LinearLayout.LayoutParams(-2,-2).apply { bottomMargin = dp(10) })
        }
        section("笔刷粗细",listOf("细","中","粗","特粗"),true)
        section("笔刷样式",styles,false)
        column.addView(button("开始画","",false) {
            paper.brush = brush
            paper.thickness = thickness
            choose(Tool.BRUSH)
        }.apply {
            background = tile(mint,18,navy)
            isSoundEffectsEnabled = audio.sound
        },side*3,dp(54))
        val scroll = ScrollView(this).apply { addView(column) }
        shade.addView(scroll,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
        showOptions(shade)
    }

    private fun notifyUser(text: String) = Toast.makeText(this,text,Toast.LENGTH_SHORT).show()

    private val storage = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) save() else notifyUser("未获得相册写入权限，画作仍在画布上")
    }

    private fun save() {
        if (saving) return
        if (Build.VERSION.SDK_INT < 29 && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }
        val bitmap = paper.snapshot()
        val generation = paper.generation
        val app = applicationContext
        saving = true
        val saveButton = rail.getChildAt(rail.childCount-1)
        saveButton.animate().alpha(.45f).scaleX(.88f).scaleY(.88f).setDuration(120).start()
        Thread {
            val ok = runCatching { exportDrawing(app,bitmap) }.isSuccess
            bitmap.recycle()
            runOnUiThread {
                saving = false
                saveButton.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(240).start()
                if (ok && !isDestroyed && hasWindowFocus()) {
                    val check = TextView(this).apply {
                        text = "✓  已保存"
                        textSize = 21f
                        gravity = Gravity.CENTER
                        setTextColor(navy)
                        background = tile(mint,24)
                    }
                    root.addView(check,FrameLayout.LayoutParams(dp(156),dp(60),Gravity.CENTER))
                    check.animate().translationY(-dp(46).toFloat()).alpha(0f).setStartDelay(380)
                        .setDuration(460).withEndAction { root.removeView(check) }.start()
                }
                if (ok) paper.saved(generation)
                if (!ok && !isDestroyed) notifyUser("保存失败，请检查存储空间")
            }
        }.start()
    }

    override fun onResume() {
        super.onResume()
        syncSound()
        if (!audio.music) return
        val player = music ?: MediaPlayer.create(this, R.raw.smartdraw_crayons)?.apply {
            isLooping = true
            setOnErrorListener { failed, _, _ ->
                if (failed === music) releaseMusic()
                true
            }
        } ?: return
        music = player
        player.setVolume(0f, 0f)
        player.start()
        fadeIn = ValueAnimator.ofFloat(0f, .48f).apply {
            duration = 600
            addUpdateListener {
                val level = it.animatedValue as Float
                player.setVolume(level, level)
            }
            start()
        }
    }

    override fun onPause() {
        fadeIn?.cancel()
        fadeIn = null
        music?.pause()
        paper.finishGesture()
        super.onPause()
    }

    private fun releaseMusic() {
        fadeIn?.cancel()
        fadeIn = null
        music?.release()
        music = null
    }

    override fun onDestroy() {
        releaseMusic()
        super.onDestroy()
    }
}
