package com.sis.android.data.repository

import com.sis.android.data.remote.ApiService
import com.sis.android.data.remote.ChangePasswordRequest
import com.sis.android.data.remote.ProfileResponse
import com.sis.android.data.remote.UpdateProfileRequest
import retrofit2.Response
import java.io.IOException

class ProfileRepository(private val apiService: ApiService) {

    suspend fun getProfile(): ProfileResponse = apiService.getProfile().requireBody()

    suspend fun updateProfile(fullName: String, phone: String): ProfileResponse =
        apiService.updateProfile(UpdateProfileRequest(fullName, phone)).requireBody()

    suspend fun changePassword(oldPassword: String, newPassword: String) {
        val response = apiService.changePassword(ChangePasswordRequest(oldPassword, newPassword))
        if (!response.isSuccessful) throw IOException(errorMessage(response))
    }

    private fun <T> Response<T>.requireBody(): T {
        if (!isSuccessful) throw IOException(errorMessage(this))
        return body() ?: throw IOException("Phản hồi từ máy chủ không hợp lệ.")
    }

    private fun errorMessage(response: Response<*>): String {
        val body = response.errorBody()?.string().orEmpty()
        val message = """"(?:error|message)"\s*:\s*"([^"]+)"""".toRegex()
            .find(body)?.groupValues?.getOrNull(1)
        return message ?: "Yêu cầu thất bại (${response.code()}). Vui lòng thử lại."
    }
}
