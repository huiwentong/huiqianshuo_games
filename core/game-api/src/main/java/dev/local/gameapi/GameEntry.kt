package dev.local.gameapi

import android.content.Context
import android.content.Intent

data class GameInfo(val id: String, val name: String, val icon: Int, val backdrop: Int, val tagline: String)

interface GameEntry {
    val info: GameInfo
    fun createIntent(context: Context): Intent
    fun recordsIntent(context: Context): Intent? = null
}
