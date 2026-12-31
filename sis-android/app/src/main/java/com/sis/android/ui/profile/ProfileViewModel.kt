package com.sis.android.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sis.android.data.remote.ApiService
import com.sis.android.data.remote.ProfileResponse
import com.sis.android.data.repository.ProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val profile: ProfileResponse? = null,
    val error: String? = null,
    val message: String? = null
)

class ProfileViewModel(
    private val repository: ProfileRepository
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(ProfileUiState())
    val uiState = mutableUiState.asStateFlow()

    fun loadProfile() {
        viewModelScope.launch {
            mutableUiState.update { it.copy(isLoading = true, error = null) }
            try {
                val profile = repository.getProfile()
                mutableUiState.update {
                    it.copy(isLoading = false, profile = profile)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableUiState.update {
                    it.copy(isLoading = false, error = e.message ?: "Không thể tải hồ sơ.")
                }
            }
        }
    }

    fun saveProfile(fullName: String, phone: String) {
        val normalizedName = fullName.trim()
        if (normalizedName.isBlank()) {
            mutableUiState.update { it.copy(error = "Họ tên không được để trống.") }
            return
        }
        viewModelScope.launch {
            mutableUiState.update { it.copy(isSaving = true, error = null, message = null) }
            try {
                val profile = repository.updateProfile(normalizedName, phone.trim())
                mutableUiState.update {
                    it.copy(isSaving = false, profile = profile, message = "Đã cập nhật hồ sơ.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableUiState.update {
                    it.copy(isSaving = false, error = e.message ?: "Không thể cập nhật hồ sơ.")
                }
            }
        }
    }

    fun changePassword(oldPassword: String, newPassword: String, confirmation: String) {
        if (oldPassword.isBlank() || newPassword.isBlank()) {
            mutableUiState.update { it.copy(error = "Vui lòng nhập mật khẩu hiện tại và mật khẩu mới.") }
            return
        }
        if (newPassword != confirmation) {
            mutableUiState.update { it.copy(error = "Mật khẩu xác nhận không khớp.") }
            return
        }
        viewModelScope.launch {
            mutableUiState.update { it.copy(isSaving = true, error = null, message = null) }
            try {
                repository.changePassword(oldPassword, newPassword)
                mutableUiState.update {
                    it.copy(isSaving = false, message = "Đã đổi mật khẩu. Vui lòng đăng nhập lại.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableUiState.update {
                    it.copy(isSaving = false, error = e.message ?: "Không thể đổi mật khẩu.")
                }
            }
        }
    }

    fun clearNotices() {
        mutableUiState.update { it.copy(error = null, message = null) }
    }

    class Factory(
        private val apiService: ApiService
    ) : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
                return ProfileViewModel(ProfileRepository(apiService)) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
