package dev.local.games.gbrick

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "brick",
        name = "打砖块",
        icon = R.drawable.brick_candy_icon,
        backdrop = R.drawable.brick_candy_clouds,
        tagline = "弹碎果冻，摘星夺冠"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
