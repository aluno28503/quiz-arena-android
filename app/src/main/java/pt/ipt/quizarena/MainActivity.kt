package pt.ipt.quizarena

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle

class MainActivity : ComponentActivity() {
    private val model by viewModels<ArenaViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { QuizArena(model) }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val arrow = when (event.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> CircuitArrow.LEFT
            KeyEvent.KEYCODE_DPAD_RIGHT -> CircuitArrow.RIGHT
            KeyEvent.KEYCODE_DPAD_UP -> CircuitArrow.UP
            KeyEvent.KEYCODE_DPAD_DOWN -> CircuitArrow.DOWN
            else -> return super.dispatchKeyEvent(event)
        }
        val down = when (event.action) {
            KeyEvent.ACTION_DOWN -> true
            KeyEvent.ACTION_UP -> false
            else -> return super.dispatchKeyEvent(event)
        }
        return model.circuitArrow(arrow, down) || super.dispatchKeyEvent(event)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) model.clearCircuitArrows()
    }
}

internal val Lime = Color(0xFFB9F36B)
internal val Mint = Color(0xFF86DAC2)
internal val Gold = Color(0xFFFFCE7B)
internal val Field = Color(0xFF142622)
internal val Ink = Color(0xFFE7F2EC)
internal val Muted = Color(0xFFA8BEB3)

private val ArenaColors = darkColorScheme(
    primary = Lime,
    onPrimary = Color(0xFF18290C),
    secondary = Mint,
    tertiary = Gold,
    background = Color(0xFF0D1916),
    onBackground = Ink,
    surface = Field,
    onSurface = Ink,
    surfaceVariant = Color(0xFF20352E),
    onSurfaceVariant = Muted,
    outline = Color(0xFF647D71),
    outlineVariant = Color(0xFF385046),
)

@Composable
private fun QuizArena(model: ArenaViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        model.alerts.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(model, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val tones = try {
                ToneGenerator(AudioManager.STREAM_MUSIC, 35)
            } catch (_: RuntimeException) {
                return@repeatOnLifecycle
            }
            try {
                model.circuitSounds.collect { sound ->
                    val tone = when (sound) {
                        CircuitSound.NODE_ACTIVATED -> ToneGenerator.TONE_PROP_BEEP
                        CircuitSound.COMPLETED -> ToneGenerator.TONE_PROP_ACK
                    }
                    tones.startTone(tone)
                }
            } finally {
                tones.release()
            }
        }
    }
    BackHandler(state.stage != Stage.HOME || state.working) { model.leave() }
    MaterialTheme(colorScheme = ArenaColors) {
        Scaffold(
            modifier = Modifier.imePadding(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (state.stage) {
                    Stage.HOME -> HomeScreen(state, model)
                    Stage.CONNECTING -> MessageScreen(state, model, "A entrar na sala", "A aguardar confirmação do servidor.", busy = true)
                    Stage.LOBBY -> LobbyScreen(state, model)
                    Stage.BETWEEN -> MessageScreen(state, model, "Partida em curso", "A aguardar pelo início da próxima ronda.")
                    Stage.ROUND -> state.round?.let { RoundScreen(it, model) }
                    Stage.SUMMARY -> state.round?.let { SummaryScreen(state, it) }
                    Stage.FINAL -> FinalScreen(state, model)
                    Stage.DISCONNECTED -> MessageScreen(state, model, "Ligação à sala", state.issue,
                        busy = state.working, recover = state.canRecover)
                }
            }
        }
    }
}
