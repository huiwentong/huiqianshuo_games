package dev.local.games.gmatch3

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "match3",
        name = "消消乐",
        icon = R.drawable.match3_icon,
        backdrop = R.drawable.match3_backdrop,
        tagline = "宝石连锁大挑战"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
