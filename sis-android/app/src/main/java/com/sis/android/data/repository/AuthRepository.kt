package com.sis.android.data.repository

import com.google.gson.JsonParser
import retrofit2.HttpException

object AuthValidation {
    fun validateLogin(email: String, password: String): String? {
        if (email.isBlank() || !email.matches(Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))) {
            return "Enter a valid email address."
        }
        if (password.isBlank()) return "Password is required."
        return null
    }

    fun validatePasswordChange(currentPassword: String, newPassword: String, confirmPassword: String): String? {
        if (newPassword.length < 8) return "New password must be at least 8 characters."
        if (newPassword == currentPassword) return "New password must be different from the current password."
        if (newPassword != confirmPassword) return "New passwords do not match."
        return null
    }

    fun validateUser(fullName: String, email: String): String? {
        if (fullName.isBlank()) return "Full name is required."
        if (email.isBlank() || !email.matches(Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))) {
            return "Enter a valid email address."
        }
        return null
    }
}

object AuthRepository {
    fun errorMessage(error: Throwable): String {
        if (error is HttpException) {
            val body = error.response()?.errorBody()?.string()
            if (!body.isNullOrBlank()) {
                return try {
                    val json = JsonParser.parseString(body).asJsonObject
                    json.takeIf { it.has("message") }?.get("message")?.takeIf { !it.isJsonNull }?.asString
                        ?: "Request failed."
                } catch (_: Exception) {
                    "Request failed."
                }
            }
        }
        return error.message ?: "Request failed."
    }
}