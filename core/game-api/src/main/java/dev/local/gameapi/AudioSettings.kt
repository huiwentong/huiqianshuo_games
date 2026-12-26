package dev.local.gameapi

import android.content.Context

/** These keys are shared with the original standalone game. */
class AudioSettings(context: Context) {
    private val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
    var music: Boolean
        get() = prefs.getBoolean("music", true)
        set(value) { prefs.edit().putBoolean("music", value).apply() }
    var sound: Boolean
        get() = prefs.getBoolean("sound", true)
        set(value) { prefs.edit().putBoolean("sound", value).apply() }
}
