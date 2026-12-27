package dev.local.games.gbabypuzzle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val DurationMs = 2200

@Composable
internal fun SuccessDialog(next: Book, wrap: Boolean, active: Boolean,
                           stay: () -> Unit, advance: () -> Unit) {
    Dialog(onDismissRequest = stay, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val time = remember { Animatable(0f) }
        LaunchedEffect(active) {
            if (active && time.value < 1f) {
                time.animateTo(1f, tween(((1f - time.value) * DurationMs).toInt(), easing = LinearEasing))
            }
        }
        val showCard by remember { derivedStateOf { time.value >= .16f } }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Confetti { time.value }
            // Leave the completed illustration visible for the first burst.
            if (showCard) {
                val thumbnail = illustration(next, 320)
                Column(
                    Modifier.safeDrawingPadding().padding(16.dp).widthIn(max = 336.dp)
                        .fillMaxWidth().graphicsLayer {
                            val t = ((time.value - .16f) / .15f).coerceIn(0f, 1f)
                            val scale = 1f - .25f * (1f - t) * cos(t * 5f)
                            scaleX = scale
                            scaleY = scale
                            alpha = (t * 3f).coerceAtMost(1f)
                        }.background(Cream, RoundedCornerShape(28.dp))
                        .verticalScroll(rememberScrollState()).padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Label("★  ★  ★", 24, Color(0xFFEE9C1C))
                    Label("拼图成功！", 26, Teal)
                    Label(if (wrap) "要回到第一关再玩一次吗？" else "要进入下一关吗？", 17)
                    Row(Modifier.fillMaxWidth().background(Color(0xFFFFEEC6), RoundedCornerShape(16.dp))
                        .padding(8.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                        Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))) {
                            if (thumbnail != null) Image(thumbnail, null, Modifier.fillMaxSize())
                        }
                        Label(next.title, 16)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Button("再看看", action = stay)
                        Button(if (wrap) "回到第一关" else "进入下一关", true, advance)
                    }
                }
            }
        }
    }
}

private val colors = listOf(0xFFFFCA38, 0xFFFF7967, 0xFF55E5C3, 0xFF76CAFF, 0xFFFF8AC6, 0xFFBD9EFF)
    .map { Color(it) }

private class Ribbon(index: Int) {
    val left = index % 2 == 0
    val color = colors.random()
    val delay = Random.nextFloat() * .38f
    val speed = .13f + Random.nextFloat() * .55f
    val lift = 1.35f + Random.nextFloat() * .72f
    val spin = Random.nextInt(-480, 480)
    val phase = Random.nextFloat() * 6.28f
    val width = 5f + Random.nextFloat() * 5f
}

@Composable
private fun Confetti(progress: () -> Float) {
    val ribbons = remember { List(112, ::Ribbon) }
    Canvas(Modifier.fillMaxSize()) {
        val elapsed = progress() * DurationMs / 1000f
        if (elapsed >= DurationMs / 1000f) return@Canvas
        for (r in ribbons) {
            val t = elapsed - r.delay
            if (t < 0f) continue
            val x = .035f + r.speed * t + .018f * sin(t * 9f + r.phase)
            val y = .81f - r.lift * t + 1.22f * t * t
            if (y > 1.04f) continue
            val center = Offset(size.width * (if (r.left) x else 1f - x), size.height * y)
            val width = r.width.dp.toPx()
            val height = width * (.25f + 1.5f * abs(cos(t * 8f + r.phase)))
            rotate(r.phase * 57f + t * r.spin, center) {
                drawRoundRect(r.color, center - Offset(width / 2, height / 2), Size(width, height),
                    CornerRadius(width * .25f), alpha = ((2.2f - elapsed) * 3f).coerceIn(0f, 1f))
            }
        }
    }
}
