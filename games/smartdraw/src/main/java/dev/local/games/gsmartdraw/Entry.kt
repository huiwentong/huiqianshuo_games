package dev.local.games.gsmartdraw

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "smartdraw",
        name = "智慧画图",
        icon = R.drawable.smartdraw_icon,
        backdrop = R.drawable.smartdraw_backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
