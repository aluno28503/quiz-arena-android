package pt.ipt.quizarena

import kotlinx.serialization.json.decodeFromJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ProtocolTest {
    @Test
    fun supportsDocumentedAndLiveLevelFields() {
        val raw = """
            [{"id":"a","name":"Nome","rounds_count":2},
             {"id":"b","title":"Título","rounds":3,"status":"published"}]
        """.trimIndent()
        val levels = protocol.decodeFromString<List<Level>>(raw)
        assertEquals(listOf("Nome", "Título"), levels.map { it.displayName })
        assertEquals(listOf(2, 3), levels.map { it.roundCount })
    }

    @Test
    fun treatsLiveTrueFalseAsSingleChoiceWithServerIdentifiers() {
        val raw = """
            {"type":"true_false","prompt":"Confirma a afirmação",
              "options":[{"id":"true","text":"Verdadeiro"},{"id":"false","text":"Falso"}]}
        """.trimIndent()
        val challenge = protocol.decodeFromString<Challenge>(raw)
        assertEquals(true, challenge.isChoice)
        assertEquals(listOf("true", "false"), challenge.answerOptions.map { it.id })
    }

    @Test
    fun ignoresUnknownFieldsInEnvelopeAndRound() {
        val raw = """
            {"t":"round_start","d":{"round_idx":2,"total_rounds":3,"time_s":15,
              "unknown":42,"challenge":{"type":"multiple_choice","prompt":"<b>Pergunta</b>",
                "options":[{"id":"opt_2","text":"<ol>Opção</ol>","future":null}]}},
              "schema_version":2}
        """.trimIndent()
        val message = protocol.decodeFromString<Message>(raw)
        val round = protocol.decodeFromJsonElement<RoundStart>(message.d)
        assertEquals("round_start", message.t)
        assertEquals(2, round.index)
        assertEquals(15.0, round.timeSeconds, 0.0)
        assertEquals("<b>Pergunta</b>", round.challenge.prompt)
        assertEquals(Option("opt_2", "<ol>Opção</ol>"), round.challenge.options.single())
        assertNull(round.challenge.description)
    }

    @Test
    fun acceptsDecimalTimeFromLiveRoundStart() {
        val raw = """
            {"round_idx":0,"total_rounds":3,"time_s":20.0,
             "challenge":{"type":"multiple_choice","prompt":"Quanto é 2 + 2?",
             "options":[{"id":"b","text":"4"}],"params":{}}}
        """.trimIndent()
        val round = protocol.decodeFromString<RoundStart>(raw)
        assertEquals(20.0, round.timeSeconds, 0.0)
    }

    @Test
    fun acceptsNullCorrectionInCircuitAndUsesServerScore() {
        val raw = """
            {"round_idx":1,"correct_option":{"ids":[],"texts":[],"id":null,"text":null},
              "scores":[{"name":"Ana","score":30}]}
        """.trimIndent()
        val result = protocol.decodeFromString<RoundEnd>(raw)
        assertNotNull(result.correct)
        assertNull(result.correct?.id)
        assertEquals(listOf(Player("Ana", 30)), result.scores)
    }
}
