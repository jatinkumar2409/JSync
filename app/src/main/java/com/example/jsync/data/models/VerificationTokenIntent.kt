package com.example.jsync.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class VerificationTokenIntent {
    @SerialName("EMAIL_VERIFICATION")
    EMAIL_VERIFICATION,

    @SerialName("ACCOUNT_PASSWORD_RESET")
    ACCOUNT_PASSWORD_RESET,

    @SerialName("ROOM_PASSWORD_RESET")
    ROOM_PASSWORD_RESET,
}
