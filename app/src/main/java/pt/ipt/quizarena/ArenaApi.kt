package pt.ipt.quizarena

import android.os.SystemClock
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

internal sealed interface SocketEvent {
    data class Open(val socket: WebSocket) : SocketEvent
    data class Incoming(val message: Message, val receivedAt: Long) : SocketEvent
    data class Closed(val code: Int, val reason: String) : SocketEvent
    data class Failed(val status: Int?) : SocketEvent
}

internal class ApiError(val status: Int, message: String) : IOException(message)

internal class ArenaApi {
    private val base = "http://quiz-arena.pmonteiro.ovh".toHttpUrl()
    private val mediaType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(10, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    suspend fun levels(): List<Level> =
        protocol.decodeFromString<List<Level>>(request("levels")).filter {
            it.status == null || it.status == "published"
        }

    suspend fun create(level: String, creationCode: String): Room {
        val body = buildJsonObject {
            put("level_id", level)
            if (creationCode.isNotEmpty()) put("code", creationCode)
        }
        return protocol.decodeFromString(request("sessions", body = body, creation = true))
    }

    suspend fun start(code: String) {
        request("sessions", code, "start", body = JsonObject(emptyMap()))
    }

    suspend fun room(code: String): Room = protocol.decodeFromString(request("sessions", code))

    suspend fun results(code: String): Results =
        protocol.decodeFromString(request("sessions", code, "results"))

    private suspend fun request(
        vararg segments: String,
        body: JsonObject? = null,
        creation: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        val url = base.newBuilder().addPathSegment("api")
        segments.forEach { url.addPathSegment(it) }
        val builder = Request.Builder().url(url.build())
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
        if (body != null) builder.post(body.toString().toRequestBody(mediaType))
        client.newCall(builder.build()).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    protocol.parseToJsonElement(raw).jsonObject["detail"]?.jsonPrimitive?.content
                }.getOrNull().orEmpty().lowercase()
                val message = when {
                    response.code == 403 && creation -> "Código de criação inválido"
                    response.code == 410 || "expired" in detail -> "Sessão expirada."
                    response.code == 404 && creation -> "O nível deixou de estar disponível."
                    response.code == 404 -> "Sala inexistente."
                    response.code == 403 -> "O servidor recusou o acesso à sala."
                    response.code == 409 -> "A operação não está disponível no estado atual da sala."
                    response.code == 429 -> "Demasiados pedidos. Tenta novamente mais tarde."
                    response.code in 400..499 -> "O servidor rejeitou o pedido (HTTP ${response.code})."
                    else -> "O servidor está temporariamente indisponível."
                }
                throw ApiError(response.code, message)
            }
            raw
        }
    }

    fun events(code: String, name: String) = callbackFlow {
        // OkHttp faz o upgrade WebSocket a partir deste URL HTTP.
        val url = base.newBuilder().addPathSegments("ws/player")
            .addQueryParameter("code", code).build()
        val socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (webSocket.send(message("join", buildJsonObject { put("name", name) }))) {
                    trySend(SocketEvent.Open(webSocket))
                } else {
                    trySend(SocketEvent.Failed(null))
                    close()
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val arrival = SystemClock.elapsedRealtime()
                val payload = try {
                    protocol.decodeFromString<Message>(text)
                } catch (_: SerializationException) {
                    return
                }
                if (payload.t in playerEvents) trySend(SocketEvent.Incoming(payload, arrival))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(if (code == 1005) 1000 else code, null)
                trySend(SocketEvent.Closed(code, reason))
                close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                trySend(SocketEvent.Failed(response?.code))
                close()
            }
        })
        awaitClose { socket.close(1000, null) }
    }.buffer(Channel.UNLIMITED).flowOn(Dispatchers.IO)

    private fun message(type: String, data: JsonObject) =
        protocol.encodeToString(Message.serializer(), Message(type, data))

    fun send(socket: WebSocket?, type: String, data: JsonObject): Boolean =
        socket?.send(message(type, data)) == true

    private companion object {
        val playerEvents = setOf(
            "state", "lobby", "player_left", "round_start", "answer_ack", "answer_count",
            "circuit_score", "round_end", "game_over", "error",
        )
    }
}
