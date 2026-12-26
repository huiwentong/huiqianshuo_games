package dev.local.games.gtank

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo

object Entry : GameEntry {
    override val enabled = true
    override val info = GameInfo(
        id = "tank",
        name = "双人坦克大战",
        icon = R.drawable.tank_icon,
        backdrop = R.drawable.tank_backdrop,
        tagline = "双人同屏，守基地、攻堡垒、战乱军"
    )

    override fun createIntent(context: Context) = Intent(context, GameActivity::class.java)
}
