package dev.local.games.gbabypuzzle

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.core.content.edit
import dev.local.gameapi.AudioSettings

class GameActivity : ComponentActivity() {
    private val settings by lazy { AudioSettings(this) }
    private var music by mutableStateOf(false)
    private var player: MediaPlayer? = null
    private var active by mutableStateOf(false)
    private val effects = SoundPool.Builder().setMaxStreams(1)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private var placedSound = 0
    private var winSound = 0
    private var effectStream = 0
    private val handler = Handler(Looper.getMainLooper())
    private val playWin = Runnable {
        if (active && settings.sound) {
            effectStream = effects.play(winSound, .80f, .80f, 1, 0, 1f)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        placedSound = effects.load(this, R.raw.babypuzzle_placed, 1)
        winSound = effects.load(this, R.raw.babypuzzle_win, 1)
        val books = assets.books()
        val prefs = getSharedPreferences("babypuzzle", MODE_PRIVATE)
        var game by mutableStateOf(Puzzle.restore(prefs.getString("round_v1", null), books.size))
        setContent {
            Game(books, game, music, active, playPlacement = ::playPlacement, toggle = {
                music = !music
                settings.music = music
                syncMusic()
            }, exit = { finish() }) {
                game = it
                prefs.edit { putString("round_v1", it.save()) }
            }
        }
    }

    private fun playPlacement(finished: Boolean) {
        if (!active || !settings.sound) return
        effectStream = effects.play(placedSound, .38f, .38f, 1, 0, 1f)
        // Let the last pop decay before the victory chime takes over the single stream.
        if (finished) handler.postDelayed(playWin, 210L)
    }

    private fun syncMusic() {
        if (!active || !music) {
            if (player?.isPlaying == true) player?.pause()
            return
        }
        if (player == null) {
            val track = MediaPlayer()
            try {
                assets.openFd("babypuzzle/meadow.mp3").use {
                    track.setDataSource(it.fileDescriptor, it.startOffset, it.length)
                }
                track.isLooping = true
                track.setVolume(.32f, .32f)
                track.prepare()
                player = track
            } catch (error: java.io.IOException) {
                track.release()
                android.util.Log.w("BabyPuzzle", "Music unavailable", error)
                return
            }
        }
        player?.start()
    }

    override fun onResume() {
        super.onResume()
        active = true
        music = settings.music
        syncMusic()
    }

    override fun onPause() {
        active = false
        handler.removeCallbacks(playWin)
        if (effectStream != 0) effects.stop(effectStream)
        effectStream = 0
        syncMusic()
        super.onPause()
    }

    override fun onDestroy() {
        effects.release()
        player?.release()
        player = null
        super.onDestroy()
    }
}

internal val Teal = Color(0xFF207E68)
private val Ink = Color(0xFF254E47)
internal val Cream = Color(0xFFFFF9E9)
private val Pill = RoundedCornerShape(24.dp)

@Composable
internal fun Label(text: String, size: Int = 15, color: Color = Ink) {
    BasicText(text, style = TextStyle(color, size.sp, FontWeight.Bold, textAlign = TextAlign.Center))
}

@Composable
internal fun Button(text: String, active: Boolean = false, action: () -> Unit) {
    Box(Modifier.clip(Pill).background(if (active) Teal else Color.White)
        .clickable(onClick = action).defaultMinSize(48.dp, 48.dp).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center) {
        Label(text, 14, if (active) Color.White else Ink)
    }
}

@Composable
private fun Strip(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically, content)
}

@Composable
private fun Game(books: List<Book>, game: Puzzle, music: Boolean, active: Boolean,
                 playPlacement: (Boolean) -> Unit, toggle: () -> Unit, exit: () -> Unit, save: (Puzzle) -> Unit) {
    var gallery by remember { mutableStateOf(false) }
    var credits by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    var celebrating by remember(round) { mutableStateOf(false) }
    var hint by remember(round) { mutableStateOf(false) }
    var message by remember(round) { mutableStateOf("把右边的图块拖到左边，或先点图块再点位置") }
    val book = books[game.book]
    val next = game.nextBook(books.size)
    fun start(index: Int = game.book, side: Int = game.side) {
        round++
        save(Puzzle.new((index + books.size) % books.size, side))
    }
    BoxWithConstraints(Modifier.fillMaxSize().background(Cream).safeDrawingPadding(), Alignment.Center) {
        val wide = maxWidth > maxHeight && maxWidth >= 600.dp
        val boardHeight = if (wide) (maxHeight - 252.dp).coerceAtLeast(220.dp) else Dp.Infinity
        val controls: @Composable () -> Unit = {
            Button("绘本画册") { gallery = true }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button("4 块", game.side == 2) { start(side = 2) }
                Button("9 块", game.side == 3) { start(side = 3) }
            }
        }
        Column(Modifier.widthIn(max = if (wide) 960.dp else 680.dp).fillMaxWidth()
            .verticalScroll(key(wide) { rememberScrollState() })
            .padding(horizontal = 12.dp, vertical = 8.dp),
            Arrangement.spacedBy(if (wide) 8.dp else 16.dp), Alignment.CenterHorizontally) {
            Strip {
                Button("‹ 大厅", action = exit)
                Label("宝宝拼图", 23)
                if (wide) controls()
                Button(if (music) "♪ 音乐开" else "♪ 音乐关", music, toggle)
            }
            if (!wide) Strip { controls() }
            Strip {
                Label("${game.book + 1} / ${books.size}  ${book.title}", 16)
                Label("${game.count} / ${game.order.size} 块归位", 14, Teal)
            }
            val image = illustration(book, 1536)
            Box(Modifier.heightIn(max = boardHeight).clip(RoundedCornerShape(20.dp))
                .background(Color(0xFFF1E8CF)).padding(6.dp), Alignment.Center) {
                if (image == null) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1.4f), Alignment.Center) { Label("正在翻页…") }
                } else key(round) {
                    Board(game, image, hint, { hint = false }, onPlaced = { placed ->
                        save(placed)
                        playPlacement(placed.finished)
                        if (placed.finished) celebrating = true
                    }) { message = it }
                }
            }
            Label(when {
                game.finished -> "拼好啦！点「下一幅」继续玩吧！"
                hint -> "记住画面，选一块接着拼吧！"
                else -> message
            }, 14, Teal)
            Strip {
                Button(if (hint) "继续拼" else "看原图", hint) { hint = !hint }
                Button("重新拼") { start() }
                Button("上一幅") { start(game.book - 1) }
                Button("下一幅 ›", true) { start(next) }
            }
            Box(Modifier.clickable { credits = true }.padding(12.dp)) {
                Label("绘本来源与署名 · Book Dash", 13, Teal)
            }
        }
    }
    if (celebrating) {
        SuccessDialog(books[next], next == 0, active,
            stay = { celebrating = false }, advance = { start(next) })
    }
    if (gallery) Dialog(onDismissRequest = { gallery = false }) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.85f).background(Cream, Pill).padding(14.dp)) {
            Strip { Label("绘本画册", 20); Button("关闭") { gallery = false } }
            LazyVerticalGrid(GridCells.Adaptive(88.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 10.dp)) {
                itemsIndexed(books) { index, entry ->
                    Column(Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White)
                        .clickable { gallery = false; start(index) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                            illustration(entry, 320)?.let { Image(it, null, Modifier.fillMaxSize()) }
                        }
                        Label(entry.title, 13)
                    }
                }
            }
        }
    }
    if (credits) Dialog(onDismissRequest = { credits = false }) {
        Column(Modifier.background(Cream, Pill).verticalScroll(rememberScrollState()).padding(18.dp),
            Arrangement.spacedBy(12.dp)) {
            Strip { Label("绘本来源与署名", 18); Button("关闭") { credits = false } }
            SelectionContainer {
                BasicText("Book Dash · ${book.name}\n插画  ${book.artist}\n作者  ${book.author}\n\n" +
                    "截取原图的部分画面用于拼图。许可为 CC BY 4.0。\nhttps://creativecommons.org/licenses/by/4.0/\n\n" +
                    "原书\n${book.url}\n\n原图\n${book.original}", style = TextStyle(color = Ink, fontSize = 15.sp))
            }
        }
    }
}
