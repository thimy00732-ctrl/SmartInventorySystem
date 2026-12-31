package com.sis.android.data.remote

import com.sis.android.data.session.SessionManager
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Route
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class TokenAuthenticator : Authenticator {

    override fun authenticate(route: Route?, response: Response): Request? {
        // Tránh lặp vô hạn: nếu đã thử refresh rồi mà vẫn 401 thì bỏ cuộc
        if (response.priorResponse != null) {
            return logoutAndGiveUp()
        }

        synchronized(this) {
            val context = RetrofitClient.getAppContext() ?: return logoutAndGiveUp()
            val sessionManager = SessionManager(context)
            val currentToken = sessionManager.getAccessToken()
            val sentToken = response.request.header("Authorization")?.removePrefix("Bearer ")

            // Nếu request khác đã refresh xong rồi -> dùng token mới
            if (!currentToken.isNullOrBlank() && currentToken != sentToken) {
                return response.request.newBuilder()
                    .header("Authorization", "Bearer $currentToken")
                    .build()
            }

            val refreshToken = sessionManager.getRefreshToken() ?: return logoutAndGiveUp()

            // Tạo Retrofit client riêng không có authenticator để gọi refresh token tránh loop vô hạn
            val refreshClient = OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .build()

            val refreshRetrofit = Retrofit.Builder()
                .baseUrl("http://10.0.2.2:8080/")
                .client(refreshClient)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            val refreshApi = refreshRetrofit.create(ApiService::class.java)

            val result = runBlocking {
                runCatching {
                    refreshApi.refreshToken(RefreshTokenRequest(refreshToken))
                }.getOrNull()
            }

            val body = result?.takeIf { it.isSuccessful }?.body() ?: return logoutAndGiveUp()

            sessionManager.updateAccessToken(
                newAccessToken = body.accessToken,
                newRefreshToken = body.refreshToken
            )

            return response.request.newBuilder()
                .header("Authorization", "Bearer ${body.accessToken}")
                .build()
        }
    }

    private fun logoutAndGiveUp(): Request? {
        val context = RetrofitClient.getAppContext() ?: return null
        val sessionManager = SessionManager(context)
        sessionManager.clearSession()
        RetrofitClient.emitSessionExpired()
        return null
    }
}
