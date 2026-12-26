package dev.local.games.g__ID__

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "__ID__",
        name = "__NAME__",
        icon = R.drawable.__ID___icon,
        backdrop = R.drawable.__ID___backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
