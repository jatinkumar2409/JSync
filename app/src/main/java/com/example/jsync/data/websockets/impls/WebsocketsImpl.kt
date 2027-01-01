package com.example.jsync.data.websockets.impls

import android.util.Log
import com.example.jsync.core.helpers.NetworkConfig
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.ErrorMessage
import com.example.jsync.data.models.PongMessage
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readReason
import io.ktor.websocket.readText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

class WebsocketsImpl(
    private val manageToken: manageToken,
    private val networkObserver: NetworkObserver,
    private val tokenAuthenticator: TokenAuthenticator
) : WebSocketsRepo {

    companion object {
        private const val TAG = "websocket"
        private const val PING_INTERVAL_SECONDS = 25L
        private const val INITIAL_RECONNECT_DELAY_MS = 3_000L
        private const val MAX_RECONNECT_DELAY_MS = 60_000L
        private const val TOKEN_MISSING_DELAY_MS = 2_000L
        private const val CLOSE_CODE_POLICY_VIOLATION: Short = 1008
    }

    private val client = HttpClient(OkHttp) {
        engine {
            config {
                connectTimeout(30_000L, TimeUnit.MILLISECONDS)
                pingInterval(PING_INTERVAL_SECONDS, TimeUnit.SECONDS)
            }
        }
        install(WebSockets)
    }

    private var session: DefaultClientWebSocketSession? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val webscoketState_ = MutableStateFlow(WebsocketState.DISCONNECTED)
    override val websocketState = webscoketState_.asStateFlow()
    private val _messages = MutableSharedFlow<WebsocketMessage>(
        extraBufferCapacity = 64
    )
    override val messages = _messages
    private var reconnectJob: Job? = null

    private val json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    override suspend fun connect(userId: String, onError: (String) -> Unit) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            Log.d(TAG, "Connecting to websocket ....")
            networkObserver.observeNetwork().collectLatest { isOnline ->
                if (isOnline) {
                    manageConnection(userId, onError)
                } else {
                    closeSession()
                }
            }
        }
    }

    private suspend fun manageConnection(userId: String, onError: (String) -> Unit) {
        var backoffMs = INITIAL_RECONNECT_DELAY_MS
        while (currentCoroutineContext().isActive) {
            try {
                webscoketState_.value = WebsocketState.CONNECTING
                val token = manageToken.getAccessToken()
                if (token == null) {
                    Log.d(TAG, "Access token is null; retrying in ${TOKEN_MISSING_DELAY_MS}ms")
                    delay(TOKEN_MISSING_DELAY_MS.milliseconds)
                    continue
                }

                session?.close()
                session = client.webSocketSession(NetworkConfig.WS_URL) {
                    header("Authorization", "Bearer $token")
                    header("ngrok-skip-browser-warning", "true")
                    header("User-Agent", "JSyncApp")
                    parameter("token", token)
                    parameter("userId", userId)
                }

                webscoketState_.value = WebsocketState.CONNECTED
                backoffMs = INITIAL_RECONNECT_DELAY_MS
                Log.i(TAG, "WebSocket connected successfully to ${NetworkConfig.BASE_URL}")

                readLoop(onError)
            } catch (e: CancellationException) {
                closeSession()
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "manageConnection exception: ${e.message}", e)
                markDisconnected()
                delay(backoffMs.milliseconds)
                backoffMs = (backoffMs * 2).coerceAtMost(MAX_RECONNECT_DELAY_MS)
            }
        }
    }

    private suspend fun readLoop(onError: (String) -> Unit) {
        val activeSession = session ?: return
        try {
            for (frame in activeSession.incoming) {
                when (frame) {
                    is Frame.Text -> {
                        val text = frame.readText()
                        Log.d(TAG, "Raw WebSocket frame text: $text")
                        try {
                            val message = json.decodeFromString<WebsocketMessage>(text)
                            if (message is PongMessage) continue
                            Log.d(TAG, "Receiving parsed message: $message")
                            _messages.emit(message)
                            if (message is ErrorMessage) {
                                Log.e(TAG, "WebSocket error response received from server: ${message.error}")
                                if (message.error == "TOKEN_EXPIRED") {
                                    tokenAuthenticator.rotateAccessToken()
                                    return
                                }
                                onError(message.error)
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed to parse incoming WebSocket JSON frame: '$text'", e)
                        }
                    }
                    is Frame.Close -> {
                        val reason = frame.readReason()
                        Log.w(TAG, "WebSocket Close frame received: code=${reason?.code}, reason=${reason?.message}")
                        if (reason?.code == CLOSE_CODE_POLICY_VIOLATION) {
                            tokenAuthenticator.rotateAccessToken()
                            return
                        }
                    }
                    else -> {}
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val reason = runCatching { activeSession.closeReason.await() }.getOrNull()
            Log.e(TAG, "Exception in readLoop: ${e.message}, closeReason code=${reason?.code}, message=${reason?.message}", e)
            if (reason?.code == CLOSE_CODE_POLICY_VIOLATION) {
                tokenAuthenticator.rotateAccessToken()
                return
            }
            throw e
        }
    }

    override suspend fun disconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
        closeSession()
    }

    private suspend fun closeSession() {
        val oldSession = session
        markDisconnected()
        runCatching { oldSession?.close() }
    }

    private fun markDisconnected() {
        session = null
        webscoketState_.value = WebsocketState.DISCONNECTED
    }
}

enum class WebsocketState {
    CONNECTING, CONNECTED, DISCONNECTED
}