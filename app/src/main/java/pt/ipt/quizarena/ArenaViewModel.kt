package pt.ipt.quizarena

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import okhttp3.WebSocket
import kotlin.math.ceil
import kotlin.math.roundToLong

internal enum class Stage { HOME, CONNECTING, LOBBY, BETWEEN, ROUND, SUMMARY, FINAL, DISCONNECTED }

internal data class ActiveRound(
    val data: RoundStart,
    val began: Long,
    val deadline: Long,
    val circuit: Circuit?,
    val secondsLeft: Int = ceil(data.timeSeconds).toInt(),
    val selected: String? = null,
    val submitted: Boolean = false,
    val accepted: Boolean? = null,
    val count: AnswerCount = AnswerCount(0, 0),
    val circuitPoints: Int? = null,
    val result: RoundEnd? = null,
)

internal data class ArenaState(
    val stage: Stage = Stage.HOME,
    val name: String = "",
    val code: String = "",
    val createdHere: Boolean = false,
    val players: List<Player> = emptyList(),
    val levels: List<Level> = emptyList(),
    val levelsLoading: Boolean = false,
    val levelsError: String? = null,
    val working: Boolean = false,
    val round: ActiveRound? = null,
    val lastStandings: List<Player>? = null,
    val issue: String = "",
    val canRecover: Boolean = true,
)

internal class ArenaViewModel : ViewModel() {
    private val api = ArenaApi()
    private val ui = MutableStateFlow(ArenaState())
    val state = ui.asStateFlow()
    private val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val alerts = messages.asSharedFlow()
    private val circuitState = MutableStateFlow(CircuitFrame())
    val frame = circuitState.asStateFlow()
    private val soundEvents = MutableSharedFlow<CircuitSound>(extraBufferCapacity = 8)
    val circuitSounds = soundEvents.asSharedFlow()
    private val sensitivity = MutableStateFlow(CircuitSensitivity.NORMAL)
    val circuitSensitivity = sensitivity.asStateFlow()
    private val keyboard = CircuitKeyboard()
    private val keyboardEnabled = MutableStateFlow(false)
    val circuitKeyboardEnabled = keyboardEnabled.asStateFlow()
    private var socket: WebSocket? = null
    private var connection: Job? = null
    private var joinTimeout: Job? = null
    private var operation: Job? = null
    private var clock: Job? = null
    private var circuit: CircuitRun? = null
    private var highestRound = -1
    private var lastProgress: Long? = null

    fun loadLevels() {
        if (ui.value.levelsLoading) return
        ui.update { it.copy(levelsLoading = true, levelsError = null) }
        viewModelScope.launch {
            try {
                val levels = api.levels()
                ui.update { it.copy(levels = levels, levelsLoading = false) }
            } catch (e: IOException) {
                ui.update { it.copy(levelsLoading = false, levelsError = networkMessage(e)) }
            } catch (_: SerializationException) {
                ui.update { it.copy(levelsLoading = false, levelsError = "A lista de níveis é inválida.") }
            }
        }
    }

    fun enter(name: String, rawCode: String) {
        if (ui.value.working || ui.value.stage != Stage.HOME) return
        val code = rawCode.trim().uppercase(Locale.ROOT)
        if (name.isBlank() || !code.matches(Regex("[A-Z0-9]{5}"))) return
        highestRound = -1
        ui.update { it.copy(name = name.trim(), code = code, createdHere = false) }
        connect()
    }

    fun create(name: String, level: Level, creationCode: String) {
        if (ui.value.working || ui.value.stage != Stage.HOME || name.isBlank()) return
        ui.update { it.copy(working = true) }
        operation = viewModelScope.launch {
            try {
                val room = api.create(level.id, creationCode.trim())
                val code = room.code.uppercase(Locale.ROOT)
                if (!code.matches(Regex("[A-Z0-9]{5}"))) throw SerializationException("Código inválido")
                highestRound = -1
                ui.update { it.copy(name = name.trim(), code = code, createdHere = true) }
                connect()
            } catch (e: IOException) {
                messages.emit(networkMessage(e))
            } catch (_: SerializationException) {
                messages.emit("A resposta à criação da sala é inválida.")
            } finally {
                ui.update { it.copy(working = false) }
            }
        }
    }

    private fun connect() {
        closeConnection()
        stopRound()
        val session = ui.value
        ui.update {
            it.copy(stage = Stage.CONNECTING, round = null, players = emptyList(), issue = "")
        }
        connection = viewModelScope.launch {
            api.events(session.code, session.name).collect { event ->
                when (event) {
                    is SocketEvent.Open -> socket = event.socket
                    is SocketEvent.Incoming -> handle(event.message, event.receivedAt)
                    is SocketEvent.Closed -> {
                        val reason = event.reason.lowercase(Locale.ROOT)
                        if (ui.value.stage != Stage.DISCONNECTED && ui.value.stage != Stage.FINAL) {
                            when {
                                event.code == 4004 -> disconnected("Sala inexistente ou expirada.", false)
                                "full" in reason -> disconnected("A sala está cheia.", false)
                                else -> disconnected("A ligação à sala foi interrompida.")
                            }
                        }
                    }
                    is SocketEvent.Failed -> {
                        if (ui.value.stage != Stage.DISCONNECTED && ui.value.stage != Stage.FINAL) {
                            when {
                                event.status == 404 -> disconnected("Sala inexistente.", false)
                                event.status == 403 && ui.value.stage == Stage.CONNECTING ->
                                    resolveDeniedJoin(session.code)
                                else -> disconnected("Não foi possível manter a ligação à sala.")
                            }
                        }
                    }
                }
            }
        }
        joinTimeout = viewModelScope.launch {
            delay(12_000)
            if (ui.value.stage == Stage.CONNECTING) {
                closeConnection()
                disconnected("O servidor demorou demasiado a confirmar a entrada.")
            }
        }
    }

    private suspend fun resolveDeniedJoin(code: String) {
        try {
            val room = api.room(code)
            if (room.status in finishedStates) {
                disconnected("A partida já terminou. Podes consultar a classificação final.")
            } else {
                disconnected("O servidor recusou a entrada na sala.")
            }
        } catch (e: ApiError) {
            disconnected(networkMessage(e), e.status != 404 && e.status != 410)
        } catch (e: IOException) {
            disconnected(networkMessage(e))
        } catch (_: SerializationException) {
            disconnected("O servidor recusou a entrada na sala.")
        }
    }

    fun start() {
        val current = ui.value
        if (current.stage != Stage.LOBBY || !current.createdHere || current.working) return
        ui.update { it.copy(working = true) }
        operation = viewModelScope.launch {
            try {
                api.start(current.code)
            } catch (e: IOException) {
                messages.emit(networkMessage(e))
            } finally {
                ui.update { it.copy(working = false) }
            }
        }
    }

    fun recover() {
        val current = ui.value
        if (current.stage != Stage.DISCONNECTED || !current.canRecover || current.working) return
        closeConnection()
        ui.update { it.copy(working = true) }
        operation = viewModelScope.launch {
            var fetchingResults = false
            try {
                val room = api.room(current.code)
                if (room.status in finishedStates) {
                    fetchingResults = true
                    final(api.results(current.code).scores)
                } else connect()
            } catch (e: IOException) {
                ui.update {
                    it.copy(
                        issue = if (fetchingResults) "A classificação final está indisponível no servidor."
                            else networkMessage(e),
                        canRecover = fetchingResults || e !is ApiError || e.status !in listOf(404, 410),
                    )
                }
            } catch (_: SerializationException) {
                ui.update { it.copy(issue = "A resposta do servidor é inválida.") }
            } finally {
                ui.update { it.copy(working = false) }
            }
        }
    }

    private fun handle(event: Message, arrival: Long) {
        try {
            when (event.t) {
                "state" -> {
                    if (ui.value.stage != Stage.CONNECTING) return
                    val room = protocol.decodeFromJsonElement<Room>(event.d)
                    joinTimeout?.cancel()
                    when (room.status) {
                        "lobby", "active", "running" -> ui.update {
                            it.copy(stage = if (room.status == "lobby") Stage.LOBBY else Stage.BETWEEN,
                                players = room.players)
                        }
                        else -> if (room.status in finishedStates) {
                            disconnected("A partida já terminou. Podes consultar a classificação final.")
                            recover()
                        } else disconnected("O estado da sala é desconhecido.")
                    }
                }
                "lobby" -> if (ui.value.stage == Stage.LOBBY) {
                    val lobby = protocol.decodeFromJsonElement<Lobby>(event.d)
                    ui.update { it.copy(players = lobby.players) }
                }
                "player_left" -> if (ui.value.stage == Stage.LOBBY) {
                    val player = protocol.decodeFromJsonElement<PlayerLeft>(event.d)
                    ui.update { it.copy(players = it.players.filterNot { entry -> entry.name == player.name }) }
                }
                "round_start" -> begin(protocol.decodeFromJsonElement<RoundStart>(event.d), arrival)
                "answer_ack" -> {
                    val ack = protocol.decodeFromJsonElement<Acknowledgement>(event.d)
                    updateRound(ack.round) { if (it.submitted) it.copy(accepted = ack.accepted) else it }
                    if (!ack.accepted && ui.value.round?.data?.index == ack.round) {
                        messages.tryEmit("O servidor não aceitou a submissão.")
                    }
                }
                "answer_count" -> if (ui.value.stage == Stage.ROUND) {
                    val count = protocol.decodeFromJsonElement<AnswerCount>(event.d)
                    val index = (event.d["round_idx"] as? JsonPrimitive)?.content?.toIntOrNull()
                        ?: ui.value.round?.data?.index
                    if (index != null) updateRound(index) { it.copy(count = count) }
                }
                "circuit_score" -> {
                    val score = protocol.decodeFromJsonElement<CircuitScore>(event.d)
                    updateRound(score.index) { it.copy(circuitPoints = score.points) }
                }
                "round_end" -> {
                    val result = protocol.decodeFromJsonElement<RoundEnd>(event.d)
                    if (ui.value.stage != Stage.ROUND || ui.value.round?.data?.index != result.index) return
                    stopRound()
                    ui.update {
                        it.copy(stage = Stage.SUMMARY, players = result.scores,
                            round = it.round?.copy(result = result), lastStandings = result.scores)
                    }
                }
                "game_over" -> if (ui.value.stage !in listOf(Stage.HOME, Stage.DISCONNECTED)) {
                    final(protocol.decodeFromJsonElement<Results>(event.d).scores)
                }
                "error" -> {
                    val raw = protocol.decodeFromJsonElement<ServerError>(event.d).msg.lowercase(Locale.ROOT)
                    val error = friendlyError(raw)
                    if (ui.value.stage == Stage.CONNECTING && ("room full" in raw || "not found" in raw ||
                            "expired" in raw || "finished" in raw || "name taken" in raw)) {
                        disconnected(error, "finished" in raw)
                    } else messages.tryEmit(error)
                }
            }
        } catch (_: SerializationException) {
            messages.tryEmit("Foi recebida uma mensagem inválida do servidor.")
        } catch (_: IllegalArgumentException) {
            messages.tryEmit("Foi recebida uma mensagem inválida do servidor.")
        }
    }

    private fun begin(round: RoundStart, arrival: Long) {
        if (ui.value.stage in listOf(Stage.HOME, Stage.FINAL, Stage.DISCONNECTED) ||
            round.index <= highestRound || round.index < 0 || round.timeSeconds !in 0.0..Int.MAX_VALUE.toDouble()) return
        stopRound()
        joinTimeout?.cancel()
        highestRound = round.index
        val parameters = if (round.challenge.type == "energy_circuit") {
            round.challenge.params?.let { params ->
                runCatching { protocol.decodeFromJsonElement<Circuit>(params) }.getOrNull()
                    ?.takeIf(Circuit::valid)
            }
        } else null
        circuit = parameters?.let(::CircuitRun)
        circuitState.value = CircuitFrame()
        lastProgress = null
        val deadline = arrival + (round.timeSeconds * 1000).roundToLong()
        ui.update {
            it.copy(stage = Stage.ROUND, round = ActiveRound(round, arrival, deadline, parameters))
        }
        clock = viewModelScope.launch {
            while (true) {
                val left = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                updateRound(round.index) { it.copy(secondsLeft = ((left + 999) / 1000).toInt()) }
                if (left == 0L) break
                delay(minOf(left, 100L))
            }
        }
    }

    fun answer(index: Int, id: String) {
        val round = playable(index) ?: return
        val challenge = round.data.challenge
        if (!challenge.isChoice || challenge.answerOptions.none { it.id == id }) return
        updateRound(index) { it.copy(selected = id, submitted = true) }
        if (!api.send(socket, "answer", buildJsonObject { put("answer", id) })) {
            closeConnection()
            disconnected("A ligação falhou ao enviar a resposta.")
        }
    }

    fun selectCircuitSensitivity(option: CircuitSensitivity) {
        sensitivity.value = option
    }

    fun selectCircuitKeyboard(enabled: Boolean) {
        keyboard.clear()
        keyboardEnabled.value = enabled
    }

    fun circuitArrow(arrow: CircuitArrow, down: Boolean): Boolean {
        val index = ui.value.round?.data?.index ?: return false
        if (circuit == null || playable(index) == null) return false
        if (down) keyboardEnabled.value = true
        keyboard.setPressed(arrow, down)
        return true
    }

    fun clearCircuitArrows() {
        keyboard.clear()
    }

    fun updateCircuit(index: Int, tiltX: Float?, tiltY: Float?, now: Long) {
        val round = playable(index, now) ?: return
        val useKeyboard = keyboardEnabled.value
        val x = if (useKeyboard) keyboard.tiltX else tiltX ?: return
        val y = if (useKeyboard) keyboard.tiltY else tiltY ?: return
        val frame = circuit?.step(now, x, y, sensitivity.value) ?: return
        val sound = frame.soundSince(circuitState.value)
        circuitState.value = frame
        sound?.let { soundEvents.tryEmit(it) }
        val previous = lastProgress
        if (previous != null && now - previous < 76L) return
        lastProgress = now
        val sent = api.send(socket, "progress", buildJsonObject {
            put("round_idx", index)
            put("x", frame.x)
            put("y", frame.y)
            put("active", JsonArray(frame.active.map { JsonPrimitive(it) }))
            put("done", frame.done)
        })
        if (!sent) {
            closeConnection()
            disconnected("A ligação falhou durante o circuito.")
            return
        }
        if (!frame.done) return
        updateRound(index) { it.copy(submitted = true) }
        val completed = api.send(socket, "circuit_result", buildJsonObject {
            put("round_idx", index)
            put("activated", frame.active.size)
            put("completed", true)
            put("elapsed_ms", (now - round.began).coerceAtLeast(0L))
            put("x", frame.x)
            put("y", frame.y)
            put("ts", System.currentTimeMillis())
        })
        if (!completed) {
            closeConnection()
            disconnected("A ligação falhou ao concluir o circuito.")
        }
    }

    fun pauseCircuit(index: Int) {
        if (ui.value.round?.data?.index == index) {
            keyboard.clear()
            circuit?.pause()
        }
    }

    private fun playable(index: Int, now: Long = SystemClock.elapsedRealtime()): ActiveRound? =
        ui.value.round?.takeIf {
            ui.value.stage == Stage.ROUND && it.data.index == index && !it.submitted && now < it.deadline
        }

    private fun updateRound(index: Int, change: (ActiveRound) -> ActiveRound) {
        ui.update { current ->
            val round = current.round
            if (round?.data?.index == index) current.copy(round = change(round)) else current
        }
    }

    private fun stopRound() {
        clock?.cancel()
        keyboard.clear()
        circuit = null
    }

    private fun final(scores: List<Player>) {
        stopRound()
        ui.update {
            it.copy(stage = Stage.FINAL, players = scores, round = it.round?.takeIf { round -> round.result != null },
                lastStandings = scores, working = false)
        }
    }

    private fun disconnected(issue: String, canRecover: Boolean = true) {
        stopRound()
        joinTimeout?.cancel()
        if (ui.value.stage != Stage.FINAL) {
            ui.update { it.copy(stage = Stage.DISCONNECTED, issue = issue, canRecover = canRecover, round = null) }
        }
    }

    fun leave() {
        operation?.cancel()
        closeConnection()
        stopRound()
        highestRound = -1
        ui.update { it.copy(stage = Stage.HOME, code = "", createdHere = false, round = null,
            players = emptyList(), lastStandings = null, working = false, issue = "", canRecover = true) }
    }

    private fun closeConnection() {
        joinTimeout?.cancel()
        socket?.close(1000, null)
        socket = null
        connection?.cancel()
    }

    override fun onCleared() {
        closeConnection()
        super.onCleared()
    }

    private fun networkMessage(error: IOException) =
        if (error is ApiError) error.message.orEmpty()
        else "Não foi possível contactar o servidor. Verifica a ligação."

    private companion object {
        val finishedStates = setOf("finished", "ended")
    }
}
