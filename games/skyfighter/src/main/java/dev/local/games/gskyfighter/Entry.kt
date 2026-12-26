package dev.local.games.gskyfighter

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = false
    override val info = GameInfo(
        id = "skyfighter",
        name = "无敌打飞机",
        icon = R.drawable.skyfighter_icon,
        backdrop = R.drawable.skyfighter_backdrop,
        tagline = "开发预览"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
