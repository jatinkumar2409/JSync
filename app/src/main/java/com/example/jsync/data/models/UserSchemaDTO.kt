package com.example.jsync.data.models

import kotlinx.serialization.Serializable

@Serializable
data class UserSchemaDTO(
    val id: String,
    val name: String,
    val email: String,
    val profile: String? = null
)
