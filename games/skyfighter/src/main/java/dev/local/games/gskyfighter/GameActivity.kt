package dev.local.games.gskyfighter

import android.content.Context
import android.os.Bundle
import android.view.*
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import dev.local.gameapi.AudioSettings
import kotlin.math.*

class GameActivity : ComponentActivity() {
    private lateinit var screen: Cockpit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen = Cockpit(this, intent.getBooleanExtra("records", false))
        setContentView(screen)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = screen.back()
        })
    }

    override fun onDestroy() {
        screen.dispose()
        super.onDestroy()
    }

    override fun onPause() {
        screen.pauseFlight()
        screen.silence()
        super.onPause()
    }
}

internal enum class Page { BASE, PLAY, PAUSE, WIN, LOSS, GUIDE, RECORDS }

internal class Cockpit(private val host: GameActivity, private val recordsOnly: Boolean) : View(host) {
    private val prefs = host.getSharedPreferences("skyfighter", Context.MODE_PRIVATE)
    private val pilot = Pilot(prefs.getInt("coins",0),prefs.getInt("armor",0),prefs.getInt("power",0),
        prefs.getInt("score",0),prefs.getInt("stage",0),prefs.getInt("engine",0))
    private val audio = AudioSettings(host)
    private val mixer = BattleAudio(host,audio)
    private val radar = Radar()
    private val gesture = Gesture()
    private var page = if (recordsOnly) Page.RECORDS else Page.BASE
    private var flight: Flight? = null
    private var scale = 1f
    private var field = 640f
    private var offset = 0f
    private var last = 0L
    private var elapsed = 0L
    private var topInset = 0
    private var bottomInset = 0
    private var pointer = -1
    private var lastTap = -1000L
    private var tapped = false
    private var startX = 0f
    private var startY = 0f
    private var button: Button? = null

    init {
        setOnApplyWindowInsetsListener { _, insets ->
            @Suppress("DEPRECATION")
            topInset = insets.systemWindowInsetTop
            @Suppress("DEPRECATION")
            bottomInset = insets.systemWindowInsetBottom
            invalidate()
            insets
        }
    }

    private fun store() {
        prefs.edit().putInt("coins",pilot.balance).putInt("armor",pilot.armor)
            .putInt("power",pilot.power).putInt("score",pilot.record).putInt("stage",pilot.stage)
            .putInt("engine",pilot.engine).apply()
    }

    fun silence() = mixer.pause()
    fun dispose() = mixer.close()

    private fun show(next: Page) {
        val resume = page == Page.PAUSE
        page = next
        last = 0
        elapsed = 0
        lastTap = -1000
        pointer = -1
        button = null
        flight?.release()
        gesture.reset()
        if (next == Page.PLAY) {
            val f = checkNotNull(flight)
            f.onCue = mixer::play
            mixer.start(resume, f.bossRound)
        } else {
            silence()
            if (next == Page.WIN) mixer.play(Cue.WIN)
            if (next == Page.LOSS) mixer.play(Cue.LOSS)
        }
        if (next == Page.BASE) flight = null
        store()
        invalidate()
    }

    fun pauseFlight() {
        if (page == Page.PLAY) show(Page.PAUSE)
    }

    fun back() {
        when (page) {
            Page.PLAY -> pauseFlight()
            Page.PAUSE -> show(Page.PLAY)
            Page.BASE -> host.finish()
            Page.RECORDS -> if (recordsOnly) host.finish() else show(Page.BASE)
            else -> show(Page.BASE)
        }
    }

    private fun act(id: String) {
        when (id) {
            "出击", "重新出击", "下一关" -> {
                val prev = flight?.takeIf { id == "下一关" }
                flight = Flight(pilot,field,(prev?.level ?: 0)+1,prev?.score ?: 0,pixelScale=scale)
                show(Page.PLAY)
            }
            "暂停" -> pauseFlight()
            "继续飞行" -> show(Page.PLAY)
            "作战指南" -> show(Page.GUIDE)
            "飞行成就" -> show(Page.RECORDS)
            "返回机库" -> show(Page.BASE)
            "返回大厅" -> host.finish()
            "音效" -> { audio.sound = !audio.sound; if (!audio.sound) silence() }
            "音乐" -> audio.music = !audio.music
            else -> Upgrade.entries.find { it.label == id }?.let { pilot.buy(it); store() }
        }
        invalidate()
    }

    private fun advance(f: Flight) {
        val now = System.nanoTime()
        if (last != 0L) elapsed += (now-last).coerceIn(0L,250_000_000L)
        last = now
        val oldScore = f.score
        while (elapsed >= 16_666_667L && !f.done) {
            f.step()
            elapsed -= 16_666_667L
        }
        if (f.score != oldScore) store()
        if (f.done) show(if (f.won) Page.WIN else Page.LOSS)
        else postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: android.graphics.Canvas) {
        if (width == 0 || height == 0) return
        val usable = (height-topInset-bottomInset).coerceAtLeast(1)
        field = flight?.height ?: (usable*360f/width).coerceIn(560f,900f)
        scale = min(width/360f, usable/field)
        flight?.pixelScale = scale
        offset = (width - 360*scale)/2
        if (page == Page.PLAY) advance(checkNotNull(flight))
        canvas.drawColor(0xff080e24.toInt())
        canvas.save()
        canvas.translate(offset,topInset+(usable-field*scale)/2)
        canvas.scale(scale,scale)
        canvas.clipRect(0f,0f,360f,field)
        radar.paint(canvas,field,page,pilot,flight,audio,recordsOnly)
        canvas.restore()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val i = event.actionIndex
        if (event.actionMasked == MotionEvent.ACTION_CANCEL) {
            pointer = -1
            button = null
            flight?.release()
            return true
        }
        val dy = topInset + (height-topInset-bottomInset-field*scale)/2
        val x = (event.getX(i)-offset)/scale
        val y = (event.getY(i)-dy)/scale
        val f = flight
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                button = radar.buttons.firstOrNull { it.rect.contains(x,y) }
                if (button == null && page == Page.PLAY && f != null && f.plane.distance(x,y) <= 40) {
                    pointer = event.getPointerId(i)
                    startX = x
                    startY = y
                    tapped = true
                    gesture.reset()
                    gesture.add(event.eventTime,x,y)
                }
            }
            MotionEvent.ACTION_MOVE -> {
                val j = event.findPointerIndex(pointer)
                if (j < 0 || f == null || page != Page.PLAY) return true
                for (k in 0..event.historySize) {
                    val current = k == event.historySize
                    val px = ((if (current) event.getX(j) else event.getHistoricalX(j,k))-offset)/scale
                    val py = ((if (current) event.getY(j) else event.getHistoricalY(j,k))-dy)/scale
                    if (hypot(px-startX,py-startY)>3) tapped = false
                    val time = if (current) event.eventTime else event.getHistoricalEventTime(k)
                    val trick = gesture.add(time,px,py)
                    if (trick != null) {
                        f.trick(trick)
                        if (trick == Trick.BLINK) pointer = -1
                        break
                    }
                    if (!tapped) f.steer(px,py)
                }
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                if (event.getPointerId(i) == pointer && f != null) {
                    f.release()
                    pointer = -1
                    if (tapped && event.eventTime-event.downTime <= 200) {
                        if (event.eventTime-lastTap <= 300) {
                            f.ultimate()
                            lastTap = -1000
                        } else lastTap = event.eventTime
                    }
                }
                if (event.actionMasked == MotionEvent.ACTION_UP) {
                    button?.takeIf { it.rect.contains(x,y) }?.let { act(it.id) }
                    button = null
                }
            }
        }
        return true
    }
}
