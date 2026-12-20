package pt.ipt.quizarena

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent { QuizArena() }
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
private fun QuizArena(model: ArenaViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        model.alerts.collect { snackbar.showSnackbar(it) }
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
