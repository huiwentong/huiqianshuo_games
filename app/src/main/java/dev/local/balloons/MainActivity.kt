package dev.local.balloons

import android.os.Bundle
import dev.local.gameapi.AudioSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import dev.local.balloons.lobby.LobbyScreen
import dev.local.balloons.registry.GameRegistry

class MainActivity : ComponentActivity() {
    private val audio by lazy { AudioSettings(this) }
    private var music by mutableStateOf(true)
    private var sound by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LobbyScreen(GameRegistry.games, music, sound,
                onMusic = {
                    music = !music
                    audio.music = music
                },
                onSound = {
                    sound = !sound
                    audio.sound = sound
                })
        }
    }

    override fun onResume() {
        super.onResume()
        music = audio.music
        sound = audio.sound
    }
}
