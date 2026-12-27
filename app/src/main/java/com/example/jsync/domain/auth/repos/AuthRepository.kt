package com.example.jsync.domain.auth.repos

import com.example.jsync.data.models.AuthTokens

interface AuthRepository {
    suspend fun signUp(name: String, email: String, password: String, token: String): Result<AuthTokens>
    suspend fun signIn(email: String, password: String, token: String): Result<AuthTokens>
    suspend fun changeProfilePicture(imageBytes: ByteArray, fileName: String, contentType: String): Result<String>
    suspend fun changeName(name: String): Result<Boolean>
}
