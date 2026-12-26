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
        icon = R.drawable.match3_rabbit,
        backdrop = R.drawable.match3_orchard,
        tagline = "和小兔一起摘水果"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
