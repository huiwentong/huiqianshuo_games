package dev.local.balloons

import android.content.Context
import android.content.Intent
import dev.local.gameapi.GameEntry
import dev.local.gameapi.GameInfo
import dev.local.games.balloon.R

object BalloonGameEntry : GameEntry {
    internal const val RECORDS = "balloon.records"
    override val info = GameInfo("balloon", "快乐戳气球", R.drawable.balloon_icon,
        R.drawable.balloon_meadow, "戳气球，收集闪亮星星！")
    override fun createIntent(context: Context) = Intent(context, BalloonActivity::class.java)
    override fun recordsIntent(context: Context) = createIntent(context).putExtra(RECORDS, true)
}
