package dev.local.games.gsmartdraw

import android.Manifest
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
        toolbar()
    }

    private fun button(label: String, symbol: String, selected: Boolean, action: () -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.VERTICAL
            minimumHeight = dp(54)
            background = tile(if (selected) mint else Color.WHITE, 16, if (selected) navy else 0)
            contentDescription = label
            setOnClickListener {
                paper.finishGesture()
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
        item("铅笔","✏️",paper.tool == Tool.LINE) { choose(Tool.LINE) }
        item("刷子","🖌️",paper.tool == Tool.BRUSH) { options(3) }
        item("颜料","") { options(10) }
        item("图章","⭐",paper.tool == Tool.STAMP) { options(9) }
        item("橡皮擦","▰",paper.tool == Tool.ERASE) { choose(Tool.ERASE) }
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
        val brushes = count == 3
        val names = when {
            colors -> listOf("红","橙","黄","黄绿","绿","青","蓝","紫","粉","深蓝")
            brushes -> listOf("圆头","宽刷","星星")
            else -> stampNames
        }
        val selected = when {
            colors -> palette.indexOf(paper.ink)
            brushes -> paper.brush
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
                            choose(if (paper.tool == Tool.ERASE) Tool.BRUSH else paper.tool)
                        }
                        brushes -> { paper.brush = i; choose(Tool.BRUSH) }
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
                        when {
                            colors -> canvas.drawCircle(x,y,y*.86f,paint)
                            !brushes -> stamp(canvas,i,x,y,height.toFloat(),paint)
                            i == 2 -> stamp(canvas,8,x,y,height.toFloat(),paint)
                            else -> {
                                paint.strokeCap = Paint.Cap.ROUND
                                paint.strokeWidth = y * (if (i == 0) .46f else .94f)
                                canvas.drawLine(x-y*.65f,y*1.35f,x+y*.65f,y*.65f,paint)
                            }
                        }
                    }
                },0,LinearLayout.LayoutParams(-1, (side * .59f).toInt()))
                line.addView(box,side,side)
            }
        }
        shade.addView(panel,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
        chooser = shade
        root.addView(shade)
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
        Thread {
            val ok = runCatching { exportDrawing(app,bitmap) }.isSuccess
            bitmap.recycle()
            runOnUiThread {
                saving = false
                if (ok) paper.saved(generation)
                if (!isDestroyed) notifyUser(if (ok) "已保存到相册" else "保存失败，请检查存储空间")
            }
        }.start()
    }

    override fun onResume() { super.onResume(); syncSound() }
    override fun onPause() { paper.finishGesture(); super.onPause() }
}
