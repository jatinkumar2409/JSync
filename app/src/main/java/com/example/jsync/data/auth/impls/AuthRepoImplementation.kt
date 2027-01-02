package com.example.jsync.data.auth.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.RetryRequest
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.domain.auth.repos.AuthRepository
import io.ktor.client.call.body
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

class AuthRepoImplementation(
    private val manageToken: manageToken
) : AuthRepository {
    private val client = GetClient.getClient(connectionTimeout = 70_000L, requestTimeout = 60_000L, socketTimeout = 60_000L)

    override suspend fun signIn(
        email: String,
        password: String,
        token: String,
        deviceId: String
    ): Result<AuthTokens> {
        val normalizedDeviceId = deviceId.trim()
        if (normalizedDeviceId.isEmpty()) {
            return Result.failure(IllegalArgumentException("Device ID cannot be empty."))
        }
        return try {
            val response = client.post("/sign_in") {
                contentType(ContentType.Application.Json)
                setBody(SignInObject(email = email, password = password, token = token, deviceId = normalizedDeviceId))
            }
            if (response.status.isSuccess()) {
                Result.success(response.body<AuthTokens>())
            } else {
                val error = RetryRequest.fromErrorResponse(response, "Sign in failed")
                Log.e("AuthRepoImpl", "SignIn error: ${error.message}")
                Result.failure(error)
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Sign in failed")
            Log.e("AuthRepoImpl", "Error during signIn: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun changeProfilePicture(
        imageBytes: ByteArray,
        fileName: String,
        contentType: String
    ): Result<String> {
        if (!contentType.startsWith("image/", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Invalid image content type: '$contentType'. Must start with 'image/'."))
        }

        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.patch("/account/profile") {
                header("Authorization", "Bearer $token")
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append(
                                key = "image",
                                value = imageBytes,
                                headers = Headers.build {
                                    append(HttpHeaders.ContentType, contentType)
                                    append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
                                }
                            )
                        }
                    )
                )
            }
            if (response.status.isSuccess()) {
                val body = response.body<ProfileUrlResponse>()
                Result.success(body.profileUrl)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update profile picture"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to update profile picture")
            Log.e("AuthRepoImpl", "Error during changeProfilePicture: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }

    override suspend fun changeName(name: String): Result<Boolean> {
        return try {
            val token = manageToken.getAccessToken() ?: ""
            val response = client.patch("/account/name") {
                header("Authorization", "Bearer $token")
                contentType(ContentType.Application.Json)
                setBody(ChangeNameRequest(name = name))
            }
            if (response.status.isSuccess()) {
                val body = response.body<ChangeNameResponse>()
                Result.success(body.success)
            } else {
                Result.failure(RetryRequest.fromErrorResponse(response, "Failed to update name"))
            }
        } catch (e: Exception) {
            val mapped = RetryRequest.toRepoException(e, "Failed to update name")
            Log.e("AuthRepoImpl", "Error during changeName: ${mapped.message}", mapped)
            Result.failure(mapped)
        }
    }
}

@Serializable
private data class SignInObject(
    val email: String,
    val password: String,
    val token: String = "",
    @SerialName("device_id")
    val deviceId: String
)

@Serializable
private data class ProfileUrlResponse(
    val profileUrl: String
)

@Serializable
private data class ChangeNameRequest(
    val name: String
)

@Serializable
private data class ChangeNameResponse(
    val success: Boolean
)
