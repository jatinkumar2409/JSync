package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class AuthTokens(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val syncData: UnifiedSyncDataDTO? = null
)
