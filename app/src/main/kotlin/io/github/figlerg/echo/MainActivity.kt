package io.github.figlerg.echo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.figlerg.echo.audio.TonePlayer
import io.github.figlerg.echo.data.AppStore
import io.github.figlerg.echo.ui.App
import io.github.figlerg.echo.ui.TrainerTheme

class MainActivity : ComponentActivity() {
    private val player = TonePlayer()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = AppStore(applicationContext)
        setContent {
            TrainerTheme {
                App(store, player)
            }
        }
    }

    /** Nothing keeps playing once the app is in the background. */
    override fun onStop() {
        super.onStop()
        player.stop()
    }

    override fun onDestroy() {
        super.onDestroy()
        player.release()
    }
}
