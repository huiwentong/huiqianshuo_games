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
            val gap = (maxHeight * 0.035f).coerceIn(8.dp, 38.dp)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.widthIn(max = 460.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    AudioButton("音乐", music, onMusic)
                    AudioButton("音效", sound, onSound)
                }
                Spacer(Modifier.height(gap))
                BasicText("游戏大厅", style = TextStyle(color = Color.White, fontSize = 40.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 3.sp,
                    shadow = Shadow(Color(0xFF087DB1), Offset(0f, 6f), 3f)))
                Spacer(Modifier.height(gap))
                games.forEach { GameCard(it) }
            }
        }
    }
}

@Composable
private fun GameCard(game: GameEntry) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.shadow(5.dp, shape).background(Color.White, shape)
            .clickable(role = Role.Button, onClickLabel = "进入游戏") {
                context.startActivity(game.createIntent(context))
            }.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(game.info.icon), null, Modifier.size(68.dp)
                    .clip(RoundedCornerShape(20.dp)))
                Spacer(Modifier.width(14.dp))
                Column {
                    Label(game.info.name, 24)
                    Spacer(Modifier.height(4.dp))
                    Label(game.info.tagline, 14, Color(0xFF486884))
                }
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.fillMaxWidth().background(Color(0xFFE68A17), pill).padding(bottom = 4.dp)
                .background(Color(0xFFFFD34D), pill).padding(vertical = 10.dp),
                contentAlignment = Alignment.Center) { Label("▶  进入游戏", 20, Color(0xFF613705)) }
        }
        game.recordsIntent(context)?.let { records ->
            Spacer(Modifier.height(14.dp))
            Box(Modifier.shadow(3.dp, pill).background(Color.White, pill)
                .clickable(role = Role.Button) { context.startActivity(records) }
                .padding(horizontal = 24.dp, vertical = 12.dp)) {
                Label("★  我的成就与战绩  ›", 17)
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}
