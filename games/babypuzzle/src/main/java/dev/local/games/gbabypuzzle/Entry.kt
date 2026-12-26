package dev.local.games.gbabypuzzle

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "babypuzzle",
        name = "宝宝拼图",
        icon = R.drawable.babypuzzle_icon,
        backdrop = R.drawable.babypuzzle_backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
