package dev.local.balloons.lobby

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.local.gameapi.GameEntry

private val ink = Color(0xFF153E65)
private val pill = RoundedCornerShape(50)

@Composable
private fun Label(text: String, size: Int, color: Color = ink) {
    BasicText(text, style = TextStyle(color = color, fontSize = size.sp, fontWeight = FontWeight.Bold))
}

@Composable
private fun AudioButton(name: String, enabled: Boolean, toggle: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).clip(pill).clickable(role = Role.Button, onClick = toggle),
        contentAlignment = Alignment.Center) {
        Box(Modifier.background(if (enabled) Color.White else Color(0xFFD4F3FA), pill)
            .padding(horizontal = 16.dp, vertical = 8.dp)) {
            Label("$name  " + if (enabled) "开" else "关", 15, if (enabled) ink else Color(0xFF486884))
        }
    }
}

@Composable
fun LobbyScreen(games: List<GameEntry>, music: Boolean, sound: Boolean,
                onMusic: () -> Unit, onSound: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xFF1FC7EE))) {
        Image(painterResource(games.first().info.backdrop), null, Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds)
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val gap = (maxHeight * .024f).coerceIn(8.dp, 28.dp)
            val iconSize = (maxHeight * .106f).coerceIn(54.dp, 96.dp)
            val columns = if (maxWidth < 320.dp || games.size == 1) 1 else 2
            Column(Modifier.align(Alignment.TopCenter).widthIn(max = 560.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    AudioButton("音乐", music, onMusic)
                    AudioButton("音效", sound, onSound)
                }
                BasicText("游戏大厅", style = TextStyle(color = Color.White, fontSize = 36.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 3.sp,
                    shadow = Shadow(Color(0xFF087DB1), Offset(0f, 6f), 3f)))
                Spacer(Modifier.height(gap))
                games.chunked(columns).forEachIndexed { index, row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEachIndexed { offset, game ->
                            GameCard(game, index * columns + offset, iconSize,
                                Modifier.weight(1f).fillMaxHeight())
                        }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                }
                val context = LocalContext.current
                games.forEach { game ->
                    game.recordsIntent(context)?.let { records ->
                        Box(Modifier.shadow(3.dp, pill).background(Color.White, pill)
                            .clickable(role = Role.Button) { context.startActivity(records) }
                            .padding(horizontal = 20.dp, vertical = 13.dp)) {
                            Label("★  ${game.info.name} · 成就与战绩  ›", 15)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
}

private val accents = listOf(Color(0xFFC62954), Color(0xFF057957),
    Color(0xFF773AC1), Color(0xFF175EB3))

@Composable
private fun GameCard(game: GameEntry, position: Int, iconSize: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(24.dp)
    val accent = accents[position % accents.size]
    Column(modifier.shadow(5.dp, shape).background(Color.White, shape)
        .clickable(role = Role.Button, onClickLabel = "进入${game.info.name}") {
            context.startActivity(game.createIntent(context))
        }.padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painterResource(game.info.icon), null, Modifier.size(iconSize)
            .clip(RoundedCornerShape(20.dp)))
        Spacer(Modifier.height(6.dp))
        Label(game.info.name, 20)
        Spacer(Modifier.height(2.dp))
        BasicText(game.info.tagline, style = TextStyle(fontSize = 12.sp, color = Color(0xFF486884),
            textAlign = TextAlign.Center))
        Spacer(Modifier.height(9.dp))
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth(.86f).background(accent, pill).padding(vertical = 7.dp),
            contentAlignment = Alignment.Center) { Label("▶  开始", 15, Color.White) }
    }
}
