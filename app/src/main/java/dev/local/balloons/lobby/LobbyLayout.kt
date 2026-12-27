package dev.local.balloons.lobby

/** Dimensions in dp inside the safe drawing area. Very short windows can still scroll. */
internal class LobbyLayout(width: Int, height: Int) {
    val wide = width >= 600 && width > height
    val compact = if (wide) height < 480 else width < 540
    val stackedRecords = !wide && width < 740
    val gap = ((if (wide) height - 80 else height - 280) / 46).coerceIn(6, 18)
    val panel = if (wide) (width * 2 / 3).coerceIn(570, 1080).coerceAtMost(maxOf(500, width * 4 / 5))
        else (width * 7 / 10).coerceIn(360, 560).coerceAtMost((width - 20).coerceAtLeast(1))
    val header = if (wide) minOf(panel, width * 7 / 10) else panel
    val gutter = if (wide) (panel / 36).coerceIn(12, 28) else 0
    val poster = if (wide) maxOf(210, (panel - gutter) * 41 / 100) else minOf(panel, width * 3 / 4, 420)
    val picker = if (wide) panel - gutter - poster else panel
    val spacing = (picker / 40).coerceIn(5, 12)
    val title = minOf(if (compact) 21 else 29, (header - 148) / 9).coerceAtLeast(15)
    val name = if (picker < 356) 12 else if (picker < 426) 13 else 15
    val subtitle = ((poster - 20) / 16).coerceIn(12, 15)
    val columns = if (picker < 270) 3 else 4

    // Extra width in a short last row keeps long game names on one line.
    fun rowInset(count: Int, columns: Int): Float {
        val cell = (picker + spacing).toFloat() / columns
        return ((picker + spacing - maxOf(cell, 91f) * count) / 2).coerceAtLeast(0f)
    }

    val icon = minOf(
        (picker - 3 * spacing) / 4 - 12,
        if (wide) (height - 185) / 5 else (height - 360) / 8
    ).coerceIn(36, 76)
    val art = if (wide) (height - 294).coerceIn(64, minOf(poster - 48, 260))
        else (height - 2 * icon - (if (stackedRecords) 530 else 480))
            .coerceIn(76, minOf(poster, 260).coerceAtLeast(76))
}
