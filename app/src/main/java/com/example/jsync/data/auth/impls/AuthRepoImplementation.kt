package com.example.jsync.data.auth.impls

import android.util.Log
import com.example.jsync.core.helpers.GetClient
import com.example.jsync.core.helpers.manageToken
import com.example.jsync.data.models.AuthTokens
import com.example.jsync.data.models.ErrorResponse
import com.example.jsync.domain.auth.repos.AuthRepository
import io.ktor.client.call.body
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.Serializable

class AuthRepoImplementation(
    private val manageToken: manageToken
) : AuthRepository {
    private val client = GetClient.getClient(connectionTimeout = 15_000L, requestTimeout = 12_000L, socketTimeout = 12_000L)

    override suspend fun signUp(
        name: String,
        email: String,
        password: String,
        token: String
    ): Result<AuthTokens> {
        try {
            val response = client.post("/sign_up") {
                contentType(ContentType.Application.Json)
                setBody(SignUpObject(name = name, email = email, password = password, token = token))
            }
            Log.d("AuthRepoImpl", "SignUp response: $response")
            if (response.status.isSuccess()) {
                val authTokens = response.body<AuthTokens>()
                Log.d("AuthRepoImpl", "SignUp tokens: $authTokens")
                return Result.success(authTokens)
            } else {
                val error = response.bodyAsText()
                return Result.failure(Exception(error))
            }
        } catch (e: Exception) {
            Log.e("AuthRepoImpl", "Error during signUp: ${e.message}", e)
            return Result.failure(e)
        }
    }

    override suspend fun signIn(
        email: String,
        password: String,
        token: String
    ): Result<AuthTokens> {
        try {
            Log.d("AuthRepoImpl", "Attempting to sign in with email: $email and password: $password and token: $token")
            val response = client.post("/sign_in") {
                contentType(ContentType.Application.Json)
                setBody(SignInObject(email = email, password = password, token = token))
            }
            if (response.status.isSuccess()) {
                return Result.success(response.body<AuthTokens>())
            } else {
                val error = response.body<ErrorResponse>()
                Log.e("AuthRepoImpl", "SignIn error: ${error.detail}")
                return Result.failure(Exception(error.detail))
            }
        } catch (e: Exception) {
            Log.e("AuthRepoImpl", "Error during signIn: ${e.message}", e)
            return Result.failure(e)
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
                Result.failure(Exception(response.bodyAsText()))
            }
        } catch (e: Exception) {
            Log.e("AuthRepoImpl", "Error during changeProfilePicture: ${e.message}", e)
            Result.failure(e)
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
                Result.failure(Exception(response.bodyAsText()))
            }
        } catch (e: Exception) {
            Log.e("AuthRepoImpl", "Error during changeName: ${e.message}", e)
            Result.failure(e)
        }
    }
}

@Serializable
private data class SignUpObject(
    val name: String,
    val email: String,
    val password: String,
    val token: String = ""
)

@Serializable
private data class SignInObject(
    val email: String,
    val password: String,
    val token: String = ""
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
