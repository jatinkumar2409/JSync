package com.example.jsync.domain.tasks.usecases

import android.util.Log
import com.example.jsync.JSyncApp
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.WebsocketMessage
import com.example.jsync.data.websockets.impls.WebsocketState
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class ConnectTempWebSocketUseCase(
    private val manageToken: manageToken,
    private val webSocketsRepo: WebSocketsRepo
) {
    private val client = HttpClient(io.ktor.client.engine.okhttp.OkHttp) {
        install(WebSockets)
    }

    private var activeSession: DefaultClientWebSocketSession? = null

    fun isAppInForeground(): Boolean {
        return JSyncApp.isAppForeground
    }

    suspend fun createSocket(userId: String): Result<Unit> {
        return try {
            if (activeSession != null) {
                Log.d("ConnectTempWS", "Temp WebSocket session already active.")
                return Result.success(Unit)
            }
            val token = manageToken.getAccessToken() ?: return Result.failure(Exception("Access token is null"))

            withTimeout(15_000L) {
                activeSession = client.webSocketSession(com.example.jsync.core.helpers.NetworkConfig.WS_URL) {
                    header("Authorization", "Bearer $token")
                    header("ngrok-skip-browser-warning", "true")
                    header("User-Agent", "JSyncApp")
                    parameter("token", token)
                    parameter("userId", userId)
                }
            }
            Log.i("ConnectTempWS", "Temp WebSocket connection created successfully.")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("ConnectTempWS", "Failed to create temp WebSocket: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(message: WebsocketMessage): Result<Boolean> {
        return try {
            val session = activeSession ?: return Result.failure(IllegalStateException("No active temp WebSocket session. Call createSocket first."))
            val json = Json {
                encodeDefaults = true
                ignoreUnknownKeys = true
            }
            val jsonString = json.encodeToString(message)
            Log.d("ConnectTempWS", "Sending temporary WebSocket message: $jsonString")
            session.send(Frame.Text(jsonString))
            Result.success(true)
        } catch (e: Exception) {
            Log.e("ConnectTempWS", "Failed to send message over temp WebSocket: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun closeSocket() {
        try {
            activeSession?.close()
            Log.i("ConnectTempWS", "Temp WebSocket session closed.")
        } catch (e: Exception) {
            Log.w("ConnectTempWS", "Error closing temp WebSocket: ${e.message}")
        } finally {
            activeSession = null
        }
    }

    suspend fun execute(message: WebsocketMessage, userId: String): Result<Boolean> {
        if (isAppInForeground()) {
            Log.d("ConnectTempWS", "App is ACTIVE in FOREGROUND -> Using existing persistent WebSocket session.")
            return try {
                if (webSocketsRepo.websocketState.first() == WebsocketState.CONNECTED) {
                    webSocketsRepo.sendTask(message)
                    Result.success(true)
                } else {
                    Log.w("ConnectTempWS", "App is active in foreground but persistent WebSocket is not CONNECTED -> Skipping temp socket creation.")
                    Result.failure(Exception("Persistent WebSocket disconnected while app in foreground"))
                }
            } catch (e: Exception) {
                Log.e("ConnectTempWS", "Persistent WebSocket send failed: ${e.message}", e)
                Result.failure(e)
            }
        } else {
            Log.d("ConnectTempWS", "App is NOT active (BACKGROUND) -> Creating temporary WebSocket session.")
            val createResult = createSocket(userId)
            if (createResult.isFailure) {
                return Result.failure(createResult.exceptionOrNull() ?: Exception("Failed to connect temp socket"))
            }
            val sendResult = sendMessage(message)
            closeSocket()
            return sendResult
        }
    }
}
