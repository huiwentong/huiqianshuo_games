package dev.local.games.gbrick

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "brick",
        name = "打砖块",
        icon = R.drawable.brick_icon,
        backdrop = R.drawable.brick_backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
