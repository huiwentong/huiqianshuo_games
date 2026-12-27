package dev.local.games.gbabypuzzle

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

@Composable
private fun Piece(image: ImageBitmap, side: Int, id: Int, modifier: Modifier, alpha: Float = 1f) {
    Canvas(modifier) {
        val col = id % side
        val row = id / side
        val x = image.width * col / side
        val y = image.height * row / side
        drawImage(image, srcOffset = IntOffset(x, y),
            srcSize = IntSize(image.width * (col + 1) / side - x, image.height * (row + 1) / side - y),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = alpha)
    }
}

@Composable
internal fun Board(game: Puzzle, image: ImageBitmap, hint: Boolean, hideHint: () -> Unit,
                   onMove: (Puzzle) -> Unit, onSolved: () -> Unit, message: (String) -> Unit) {
    var selected by remember { mutableStateOf<Int?>(null) }
    var drag by remember { mutableStateOf<Offset?>(null) }
    val current by rememberUpdatedState(game)
    val side = game.side
    fun choose(id: Int) {
        hideHint()
        selected = id
        message("放到左边相同的图案上")
    }
    fun place(id: Int, target: Int) {
        drag = null
        val next = current.drop(id, target, onSolved)
        if (next == current) {
            message("再试试别的位置吧！")
        } else {
            selected = null
            onMove(next)
            message("拼对啦！")
        }
    }

    BoxWithConstraints(contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val gap = with(density) { 6.dp.roundToPx() }
        val columns = side - 1
        val rows = if (side == 2) 4 else 5
        val available = constraints.maxWidth - gap * (columns + 2)
        val board = minOf(available * rows / (rows + columns), constraints.maxHeight) / side * side
        if (board <= gap * (rows - 1)) return@BoxWithConstraints
        val cell = board / side
        val tile = (board - gap * (rows - 1)) / rows
        val trayX = board + 2 * gap
        val total = trayX + tile * columns + (columns - 1) * gap
        fun square(x: Int, y: Int, width: Int) = Modifier.absoluteOffset { IntOffset(x, y) }
            .size(with(density) { width.toDp() })
        val hover = drag?.let { targetAt(it.x, it.y, board, side) }
        Box(Modifier.size(with(density) { total.toDp() }, with(density) { board.toDp() })) {
            Box(square(0, 0, board).clip(RoundedCornerShape(14.dp)).background(Color.White)) {
                for (id in game.order.indices) {
                    val filled = game.locked(id) || hint
                    var mod = square(id % side * cell, id / side * cell, cell)
                    if (!filled) {
                        mod = mod.border(if (hover == id) 3.dp else 1.dp,
                            if (hover == id) Teal else Color(0xFFACC6B6))
                            .semantics { contentDescription = "位置 ${id + 1}" }
                            .clickable { selected?.let { place(it, id) } }
                    }
                    Piece(image, side, id, mod, if (filled) 1f else .36f)
                }
            }
            game.order.forEachIndexed { i, id ->
                if (game.locked(id)) return@forEachIndexed
                val x = trayX + i % columns * (tile + gap)
                val y = i / columns * (tile + gap)
                val shape = RoundedCornerShape(9.dp)
                val frame = if (selected == id) Modifier.border(3.dp, Color(0xFFFFAB24), shape)
                            else Modifier.border(1.dp, Color.White, shape)
                Piece(image, side, id, square(x, y, tile).clip(shape).then(frame)
                    .semantics { contentDescription = "图块 ${id + 1}" }
                    .pointerInput(id, x, y, board) {
                        detectDragGestures(
                            onDragStart = { choose(id) },
                            onDragCancel = { drag = null },
                            onDragEnd = { drag?.let { place(id, targetAt(it.x, it.y, board, side)) } }
                        ) { change, _ ->
                            change.consume()
                            drag = change.position + Offset(x.toFloat(), y.toFloat())
                        }
                    }.clickable { choose(id) })
            }
            val point = drag
            val moving = selected
            if (point != null && moving != null) {
                Piece(image, side, moving, square(point.x.roundToInt() - cell / 2,
                    point.y.roundToInt() - cell / 2, cell).border(2.dp, Teal), .87f)
            }
        }
    }
}
