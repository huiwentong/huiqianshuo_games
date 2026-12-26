package dev.local.games.gsmartdraw

import android.graphics.*
import androidx.core.graphics.PathParser


val stampNames = listOf("恐龙", "小狗", "兔子", "猫咪", "三角形", "方形", "圆形", "六边形", "五角星")

private val stamps = listOf(
    "M3 32 Q13 35 22 24 L19 17 L26 19 L26 11 L32 15 Q36 3 47 8 L59 14 L57 23 L43 23 L43 26 L53 27 Q53 33 41 32 L39 36 L46 38 L44 42 L37 40 L35 47 L40 56 H29 L26 46 L20 48 L21 56 H10 L14 43 Q5 41 3 32 Z",
    "M13 29 L33 29 L37 16 Q40 5 50 12 L53 19 L62 20 Q62 31 50 30 L46 41 L45 56 H36 L35 44 L23 44 L20 56 H10 L12 37 Q0 31 5 18 Q8 27 13 29 Z",
    "M16 52 C2 54 4 39 13 42 Q14 30 27 28 Q11 6 20 4 Q26 2 34 22 Q34 1 42 3 Q50 5 42 23 Q56 25 57 37 Q56 45 43 45 L50 53 Q53 58 41 57 H22 Q17 57 16 52 Z",
    "M20 52 C2 50 0 25 11 25 Q16 25 13 33 Q10 43 21 45 Q19 37 28 31 Q22 24 26 8 L36 15 H45 L55 8 Q61 29 49 33 L52 53 Q56 59 43 57 H24 Z",
    "M32 5 L61 56 H3 Z", "M7 7 H57 V57 H7 Z",
    "M32 5 A27 27 0 1 0 32 59 A27 27 0 1 0 32 5 Z",
    "M18 7 H46 L61 32 L46 57 H18 L3 32 Z",
    "M32 2 L41 22 L63 24 L46 40 L51 61 L32 50 L13 61 L18 40 L1 24 L23 22 Z"
).map { PathParser.createPathFromPathData(it)!! }

fun stamp(canvas: Canvas, index: Int, x: Float, y: Float, size: Float, paint: Paint) {
    canvas.save()
    canvas.translate(x - size / 2, y - size / 2)
    canvas.scale(size / 64, size / 64)
    canvas.drawPath(stamps[index], paint)
    canvas.restore()
}
