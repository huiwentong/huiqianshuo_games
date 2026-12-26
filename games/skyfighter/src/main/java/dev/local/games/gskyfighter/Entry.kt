package dev.local.games.gskyfighter

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "skyfighter",
        name = "无敌打飞机",
        icon = R.drawable.skyfighter_icon,
        backdrop = R.drawable.skyfighter_backdrop,
        tagline = "拖动战机，弹反敌火，迎战宇宙母舰"
    )

    override fun recordsIntent(context: Context) = createIntent(context).putExtra("records", true)
    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
