package pt.ipt.quizarena

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
internal fun Screen(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val width = maxWidth.coerceAtMost(560.dp)
        Column(
            modifier.widthIn(max = width).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
internal fun HomeScreen(state: ArenaState, model: ArenaViewModel) {
    var name by rememberSaveable { mutableStateOf(state.name) }
    var code by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var creationCode by remember { mutableStateOf("") }
    LaunchedEffect(creating) {
        if (creating && state.levels.isEmpty() && state.levelsError == null) model.loadLevels()
    }
    Screen {
        Text("Quiz Arena", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black)
        OutlinedTextField(
            value = name, onValueChange = { name = it }, singleLine = true,
            label = { Text("Nome ou alcunha") }, modifier = Modifier.fillMaxWidth(),
            enabled = !state.working,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "Entrar numa sala", true to "Criar sala de teste").forEach { (create, label) ->
                if (creating == create) {
                    Button(onClick = { creating = create }, enabled = !state.working, modifier = Modifier.weight(1f)) {
                        Text(label)
                    }
                } else {
                    OutlinedButton(onClick = { creating = create }, enabled = !state.working, modifier = Modifier.weight(1f)) {
                        Text(label)
                    }
                }
            }
        }
        if (!creating) {
            OutlinedTextField(
                value = code, onValueChange = { value ->
                    code = value.uppercase(Locale.ROOT).filter { it in 'A'..'Z' || it in '0'..'9' }.take(5)
                },
                singleLine = true, label = { Text("Código da sala") },
                supportingText = { Text("5 carateres alfanuméricos") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth(),
            )
            WideButton("Entrar", name.isNotBlank() && code.length == 5 && !state.working) {
                model.enter(name, code)
            }
        } else {
            if (state.levelsLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.levelsError?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = model::loadLevels) { Text("Voltar a carregar níveis") }
            }
            if (!state.levelsLoading && state.levelsError == null && state.levels.isEmpty()) {
                Text("Sem níveis públicos disponíveis.", color = Muted)
                TextButton(onClick = model::loadLevels) { Text("Atualizar níveis") }
            }
            state.levels.forEach { level ->
                Surface(
                    onClick = { selected = level.id },
                    enabled = !state.working,
                    shape = RoundedCornerShape(18.dp),
                    color = if (level.id == selected) MaterialTheme.colorScheme.surfaceVariant else Field,
                    border = BorderStroke(1.dp, if (level.id == selected) Lime else MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(level.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        level.description?.takeIf(String::isNotBlank)?.let { Text(it, color = Muted) }
                        if (level.roundCount > 0) Text("${level.roundCount} rondas", color = Mint)
                    }
                }
            }
            OutlinedTextField(
                value = creationCode, onValueChange = { creationCode = it }, singleLine = true,
                label = { Text("Código de criação (se exigido)") },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                enabled = !state.working,
            )
            val level = state.levels.firstOrNull { it.id == selected }
            WideButton(if (state.working) "A criar sala…" else "Criar sala", name.isNotBlank() && level != null && !state.working) {
                level?.let { model.create(name, it, creationCode) }
            }
        }
    }
}

@Composable
internal fun LobbyScreen(state: ArenaState, model: ArenaViewModel) {
    Screen {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Sala de espera", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = model::leave) { Text("Sair") }
        }
        Panel {
            Text("Código da sala", color = Muted)
            Text(state.code, color = Lime, fontFamily = FontFamily.Monospace, fontSize = 46.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 5.sp)
        }
        Text("Jogadores ligados · ${state.players.size}", style = MaterialTheme.typography.titleMedium)
        Panel {
            state.players.forEachIndexed { index, player ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(player.name, fontWeight = FontWeight.Medium)
            }
        }
        if (state.createdHere) {
            WideButton(if (state.working) "A começar…" else "Começar jogo", !state.working, model::start)
        } else {
            Text("A aguardar que o anfitrião comece a partida.", color = Muted)
        }
    }
}

@Composable
internal fun MessageScreen(
    state: ArenaState,
    model: ArenaViewModel,
    title: String,
    detail: String,
    busy: Boolean = false,
    recover: Boolean = false,
) {
    Screen {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text("Sala ${state.code}", color = Mint)
        Panel {
            if (busy) CircularProgressIndicator()
            Text(detail)
        }
        if (recover) WideButton("Tentar recuperar a sessão", !busy, model::recover)
        OutlinedButton(onClick = model::leave, modifier = Modifier.fillMaxWidth()) { Text("Voltar ao início") }
        if (state.stage == Stage.DISCONNECTED) {
            state.lastStandings?.let {
                Text("Última classificação recebida", style = MaterialTheme.typography.titleMedium)
                Ranking(it)
            }
        }
    }
}

@Composable
internal fun RoundScreen(round: ActiveRound, model: ArenaViewModel) {
    val data = round.data
    Screen {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Ronda ${data.index + 1} de ${data.total}", Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium, color = Mint)
            Text("${round.secondsLeft}s", fontFamily = FontFamily.Monospace,
                color = if (round.secondsLeft <= 5) Gold else Lime,
                style = MaterialTheme.typography.titleLarge)
        }
        LinearProgressIndicator(
            progress = { (round.secondsLeft / data.timeSeconds.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(data.challenge.prompt, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (round.submitted || round.secondsLeft == 0) {
            val text = when {
                round.accepted == false -> "Submissão recusada"
                round.accepted == true && data.challenge.type == "energy_circuit" -> "Circuito concluído"
                round.accepted == true -> "Resposta enviada"
                round.submitted -> "A aguardar confirmação"
                else -> "Tempo esgotado"
            }
            Panel {
                Text(text, style = MaterialTheme.typography.titleLarge)
                Text("A aguardar pelo fim da ronda.", color = Muted)
                if (round.count.total > 0) {
                    Text("${round.count.answered} de ${round.count.total} jogadores responderam", color = Mint)
                }
                round.circuitPoints?.let { Text("Pontos no circuito · $it", color = Lime) }
            }
        } else {
            when (data.challenge.type) {
                "multiple_choice", "true_false" -> data.challenge.answerOptions.forEach { option ->
                    OutlinedButton(
                        onClick = { model.answer(data.index, option.id) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Text(option.text, modifier = Modifier.fillMaxWidth(), color = Ink)
                    }
                }
                "energy_circuit" -> {
                    data.challenge.description?.takeIf(String::isNotBlank)?.let { Text(it, color = Muted) }
                    val circuit = round.circuit
                    if (circuit != null) CircuitBoard(circuit, data.index, model)
                    else Text("Os dados do circuito são inválidos.", color = Gold)
                }
                else -> Text("Tipo não suportado nesta versão", color = Gold)
            }
        }
    }
}

@Composable
internal fun SummaryScreen(state: ArenaState, round: ActiveRound) {
    Screen {
        Text("Resultado da ronda ${round.data.index + 1}", style = MaterialTheme.typography.headlineMedium)
        RoundRecap(state, round)
        Text("Classificação intercalar", style = MaterialTheme.typography.titleMedium)
        Ranking(state.players)
    }
}

@Composable
private fun RoundRecap(state: ArenaState, round: ActiveRound) {
    Panel {
        when (round.data.challenge.type) {
            "multiple_choice", "true_false" -> {
                val correct = round.result?.correct
                val ids = correct?.ids.orEmpty().ifEmpty { listOfNotNull(correct?.id) }
                val labels = correct?.texts.orEmpty().ifEmpty {
                    listOfNotNull(correct?.text).ifEmpty {
                        ids.map { id -> round.data.challenge.answerOptions.firstOrNull { it.id == id }?.text ?: id }
                    }
                }
                val status = when {
                    round.selected == null -> "Sem resposta"
                    round.accepted == false -> "Resposta recusada"
                    ids.isEmpty() -> "Correção indisponível"
                    round.selected in ids -> "Resposta certa"
                    else -> "Resposta errada"
                }
                Text(status, style = MaterialTheme.typography.titleLarge, color = if (status == "Resposta certa") Lime else Ink)
                if (labels.isNotEmpty()) Text("Correção · ${labels.joinToString(", ")}", color = Muted)
            }
            "energy_circuit" -> {
                Text("Circuito encerrado", style = MaterialTheme.typography.titleLarge)
                val points = round.circuitPoints
                val total = state.players.firstOrNull { it.name == state.name }?.score
                if (points != null) Text("Pontos no circuito · $points", color = Lime)
                else if (total != null) Text("Pontuação acumulada · $total", color = Lime)
            }
            else -> Text("Ronda encerrada")
        }
    }
}

@Composable
internal fun FinalScreen(state: ArenaState, model: ArenaViewModel) {
    Screen {
        Text("Fim da partida", style = MaterialTheme.typography.headlineMedium)
        Text("Sala ${state.code}", color = Muted)
        state.round?.let {
            Text("Última ronda", style = MaterialTheme.typography.titleMedium)
            RoundRecap(state, it)
        }
        Text("Classificação final", style = MaterialTheme.typography.titleLarge)
        Ranking(state.players, podium = true)
        WideButton("Voltar ao início", action = model::leave)
    }
}

@Composable
private fun Ranking(players: List<Player>, podium: Boolean = false) {
    if (players.isEmpty()) {
        Text("Não há resultados disponíveis.", color = Muted)
        return
    }
    Panel {
        players.forEachIndexed { index, player ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            val color = if (podium && index < 3) listOf(Gold, Mint, Lime)[index] else Muted
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}.", Modifier.widthIn(min = 36.dp), color = color, fontWeight = FontWeight.Bold)
                Text(player.name, Modifier.weight(1f).padding(end = 12.dp), fontWeight = FontWeight.Medium)
                Text("${player.score} pts", color = color, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = Field, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun WideButton(text: String, enabled: Boolean = true, action: () -> Unit) {
    Button(onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}
