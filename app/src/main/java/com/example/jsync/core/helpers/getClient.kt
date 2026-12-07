package com.example.jsync.core.helpers

import io.ktor.client.HttpClient
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object GetClient {
    fun getClient(connectionTimeout: Long, requestTimeout: Long, socketTimeout: Long) = HttpClient {
        expectSuccess = true
        install(ContentNegotiation) {
            json(
                Json {
                    encodeDefaults = true
                    ignoreUnknownKeys = true
                }
            )
        }
        install(DefaultRequest) {
            url(NetworkConfig.BASE_URL)
            header("ngrok-skip-browser-warning", "true")
            header("User-Agent", "JSyncApp")
        }

        install(HttpTimeout) {
            connectTimeoutMillis = connectionTimeout
            requestTimeoutMillis = requestTimeout
            socketTimeoutMillis = socketTimeout
        }
    }
}
