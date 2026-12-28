package com.example.jsync.data.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class VerificationTokenPurpose {
    @SerialName("EMAIL_VERIFICATION")
    EMAIL_VERIFICATION,

    @SerialName("PASSWORD_RESET")
    PASSWORD_RESET,
}
