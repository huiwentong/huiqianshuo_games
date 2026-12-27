package dev.local.balloons.lobby

fun main() {
    // Default text scale. The longer labels appear in the second row.
    for (width in 320..1440 step 4) {
        for (height in listOf(360, 390, 640, 760, 800, 960, 1280)) {
            val layout = LobbyLayout(width, height)
            with(layout) {
                check(panel <= width && header <= panel && poster <= panel)
                check(!wide || poster + gutter + picker == panel)
                check(poster - 16 >= 16 * subtitle) { "Tagline at ${width}x$height" }
                check(columns == 4)
                for (count in listOf(4, 3)) {
                    val tile = (picker - 2 * rowInset(count, columns) - spacing * (count - 1)) / count
                    check(tile >= icon && tile >= name * (if (count == 4) 5 else 6)) {
                        "Card at ${width}x$height"
                    }
                }
                check(rowInset(3, columns) > 0)
            }
        }
    }
    check(LobbyLayout(260, 540).columns == 3)
    check(LobbyLayout(640, 360).wide)
    check(!LobbyLayout(800, 1280).wide)
    println("Lobby layout passed")
}
