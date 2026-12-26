package dev.local.games.gbabypuzzle

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "babypuzzle",
        name = "宝宝拼图",
        icon = R.drawable.babypuzzle_icon,
        backdrop = R.drawable.babypuzzle_backdrop,
        tagline = "拖一拖，拼出 20 幅绘本故事"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
