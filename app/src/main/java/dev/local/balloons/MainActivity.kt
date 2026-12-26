package dev.local.balloons

import android.content.Intent
import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import dev.local.gameapi.AudioSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import dev.local.balloons.lobby.LobbyMusic
import androidx.compose.runtime.*
import dev.local.balloons.lobby.LobbyScreen
import dev.local.balloons.registry.GameRegistry

class MainActivity : ComponentActivity() {
    private val audio by lazy { AudioSettings(this) }
    private val playlist by lazy { LobbyMusic(this) }
    private var navigation: Job? = null
    private var music by mutableStateOf(true)
    private var sound by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
        setContent {
            LobbyScreen(GameRegistry.games, music, sound,
                track = playlist.title, onNext = playlist::next,
                onOpen = ::openGame,
                onMusic = {
                    music = !music
                    audio.music = music
                    if (music) playlist.resume() else playlist.pause()
                },
                onSound = {
                    sound = !sound
                    audio.sound = sound
                })
        }
    }

    private fun openGame(intent: Intent) {
        if (navigation != null) return
        navigation = lifecycleScope.launch {
            if (music) {
                playlist.fadeOut()
                delay(150)
            }
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        music = audio.music
        sound = audio.sound
        if (music) playlist.resume()
    }

    override fun onPause() {
        navigation?.cancel()
        navigation = null
        playlist.pause()
        super.onPause()
    }
}
