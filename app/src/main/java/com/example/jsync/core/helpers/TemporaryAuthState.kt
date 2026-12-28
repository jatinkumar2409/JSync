package com.example.jsync.core.helpers

/**
 * Holds temporary authentication values (name, email, and password) across auth screens.
 * Clear this state once the flow completes or the user navigates away.
 */
class TemporaryAuthState {
    private var name: String? = null
    private var email: String? = null
    private var password: String? = null

    fun setAuthData(
        name: String? = this.name,
        email: String? = this.email,
        password: String? = this.password
    ) {
        this.name = name
        this.email = email
        this.password = password
    }

    fun getName(): String? = name

    fun setName(name: String?) {
        this.name = name
    }

    fun getEmail(): String? = email

    fun setEmail(email: String?) {
        this.email = email
    }

    fun getPassword(): String? = password

    fun setPassword(password: String?) {
        this.password = password
    }

    fun clear() {
        name = null
        email = null
        password = null
    }
}
