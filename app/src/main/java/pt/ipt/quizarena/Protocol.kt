package pt.ipt.quizarena

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

internal val protocol = Json { ignoreUnknownKeys = true }

@Serializable
internal data class Message(val t: String, val d: JsonObject)

@Serializable
internal data class Level(
    val id: String,
    val name: String? = null,
    val title: String? = null,
    val description: String? = null,
    @SerialName("rounds_count") val roundsCount: Int? = null,
    val rounds: Int? = null,
    val status: String? = null,
) {
    val displayName get() = name ?: title ?: id
    val roundCount get() = roundsCount ?: rounds ?: 0
}

@Serializable
internal data class Player(val name: String, val score: Int)

@Serializable
internal data class Room(
    val code: String,
    val status: String,
    val players: List<Player> = emptyList(),
    @SerialName("current_round") val currentRound: Int? = null,
)

@Serializable
internal data class Lobby(val players: List<Player>)

@Serializable
internal data class Option(val id: String, val text: String)

@Serializable
internal data class Target(val x: Double, val y: Double, val radius: Double) {
    fun contains(px: Double, py: Double): Boolean {
        val dx = x - px
        val dy = y - py
        return dx * dx + dy * dy <= radius * radius
    }

    fun valid() = x in 0.0..1.0 && y in 0.0..1.0 && radius in 0.0..1.0
}

@Serializable
internal data class EnergyPoint(val id: String, val x: Double, val y: Double, val radius: Double) {
    fun target() = Target(x, y, radius)
}

@Serializable
internal data class Circuit(
    @SerialName("energy_points") val energyPoints: List<EnergyPoint>,
    val goal: Target,
    @SerialName("hold_ms") val holdMs: Long = 1000,
) {
    fun valid() = holdMs in 200..5000 && energyPoints.size in 3..4 && goal.valid() &&
        energyPoints.all { it.id.isNotBlank() && it.target().valid() } &&
        energyPoints.map { it.id }.distinct().size == energyPoints.size
}

@Serializable
internal data class Challenge(
    val type: String,
    val prompt: String,
    val description: String? = null,
    val options: List<Option> = emptyList(),
    val params: JsonObject? = null,
) {
    val isChoice get() = type == "multiple_choice" || type == "true_false"
    val answerOptions get() = if (type == "true_false" && options.isEmpty()) {
        listOf(Option("true", "Verdadeiro"), Option("false", "Falso"))
    } else options
}

@Serializable
internal data class RoundStart(
    @SerialName("round_idx") val index: Int,
    @SerialName("total_rounds") val total: Int,
    @SerialName("time_s") val timeSeconds: Double,
    val challenge: Challenge,
)

@Serializable
internal data class Acknowledgement(val accepted: Boolean, val round: Int)

@Serializable
internal data class AnswerCount(val answered: Int, val total: Int)

@Serializable
internal data class CircuitScore(@SerialName("round_idx") val index: Int, val points: Int)

@Serializable
internal data class CorrectOption(
    val id: String? = null,
    val text: String? = null,
    val ids: List<String> = emptyList(),
    val texts: List<String> = emptyList(),
)

@Serializable
internal data class RoundEnd(
    @SerialName("round_idx") val index: Int,
    @SerialName("correct_option") val correct: CorrectOption? = null,
    val scores: List<Player>,
)

@Serializable
internal data class Results(val scores: List<Player>)

@Serializable
internal data class PlayerLeft(val name: String)

@Serializable
internal data class ServerError(val msg: String)

internal fun friendlyError(reason: String): String = when {
    "room full" in reason -> "A sala está cheia."
    "room not found" in reason || "session not found" in reason -> "Sala inexistente."
    "expired" in reason && "round" in reason -> "O tempo da ronda terminou."
    "expired" in reason -> "Sessão expirada."
    "finished" in reason || "game over" in reason -> "A partida já terminou."
    "already answered" in reason -> "Já submeteste uma resposta nesta ronda."
    "invalid option" in reason -> "A opção selecionada é inválida."
    "answer required" in reason -> "É necessário escolher uma opção."
    "already joined" in reason || "name taken" in reason -> "O nome já está em uso na sala."
    "already started" in reason -> "A partida já começou."
    else -> "O servidor recusou o pedido."
}
