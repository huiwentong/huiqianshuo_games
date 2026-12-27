package dev.local.balloons.lobby

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.local.balloons.R
import dev.local.gameapi.GameEntry
import kotlinx.coroutines.isActive

private val gold = Color(0xFFFFDD79)
private val ink = Color(0xFF281E50)
private val glass = Color(0xDB154681)
private val compactWidth = 540.dp
private val accents = listOf(Color(0xFFFF97C7), Color(0xFF77FBD0), gold, Color(0xFF89DFFF))

@Composable
private fun Label(text: String, size: Int, color: Color = Color.White, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size.sp,
        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
}

@Composable
private fun Sky() {
    val resources = LocalContext.current.resources
    val scene = remember(resources) {
        CloudPostOffice(
            BitmapFactory.decodeResource(resources, R.drawable.lobby_sky),
            BitmapFactory.decodeResource(resources, R.drawable.lobby_characters),
            BitmapFactory.decodeResource(resources, R.drawable.lobby_toys)
        )
    }
    val owner = LocalLifecycleOwner.current
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!ValueAnimator.areAnimatorsEnabled()) return@repeatOnLifecycle
            val start = withFrameMillis { it } - time
            var frame = -1L
            while (isActive) {
                withFrameMillis { now ->
                    val next = (now - start) * 30 / 1000
                    if (next != frame) {
                        frame = next
                        time = (now - start) % CloudPostOffice.PERIOD_MS
                    }
                }
            }
        }
    }
    // Read the clock only during drawing, so the buttons and game list never recompose per frame.
    Canvas(Modifier.fillMaxSize()) {
        drawIntoCanvas {
            scene.draw(it.nativeCanvas, size.width, size.height, time, size.width < compactWidth.toPx())
        }
    }
}

@Composable
private fun AudioButton(name: String, enabled: Boolean, toggle: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(CircleShape)
        .clickable(role = Role.Button, onClick = toggle), contentAlignment = Alignment.Center) {
        Label("$name " + if (enabled) "开" else "关", 14,
            if (enabled) Color.White else Color(0xFFC6C3DF),
            Modifier.background(if (enabled) glass else ink, CircleShape)
                .padding(horizontal = 12.dp, vertical = 9.dp))
    }
}

@Composable
fun LobbyScreen(games: List<GameEntry>, music: Boolean, sound: Boolean, track: String,
                onNext: () -> Unit, onOpen: (Intent) -> Unit, onMusic: () -> Unit, onSound: () -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf(games.first().info.id) }
    val selected = games.indexOfFirst { it.info.id == selectedId }.coerceAtLeast(0)
    Box(Modifier.fillMaxSize()) {
        Sky()
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            val height = maxHeight
            val gap = (height * .017f).coerceIn(6.dp, 20.dp)
            val wide = maxWidth >= 640.dp && maxWidth > height
            val compact = maxWidth < compactWidth
            val scroll = key(wide) { rememberScrollState() }
            val panelWidth = if (wide) (maxWidth * .66f).coerceIn(568.dp, 1100.dp)
                else (maxWidth * .72f).coerceIn(360.dp, 560.dp)
            Column(Modifier.widthIn(max = panelWidth).fillMaxWidth()
                .verticalScroll(scroll).heightIn(min = height)
                .padding(horizontal = 16.dp, vertical = gap),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Label("惠千朔的游戏乐园", 16, modifier = Modifier.weight(1f)
                        .background(glass, CircleShape).padding(vertical = 9.dp))
                    AudioButton("音乐", music, onMusic)
                    AudioButton("音效", sound, onSound)
                }
                if (wide) {
                    Row(Modifier.fillMaxWidth().padding(vertical = gap),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(.42f)) {
                            Poster(games[selected], accents[selected % accents.size],
                                (height - 360.dp).coerceIn(100.dp, 260.dp), onOpen)
                        }
                        Column(Modifier.weight(.58f), horizontalAlignment = Alignment.CenterHorizontally) {
                            PickerTitle()
                            GamePicker(games, selected, gap) { selectedId = it }
                            Records(games, onOpen)
                        }
                    }
                } else {
                    PickerTitle(Modifier.padding(vertical = gap))
                    Poster(games[selected], accents[selected % accents.size],
                        if (compact) (height - 640.dp).coerceIn(86.dp, 210.dp)
                        else (height - 540.dp).coerceIn(100.dp, 260.dp), onOpen)
                    GamePicker(games, selected, gap) { selectedId = it }
                    Records(games, onOpen, compact)
                }
                Row(Modifier.fillMaxWidth().background(Color(0xFF41376B), CircleShape)
                    .padding(start = 12.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Label("♫", 20, gold, Modifier.background(ink, CircleShape).padding(7.dp))
                    Label(if (music) "随机播放 · $track" else "大厅音乐已关闭", 14, modifier = Modifier.weight(1f))
                    Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = music,
                        role = Role.Button, onClickLabel = "下一首", onClick = onNext),
                        contentAlignment = Alignment.Center) {
                        Label("▶▏", 18, if (music) gold else Color.Gray)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerTitle(modifier: Modifier = Modifier) {
    Label("✧   选择游戏   ✧", 22, gold, modifier
        .background(glass, CircleShape).padding(horizontal = 16.dp, vertical = 4.dp))
}

@Composable
private fun GamePicker(games: List<GameEntry>, selected: Int, gap: Dp, select: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(top = gap)) {
        val columns = if (maxWidth < 320.dp) 3 else 4
        val spacing = if (maxWidth < 360.dp) 4.dp else 8.dp
        Column(Modifier.fillMaxWidth().selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(spacing)) {
            games.indices.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    row.forEach { i ->
                        val game = games[i]
                        val shape = RoundedCornerShape(16.dp)
                        Column(Modifier.weight(1f).clip(shape)
                            .background(if (i == selected) Color(0xFF635298) else glass)
                            .border(2.dp, if (i == selected) gold else Color.Transparent, shape)
                            .selectable(i == selected, role = Role.RadioButton) { select(game.info.id) }
                            .padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(game.info.icon), null, Modifier.size(40.dp))
                            Label(game.info.name, 12, if (i == selected) gold else Color.White,
                                Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Records(games: List<GameEntry>, onOpen: (Intent) -> Unit, compact: Boolean = false) {
    val context = LocalContext.current
    @Composable
    fun Buttons(modifier: Modifier) {
        games.forEach { game ->
            game.recordsIntent(context)?.let { records ->
                Label("🏆 ${game.info.name}战绩", 14, modifier = modifier
                    .clip(CircleShape).background(glass).clickable(role = Role.Button) { onOpen(records) }
                    .padding(vertical = 15.dp))
            }
        }
    }
    // Leave room on both sides of the score buttons for the cottage and the plane.
    if (compact) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { Buttons(Modifier.width(148.dp)) }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Buttons(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Poster(game: GameEntry, accent: Color, artSize: Dp, onOpen: (Intent) -> Unit) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(32.dp)
    Column(Modifier.fillMaxWidth().clip(shape)
        .background(Brush.verticalGradient(listOf(Color(0xFF514698), Color(0xFF302961))))
        .border(1.dp, Color(0x60FFFFFF), shape).padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(artSize), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = minOf(size.width * .45f, size.height * .82f)
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = .55f), Color.Transparent),
                    center, radius), radius)
                rotate(-13f) {
                    drawOval(Color(0x85FFFFFF), center - Offset(radius, radius * .32f),
                        Size(radius * 2, radius * .64f), style = Stroke(1.dp.toPx()))
                    drawCircle(gold, 5.dp.toPx(), center + Offset(radius, 0f))
                    drawCircle(accent, 8.dp.toPx(), center - Offset(radius, 0f))
                }
            }
            Image(painterResource(game.info.icon), null, Modifier.size(artSize * .79f))
        }
        Label(game.info.name, 25)
        Label(game.info.tagline, 14, Color(0xFFE5DFFF), Modifier.padding(4.dp))
        Box(Modifier.padding(top = 8.dp).background(Color(0xFFE49149), CircleShape)
            .padding(bottom = 4.dp).clip(CircleShape).background(gold)
            .clickable(role = Role.Button, onClickLabel = "进入${game.info.name}") {
                onOpen(game.createIntent(context))
            }.padding(horizontal = 40.dp, vertical = 13.dp)) {
            Label("▶  开始游戏", 18, ink)
        }
    }
}
