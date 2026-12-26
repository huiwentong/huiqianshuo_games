package dev.local.games.gmatch3

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "match3",
        name = "消消乐",
        icon = R.drawable.match3_icon,
        backdrop = R.drawable.match3_backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
