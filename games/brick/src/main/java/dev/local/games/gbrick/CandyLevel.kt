package dev.local.games.gbrick

internal enum class Goal(val title: String, val hint: String) {
    HARVEST("收集果冻", "打碎足够的果冻就能过关"),
    STAR("摘星星", "打碎所有带金星的果冻"),
    SHELL("敲开巧克力", "敲掉所有巧克力外壳即可"),
    CLEAR("清空果冻", "打碎全部果冻，巧克力要打两次"),
    CROWN("挑战皇冠", "击碎全部皇冠，每个皇冠有三层")
}

internal class CandyLevel(val name: String, val goal: Goal, vararg val rows: String) {
    fun build(): MutableList<Tile> {
        val tiles = mutableListOf<Tile>()
        for ((row, line) in rows.withIndex()) {
            require(line.length == 8)
            for ((col, tag) in line.withIndex()) {
                if (tag == '.') continue
                val gift = when (tag) {
                    'W' -> Gift.WIDE
                    'L' -> Gift.LIFE
                    'F' -> Gift.FIRE
                    'S' -> Gift.SHIELD
                    'o', '*', '#', '!', 'K' -> null
                    else -> error("Unknown candy $tag")
                }
                val hits = when (tag) {
                    '#' -> 2
                    'K' -> 3
                    else -> 1
                }
                tiles += Tile(22f + col*40, 126f + row*23, row % 6, hits, gift,
                    star = tag == '*', burst = tag == '!', crown = tag == 'K')
            }
        }
        return tiles
    }
}

// Slot order is part of brick/2. Keep existing boards stable when adding levels.
// . space, o jelly, * star, # chocolate, ! popping candy, K crown, W/L/F/S gifts.
internal val levels = listOf(
    CandyLevel("草莓初遇", Goal.HARVEST,
        ".oooooo.", "oooooooo", "oo!oo!oo", "oooooooo", ".oWooLo.", "..oooo.."),
    CandyLevel("星星果酱", Goal.STAR,
        "...oo...", ".oo**oo.", "oo!oo!oo", "*oooooo*", ".oW..Fo.", "..o**o.."),
    CandyLevel("可可夹心", Goal.SHELL,
        ".oooooo.", "o##oo##o", "oo!oo!oo", ".o#oo#o.", "ooWooSoo", ".o#..#o."),
    CandyLevel("甜甜圈", Goal.CLEAR,
        "..o##o..", ".o!oo!o.", "oo....oo", "oW....Lo", ".oo!!oo.", "..oFFo.."),
    CandyLevel("草莓小王冠", Goal.CROWN,
        "...KK...", ".oo##oo.", "o#!oo!#o", "oo....oo", ".oFSSWo.", "..o!!o.."),

    CandyLevel("橙汁喷泉", Goal.HARVEST,
        "o..oo..o", "!oo##oo!", ".oooooo.", "..o!!o..", ".o#oo#o.", "oWooooFo", "oo.oo.oo"),
    CandyLevel("流星汽水", Goal.STAR,
        "*oo..oo*", "o#o!!o#o", ".o*oo*o.", "..oFFo..", ".o!oo!o.", "o#o..o#o", "*oS..Lo*"),
    CandyLevel("巧克力桥", Goal.SHELL,
        "..####..", ".#!oo!#.", "o#oooo#o", "o!....!o", "o#....#o", "ooF..Woo", "#o#..#o#"),
    CandyLevel("橘子风车", Goal.CLEAR,
        "...o!o..", ".o.#o...", "o!o#..o.", ".oW!!Foo", "..o.#o!o", "...o#.o.", "..o!o..."),
    CandyLevel("橘子双子塔", Goal.CROWN,
        ".K....K.", "o#o..o#o", "o!o..o!o", "oo####oo", ".o!oo!o.", ".oSooLo.", "W..FF..W"),

    CandyLevel("青柠冰山", Goal.HARVEST,
        "...oo...", "..o!!o..", ".o#oo#o.", "o#oFFo#o", "oo!oo!oo", ".oooooo.", "o##oo##o", "oW.!!.So"),
    CandyLevel("薄荷蝴蝶", Goal.STAR,
        "oo....oo", "o*o..o*o", "o#*!!*#o", ".o!oo!o.", "..oSSo..", ".o!oo!o.", "o#*FF*#o", "*oo..oo*"),
    CandyLevel("可可棋盘", Goal.SHELL,
        "#o#oo#o#", "o!o##o!o", ".#o..o#.", "oFo##oFo", "#o!oo!o#", "o.o##o.o", ".#oSSo#.", "..o!!o.."),
    CandyLevel("苏打泡泡", Goal.CLEAR,
        ".o!..!o.", "o..oo..o", "W..##..S", ".o!..!o.", "..oFFo..", ".o!oo!o.", ".o....o.", "..o!!o.."),
    CandyLevel("翡翠城堡", Goal.CROWN,
        "K..KK..K", "#oo##oo#", "o!!oo!!o", "o#o..o#o", "oSo..oLo", ".o####o.", ".o!FF!o.", "oW....Wo"),

    CandyLevel("葡萄彩虹", Goal.HARVEST,
        "..oooo..", ".o#!!#o.", "o#oooo#o", "o!oFFo!o", "o#o..o#o", "oWo..oSo", "o!....!o", "o#o..o#o", ".o!..!o."),
    CandyLevel("银河糖雨", Goal.STAR,
        ".**..**.", "o##oo##o", "!oo**oo!", ".o!oo!o.", "*o#FF#o*", "o#o..o#o", "o!oSSo!o", ".o*oo*o.", "..o!!o.."),
    CandyLevel("黑巧迷宫", Goal.SHELL,
        "########", "!oooooo!", "#.oFFo.#", "#.!##!.#", "o.#..#.o", "!.#..#.!", "#.oSSo.#", "#oo!!oo#", "o!....!o"),
    CandyLevel("彩糖烟花", Goal.CLEAR,
        "!o.##.o!", ".!oFFo!.", "..o!!o..", "o.#oo#.o", "S!o..o!L", "o.#oo#.o", "..o!!o..", ".!oWWo!.", "!o....o!"),
    CandyLevel("糖果大王", Goal.CROWN,
        "K..KK..K", "#oo##oo#", "o!!oo!!o", ".o#KK#o.", "o#o##o#o", "o!oFFo!o", ".o!oo!o.", "oS#LL#So", "W..!!..W")
)
