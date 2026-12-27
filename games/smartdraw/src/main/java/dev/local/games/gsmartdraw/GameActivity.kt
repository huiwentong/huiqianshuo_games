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
    private val strengths = listOf(.28f,.5f,.72f,.93f)
    private var saving = false
    private var music: MediaPlayer? = null
    private var fadeIn: ValueAnimator? = null
    private val navy = Color.parseColor("#223659")
    private val mint = Color.parseColor("#ACF6E3")
    private fun dp(n: Int) = (n * resources.displayMetrics.density + .5f).toInt()
    private fun tile(fill: Int, radius: Int, edge: Int = 0) = GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        if (edge != 0) setStroke(dp(2), edge)
    }

    private fun jelly(selected: Boolean) = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        (if (selected) listOf("#FFFF9C","#FFDC00","#FFAC00") else listOf("#FFFEF1","#FFE9BC","#FFCB76"))
            .map(Color::parseColor).toIntArray()
    ).apply {
        cornerRadius = dp(15).toFloat()
        setStroke(dp(if (selected) 3 else 1),if (selected) Color.WHITE else Color.parseColor("#FFF1CE"))
    }

    private fun frame() = tile(Color.parseColor("#FFFAEF"),24,Color.parseColor("#FF9400")).apply {
        setStroke(dp(5),Color.parseColor("#FFA000"))
    }

    private fun icon(i: Int) = ImageView(this).apply {
        setImageBitmap(paper.art.tools[i])
        scaleType = ImageView.ScaleType.FIT_CENTER
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audio = AudioSettings(this)
        paper = Paper(this)
        root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xffa6ffe3.toInt(),0xff60efdb.toInt()))
            fitsSystemWindows = true
        }
        val screen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(3),dp(2),dp(3),dp(5))
        }
        root.addView(screen)
        val head = ImageView(this).apply {
            setImageResource(R.drawable.smartdraw_monster)
            scaleType = ImageView.ScaleType.FIT_CENTER
            elevation = dp(6).toFloat()
        }
        screen.addView(head,LinearLayout.LayoutParams(-1,
            (resources.displayMetrics.heightPixels*.117f).toInt().coerceIn(dp(54),dp(124))))
        val row = LinearLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(0xff00b3b6.toInt(),0xff10dfd3.toInt(),0xff01babf.toInt())).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(3),0xff008f99.toInt())
            }
            elevation = dp(3).toFloat()
            setPadding(dp(5),dp(7),dp(8),dp(8))
        }
        screen.addView(row,LinearLayout.LayoutParams(-1,0,1f).apply { topMargin = -dp(9) })
        rail = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(rail)
        }
        row.addView(scroll, LinearLayout.LayoutParams(dp(60), -1))
        paper.background = tile(Color.WHITE, 18)
        paper.clipToOutline = true
        paper.elevation = dp(3).toFloat()
        paper.contentDescription = "画布，双击封闭区域填色"
        row.addView(paper, LinearLayout.LayoutParams(0,-1,1f).apply { marginStart = dp(4) })
        setContentView(root)
        onBackPressedDispatcher.addCallback(this) {
            paper.finishGesture()
            when {
                chooser != null -> closeOptions()
                paper.flushDraft() -> finish()
                else -> AlertDialog.Builder(this@GameActivity)
                    .setTitle("草稿保存失败")
                    .setMessage("请检查剩余空间，或先把画作保存到相册。")
                    .setNegativeButton("继续画", null)
                    .setPositiveButton("仍然离开") { _, _ -> finish() }.show()
            }
        }
        root.addOnLayoutChangeListener { _, l, t, r, b, oldL, oldT, oldR, oldB ->
            if (r-l != oldR-oldL || b-t != oldB-oldT) closeOptions()
        }
        toolbar()
    }

    private fun confirm(title: String, detail: String, yes: String, action: () -> Unit) {
        val shade = FrameLayout(this).apply { setBackgroundColor(0x66223659); isClickable = true }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = frame()
            setPadding(dp(18),dp(20),dp(18),dp(18))
        }
        for ((i,message) in listOf(title,detail).withIndex()) panel.addView(TextView(this).apply {
            text = message
            textSize = if (i == 0) 20f else 14f
            setTextColor(navy)
            gravity = Gravity.CENTER
            setPadding(0,0,0,dp(12))
        })
        val row = LinearLayout(this)
        for ((i,label) in listOf("继续画",yes).withIndex()) {
            val choice = button(label,false) {
                closeOptions()
                if (i == 1) action()
            }
            choice.addView(icon(10+i),0,LinearLayout.LayoutParams(dp(42),dp(42)))
            row.addView(choice,dp(94),dp(66))
        }
        panel.addView(row)
        shade.addView(panel,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
        showOptions(shade)
    }

    private fun button(label: String, selected: Boolean, action: () -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.VERTICAL
            minimumHeight = dp(54)
            background = tile(if (selected) mint else Color.WHITE, 16, if (selected) navy else 0)
            isSelected = selected
            isSoundEffectsEnabled = audio.sound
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
        if (label.isNotEmpty()) box.addView(text(label,12f))
        return box
    }

    private fun toolbar() {
        rail.removeAllViews()
        fun item(name: String, image: Int, selected: Boolean = false, action: () -> Unit) {
            val box = FrameLayout(this).apply {
                background = jelly(selected)
                minimumHeight = dp(46)
                elevation = dp(if (selected) 5 else 2).toFloat()
                isSelected = selected
                contentDescription = name
                tooltipText = name
                setOnClickListener {
                    paper.flushTap()
                    action()
                }
                addView(icon(image),FrameLayout.LayoutParams(-1,-1).apply { setMargins(dp(4),dp(3),dp(4),dp(3)) })
            }
            if (image == 2) box.addView(View(this).apply {
                background = tile(paper.ink,12,Color.WHITE)
            },FrameLayout.LayoutParams(dp(19),dp(19),Gravity.BOTTOM or Gravity.END))
            rail.addView(box,LinearLayout.LayoutParams(-1,dp(46),1f).apply {
                setMargins(dp(3),dp(2),dp(3),dp(2))
            })
        }
        item("铅笔",0,paper.tool == Tool.PENCIL) { choose(Tool.PENCIL) }
        item("刷子",1,paper.tool == Tool.BRUSH) { brushOptions() }
        item("颜料",2) { options(10) }
        item("图章",3,paper.tool == Tool.STAMP) { options(9) }
        item("橡皮擦",4,paper.tool == Tool.ERASE) { choose(Tool.ERASE) }
        item("涂抹",5,paper.tool == Tool.SMEAR) { brushOptions(true) }
        item("移动",6,paper.tool == Tool.MOVE) { choose(Tool.MOVE) }
        item("撤销",7) { if (!paper.undo()) notifyUser("还没有可以撤销的动作") }
        item("新画纸",8) {
            confirm("换一张新画纸？","新画纸会替换当前草稿，想保留请先保存到相册。","换新纸") { paper.clearPage() }
        }
        item("保存",9) { save() }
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
            background = frame()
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
        val columns = if (colors) 5 else 3
        val side = minOf(dp(80), (root.width - dp(44)) / columns, (root.height - dp(44)) / (count / columns))
        for (r in 0 until count / columns) {
            val line = LinearLayout(this)
            panel.addView(line)
            for (i in r * columns until (r + 1) * columns) {
                val box = button(if (colors) "" else names[i],i == selected) {
                    when {
                        colors -> {
                            paper.ink = palette[i]
                            choose(if (paper.tool in listOf(Tool.ERASE,Tool.MOVE,Tool.SMEAR)) Tool.BRUSH else paper.tool)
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
                        if (colors) {
                            val r = minOf(x,y)*.93f
                            paint.shader = RadialGradient(x-r*.32f,y-r*.44f,r*1.6f,intArrayOf(Color.WHITE,palette[i],palette[i],Color.argb(255,Color.red(palette[i])*2/3,Color.green(palette[i])*2/3,Color.blue(palette[i])*2/3)),floatArrayOf(0f,.21f,.79f,1f),Shader.TileMode.CLAMP)
                            canvas.drawCircle(x,y,r,paint)
                        }
                        else paper.art.stamp(canvas,i,x,y,height.toFloat(),paint)
                    }
                },0,LinearLayout.LayoutParams(-1, (side * (if (colors) .82f else .63f)).toInt()))
                line.addView(box,side,side)
            }
        }
        shade.addView(panel,FrameLayout.LayoutParams(-2,-2,Gravity.CENTER))
        showOptions(shade)
    }

    private fun showOptions(shade: FrameLayout) {
        val close = icon(10).apply {
            contentDescription = "关闭"
            isSoundEffectsEnabled = audio.sound
            setOnClickListener { closeOptions() }
        }
        shade.addView(close,FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP or Gravity.END).apply {
            setMargins(dp(10),dp(10),dp(10),dp(10))
        })
        chooser = shade
        root.addView(shade)
        shade.alpha = 0f
        shade.animate().alpha(1f).setDuration(150).start()
    }

    private fun brushOptions(smear: Boolean = false) {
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
        var thickness = if (smear) paper.smearSize else paper.thickness
        var brush = if (smear) strengths.indexOf(paper.smearStrength) else paper.brush
        fun section(title: String, labels: List<String>, widths: Boolean) {
            val group = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = frame()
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
                val choice = button(labels[i],false) {
                    if (widths) thickness = i else brush = i
                    refresh()
                }
                choice.isSoundEffectsEnabled = audio.sound
                choice.addView(object : View(this) {
                    private var preview: BrushLayer? = null
                    private var swatch: Bitmap? = null
                    override fun onDraw(canvas: Canvas) {
                        val y = height/2f
                        val x = width/2f
                        if (widths) {
                            canvas.drawCircle(x,y,y*sizes[i]/42,Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paper.ink })
                        } else {
                            if (preview == null) {
                                if (smear) {
                                    swatch = Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888).apply {
                                        eraseColor(palette[6])
                                        Canvas(this).drawRect(0f,0f,x*.76f,height.toFloat(),Paint().apply { color = palette[0] })
                                    }
                                }
                                val path = BrushLayer(if (smear) SMUDGE else i,y*.8f,paper.ink,width,height,
                                    x*.18f,y*1.48f,source = swatch,strength = strengths[i])
                                for (k in 1..32) {
                                    val t = k/32f
                                    path.extend(x*(.18f+t*1.64f),y*(1.5f-t-.2f*kotlin.math.sin(t*6.28f)),k*10L,1f)
                                }
                                path.stroke.finish()
                                preview = path
                            }
                            swatch?.let { canvas.drawBitmap(it,0f,0f,null) }
                            preview?.draw(canvas)
                        }
                    }
                },0,LinearLayout.LayoutParams(-1,side/2))
                row.addView(choice,side,side)
            }
            refresh()
            group.addView(row)
            column.addView(group,LinearLayout.LayoutParams(-2,-2).apply { bottomMargin = dp(10) })
        }
        section(if (smear) "涂抹大小" else "笔刷粗细",listOf("细","中","粗","特粗"),true)
        if (smear) section("涂抹强度",listOf("轻柔","适中","浓厚","强力"),false)
        else section("笔刷样式",styles,false)
        column.addView(button(if (smear) "开始涂抹" else "开始画",false) {
            if (smear) {
                paper.smearSize = thickness
                paper.smearStrength = strengths[brush]
                choose(Tool.SMEAR)
            } else {
                paper.brush = brush
                paper.thickness = thickness
                choose(Tool.BRUSH)
            }
        }.apply {
            background = jelly(true)
            addView(icon(11),0,LinearLayout.LayoutParams(dp(30),dp(30)))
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
        if (!paper.flushDraft()) notifyUser("草稿保存失败，请检查存储空间")
        super.onPause()
    }

    private fun releaseMusic() {
        fadeIn?.cancel()
        fadeIn = null
        music?.release()
        music = null
    }

    override fun onDestroy() {
        paper.closeDraft()
        releaseMusic()
        super.onDestroy()
    }
}
