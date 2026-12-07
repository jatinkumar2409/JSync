package com.example.jsync.data.models

sealed interface ModelState {
    data object Idle : ModelState
    data object Downloading : ModelState
    data object Initializing : ModelState
    data object Ready : ModelState
    data class Processing(val currentOutput: String = "") : ModelState
    data class Error(val message: String, val cause: Throwable? = null) : ModelState
}
