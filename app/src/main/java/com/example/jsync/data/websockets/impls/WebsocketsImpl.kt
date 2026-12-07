package com.example.jsync.data.websockets.impls

import android.util.Log
import com.example.jsync.core.helpers.NetworkObserver
import com.example.jsync.core.helpers.TokenAuthenticator
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.ErrorMessage
import com.example.jsync.data.models.PingMessage
import com.example.jsync.data.models.PongMessage
import com.example.jsync.data.models.TaskDTO
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.domain.websockets.repo.WebSocketsRepo
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.URLProtocol
import io.ktor.http.encodedPath
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readReason
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import okhttp3.Dispatcher

class WebsocketsImpl(private val manageToken: manageToken ,
    private val networkObserver: NetworkObserver , private val tokenAuthenticator: TokenAuthenticator) : WebSocketsRepo {
   private val client = HttpClient(io.ktor.client.engine.okhttp.OkHttp){
    install(WebSockets)
   }

    private var session : DefaultClientWebSocketSession? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val webscoketState_ = MutableStateFlow(WebsocketState.DISCONNECTED)
    override val websocketState = webscoketState_.asStateFlow()
    private val _messages = MutableSharedFlow<WebsocketMessage>(
        extraBufferCapacity = 64
    )
    override val messages = _messages
    private var lastSeenAt = 0L
    private var reconnectJob : Job? = null
    private var connectionJob : Job? = null

    private val json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = true
    }

    override suspend fun connect(userId : String , onError: (String) -> Unit) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            Log.d("tag" , "Connecting to websocket ....")
                networkObserver.observeNetwork().collectLatest { networkStatus ->
                    if(networkStatus){
                        connectionJob?.cancel()
                        connectionJob =  launch {
                            manageConnection(userId ,onError)
                        }
                    }
                    else{
                        connectionJob?.cancel()
                        session?.close()
                        markDisconnected()
                    }
                }
        }
    }
    private suspend fun manageConnection(userId : String , onError : (String) -> Unit){
        while (currentCoroutineContext().isActive){
            try {
                webscoketState_.value = WebsocketState.CONNECTING
                val token = manageToken.getAccessToken()
                Log.d("websocket" , "Connecting loop with token $token")
                if(token == null){
                    delay(2000)
                    continue
                }
                session?.close()
                session = client.webSocketSession(com.example.jsync.core.helpers.NetworkConfig.WS_URL) {
                    header("Authorization" , "Bearer $token")
                    header("ngrok-skip-browser-warning", "true")
                    header("User-Agent", "JSyncApp")
                    parameter("token" , token)
                    parameter("userId" , userId)
                }
                webscoketState_.value = WebsocketState.CONNECTED
                Log.i("websocket", "WebSocket connected successfully to ${com.example.jsync.core.helpers.NetworkConfig.BASE_URL}")
                lastSeenAt = now()
                coroutineScope {
                    val reader = launch { readLoop(onError)}
                    val heartBeatMonitor = launch { heartBeatMonitorLoop() }
                }

            }
            catch (e : Exception){
                Log.e("websocket", "manageConnection loop exception: ${e.message}", e)
                markDisconnected()
                delay(3000)
            }
        }
    }
    private suspend fun readLoop(onError: (String) -> Unit){
        try {
            for (frame in session!!.incoming){
                when(frame){
                    is Frame.Text -> {
                        lastSeenAt = now()
                        val text = frame.readText()
                        Log.d("websocket", "Raw WebSocket frame text: $text")
                        try {
                            val message = json.decodeFromString<WebsocketMessage>(text)
                            if(message is PongMessage) continue
                            Log.d("websocket" , "Receiving parsed message: $message")
                            _messages.emit(message)
                            if(message is ErrorMessage){
                                Log.e("websocket", "WebSocket error response received from server: ${message.error}")
                                if (message.error == "TOKEN_EXPIRED"){
                                    tokenAuthenticator.rotateAccessToken()
                                    currentCoroutineContext().cancel()
                                    return
                                }
                                onError(message.error)
                            }
                        } catch (e: Exception) {
                            Log.e("websocket", "Failed to parse incoming WebSocket JSON frame: '$text'", e)
                        }
                    }
                    is Frame.Close -> {
                        val reason = frame.readReason()
                        Log.w("websocket", "WebSocket Close frame received: code=${reason?.code}, reason=${reason?.message}")
                        if(reason?.code == 1008.toShort()){
                            tokenAuthenticator.rotateAccessToken()
                            currentCoroutineContext().cancel()
                            return
                        }
                    }
                    else -> {}
                }
            }
        }
        catch (e : Exception){
            val reason = session?.closeReason?.await()
            Log.e("websocket" , "Exception in readLoop: ${e.message}, closeReason code=${reason?.code}, message=${reason?.message}", e)
            if(reason?.code == 1008.toShort()){
                tokenAuthenticator.rotateAccessToken()
                currentCoroutineContext().cancel()
            }
            else {
                throw e
            }
        }
    }

    private suspend fun heartBeatMonitorLoop(){
        while (currentCoroutineContext().isActive){
            delay(25_000)
            val diff = now() - lastSeenAt
            when{
                diff < 30_000 -> {
                    webscoketState_.value = WebsocketState.CONNECTED
                }
                diff in 30_000..60_000 -> {
                    webscoketState_.value = WebsocketState.STALE
                }
                else ->{
                    throw Exception("Disconnected")
                }
            }
            try {
               session?.send(Frame.Text(json.encodeToString<WebsocketMessage>(PingMessage)))
            }
            catch (e : Exception){
                throw e
            }
        }
    }

    override suspend fun sendTask(message : WebsocketMessage) {
        Log.d("websocket" , "Sending message $message")
        val jsonString = json.encodeToString(message)
        try {
            if(session == null) return
            if(websocketState.value == WebsocketState.DISCONNECTED) return
            if(websocketState.value == WebsocketState.CONNECTING) delay(2000);
               Log.d("websocket" , "Sending message $jsonString")
                session?.send(Frame.Text(jsonString))

        }catch (e : Exception){
            Log.d("websocket" , "Error is ${e.message}")
            markDisconnected()
            throw e
        }
    }

    override suspend fun disconnect() {
        reconnectJob?.cancel()
        session?.close()
        markDisconnected()
    }
    private fun markDisconnected(){
        session = null
        webscoketState_.value = WebsocketState.DISCONNECTED
    }
    private fun now() = System.currentTimeMillis()
}

enum class WebsocketState{
    CONNECTING , CONNECTED , DISCONNECTED , STALE
}