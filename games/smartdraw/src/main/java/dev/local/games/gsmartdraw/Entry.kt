package dev.local.games.gsmartdraw

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "smartdraw",
        name = "智慧画图",
        icon = R.drawable.smartdraw_icon,
        backdrop = R.drawable.smartdraw_backdrop,
        tagline = "画彩线，盖图章，双击涂颜色"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
