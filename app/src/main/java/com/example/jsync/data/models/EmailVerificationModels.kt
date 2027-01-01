package com.example.jsync.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SendVerificationRequest(
    @SerialName("intent")
    val purpose: VerificationTokenIntent,
    val email: String,
)

@Serializable
data class VerifyTokenAndSignUpRequest(
    val token: String,
    val name: String,
    val password: String,
    @SerialName("fcm_token")
    val fcmToken: String? = null,
    @SerialName("device_id")
    val deviceId: String,
)

@Serializable
data class VerifyTokenAndResetPasswordRequest(
    val token: String,
    @SerialName("new_password")
    val newPassword: String,
)

@Serializable
data class VerificationSuccessResponse(
    val success: Boolean,
)

@Serializable
data class FastApiValidationErrorResponse(
    val detail: List<FastApiValidationErrorDetail> = emptyList(),
)

@Serializable
data class FastApiValidationErrorDetail(
    val loc: List<JsonElement> = emptyList(),
    val msg: String = "",
    val type: String = "",
)

class EmailVerificationException(
    val statusCode: Int?,
    override val message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
