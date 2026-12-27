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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.NativeCanvas
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.local.balloons.R
import dev.local.gameapi.GameEntry
import kotlinx.coroutines.isActive

private val ink = Color(0xFF16446A)
private val cream = Color(0xFFFFFBEB)
private val gold = Color(0xFFFFDF6B)
private val teal = Color(0xFF087D83)
private val compactWidth = 540.dp

@Composable
private fun Label(text: String, size: Int, color: Color = ink, modifier: Modifier = Modifier) {
    BasicText(text, modifier, style = TextStyle(color = color, fontSize = size.sp,
        lineHeight = (size + 5).sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center))
}

@Composable
private fun Modifier.illustrate(draw: LobbyArt.(NativeCanvas, Float, Float) -> Unit): Modifier {
    val art = remember { LobbyArt() }
    return drawBehind {
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.scale(density, density)
            art.draw(canvas, size.width / density, size.height / density)
            canvas.restore()
        }
    }
}

// The folded edge sits outside the clickable face. Give adjacent rows a little breathing room.
private fun Modifier.paper(radius: Int, face: Color = cream, edge: Color = Color(0xFFE8D7B7)): Modifier =
    drawBehind {
        val r = CornerRadius(radius.dp.toPx().coerceAtMost(size.minDimension / 2))
        drawRoundRect(Color(0x36104A8E), Offset(0f, 6.dp.toPx()), size, r)
        drawRoundRect(edge, Offset(0f, 3.dp.toPx()), size, r)
    }.clip(RoundedCornerShape(radius.dp)).background(face)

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
    val topInset = WindowInsets.safeDrawing.getTop(LocalDensity.current)
    // Read the clock only during drawing, so the buttons and game list never recompose per frame.
    Spacer(Modifier.fillMaxSize().drawWithCache {
        val layout = LobbyLayout(size.width.toDp().value.toInt(), size.height.toDp().value.toInt())
        val margin = if (layout.wide) (size.width - layout.panel.dp.toPx()) / 2 else size.width
        onDrawBehind {
            drawIntoCanvas {
                scene.draw(it.nativeCanvas, size.width, size.height, time,
                    size.width < compactWidth.toPx(), topInset.toFloat(), margin)
            }
        }
    })
}

@Composable
private fun AudioButton(name: String, enabled: Boolean, toggle: () -> Unit) {
    val tint = if (enabled) teal else Color(0xFF5A6978)
    Row(Modifier.heightIn(min = 48.dp).clip(CircleShape)
        .clickable(role = Role.Button, onClick = toggle), verticalAlignment = Alignment.CenterVertically) {
        Label("$name " + if (enabled) "开" else "关", 14, if (enabled) tint else Color.White,
            Modifier.background(if (enabled) cream else tint, CircleShape)
                .padding(horizontal = 10.dp, vertical = 9.dp))
    }
}

@Composable
private fun Heading(text: String, size: Int, modifier: Modifier = Modifier) {
    val shadow = Shadow(Color(0xCC064783), with(LocalDensity.current) { Offset(0f, 2.dp.toPx()) }, 1f)
    val title = buildAnnotatedString {
        if (text.startsWith("惠千朔")) withStyle(SpanStyle(color = gold)) { append("惠千朔") }
        append(text.removePrefix("惠千朔"))
    }
    BasicText(title, modifier, style = TextStyle(color = cream, fontSize = size.sp,
        fontWeight = FontWeight.Black, shadow = shadow, textAlign = TextAlign.Center))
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
            val layout = LobbyLayout(maxWidth.value.toInt(), height.value.toInt())
            val gap = layout.gap.dp
            val scroll = key(layout.wide) { rememberScrollState() }
            Column(Modifier.width(layout.panel.dp).verticalScroll(scroll).heightIn(min = height)
                .padding(vertical = gap), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.width(layout.header.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.weight(1f)) { Heading("惠千朔的游戏乐园", layout.title) }
                    AudioButton("音乐", music, onMusic)
                    AudioButton("音效", sound, onSound)
                }
                if (layout.wide) {
                    Row(Modifier.fillMaxWidth().padding(vertical = gap),
                        horizontalArrangement = Arrangement.spacedBy(layout.gutter.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Poster(games[selected], layout, onOpen)
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(gap)) {
                            PickerTitle(layout.compact)
                            GamePicker(games, selected, layout) { selectedId = it }
                            Records(games, onOpen, false)
                        }
                    }
                } else {
                    PickerTitle(layout.compact)
                    Poster(games[selected], layout, onOpen)
                    GamePicker(games, selected, layout) { selectedId = it }
                    Records(games, onOpen, layout.stackedRecords)
                }
                Player(music, track, onNext)
            }
        }
    }
}

@Composable
private fun PickerTitle(compact: Boolean) {
    Heading("选择游戏", if (compact) 19 else 24,
        Modifier.illustrate { canvas, w, h -> flourish(canvas, w, h) }.padding(horizontal = 34.dp))
}

@Composable
private fun GamePicker(games: List<GameEntry>, selected: Int, layout: LobbyLayout, select: (String) -> Unit) {
    val spacing = layout.spacing.dp
    val columns = if (LocalDensity.current.fontScale > 1.35f) 3 else layout.columns
    Column(Modifier.fillMaxWidth().selectableGroup().padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(spacing + 3.dp)) {
        games.indices.chunked(columns).forEach { row ->
            val inset = layout.rowInset(row.size, columns).dp
            Row(Modifier.fillMaxWidth().padding(horizontal = inset),
                horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { i ->
                    val game = games[i]
                    val active = i == selected
                    val shape = RoundedCornerShape(17.dp)
                    val tile = if (active) Modifier.paper(17, gold, Color(0xFFEB932A))
                        .border(2.dp, Color(0xFFFFFCDF), shape) else Modifier.paper(17)
                    Box(Modifier.weight(1f).then(tile)
                        .selectable(active, role = Role.RadioButton) { select(game.info.id) }) {
                        Column(Modifier.fillMaxWidth().padding(vertical = if (layout.compact) 5.dp else 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(game.info.icon), null, Modifier.size(layout.icon.dp))
                            Label(game.info.name, layout.name, if (active) Color(0xFF7C3716) else ink,
                                Modifier.padding(top = 3.dp))
                        }
                        if (active) Spacer(Modifier.align(Alignment.TopEnd).padding(2.dp).size(20.dp)
                            .illustrate { canvas, _, _ -> seal(canvas) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Records(games: List<GameEntry>, onOpen: (Intent) -> Unit, stacked: Boolean) {
    val context = LocalContext.current
    @Composable
    fun Buttons(modifier: Modifier) {
        games.forEach { game ->
            game.recordsIntent(context)?.let { records ->
                Row(modifier.heightIn(min = 48.dp).clip(CircleShape)
                    .background(Color(0xFF125D94)).clickable(role = Role.Button) { onOpen(records) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                    Spacer(Modifier.size(20.dp).illustrate { canvas, _, _ -> cup(canvas) })
                    Label("${game.info.name}战绩", 14, cream)
                }
            }
        }
    }
    if (stacked) {
        Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Buttons(Modifier.width(156.dp))
        }
    } else {
        Row(Modifier.widthIn(max = 372.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Buttons(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Poster(game: GameEntry, layout: LobbyLayout, onOpen: (Intent) -> Unit) {
    val context = LocalContext.current
    Column(Modifier.width(layout.poster.dp).paper(26)
        .illustrate { canvas, w, h -> postcard(canvas, w, h, layout.art.toFloat()) }
        .padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(game.info.icon), null, Modifier.size(layout.art.dp).padding(4.dp))
        Label(game.info.name, if (layout.compact) 22 else 27)
        Label(game.info.tagline, layout.subtitle, Color(0xFF48637B), Modifier.padding(vertical = 4.dp))
        Row(Modifier.padding(top = 6.dp).widthIn(min = 168.dp).heightIn(min = 48.dp)
            .paper(28, Color(0xFFE94833), Color(0xFFAF3422))
            .clickable(role = Role.Button, onClickLabel = "进入${game.info.name}") {
                onOpen(game.createIntent(context))
            }.padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            Spacer(Modifier.size(20.dp).illustrate { canvas, _, _ -> play(canvas, false) })
            Label("开始游戏", if (layout.compact) 18 else 20, Color.White)
        }
    }
}

@Composable
private fun Player(music: Boolean, track: String, onNext: () -> Unit) {
    Row(Modifier.widthIn(max = 328.dp).fillMaxWidth().paper(26).padding(start = 7.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val tint = if (music) teal else Color(0xFF728393)
        Box(Modifier.size(35.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
            Label("♫", 21, Color.White)
        }
        Label(if (music) "随机播放 · $track" else "大厅音乐已关闭", 14, ink, Modifier.weight(1f))
        Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled = music,
            role = Role.Button, onClickLabel = "下一首", onClick = onNext), contentAlignment = Alignment.Center) {
            Box(Modifier.size(35.dp).background(tint, CircleShape), contentAlignment = Alignment.Center) {
                Spacer(Modifier.size(20.dp).illustrate { canvas, _, _ -> play(canvas, true) })
            }
        }
    }
}
