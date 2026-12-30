package com.sis.android.data.remote

import android.content.Context
import android.util.Log
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializationContext
import com.google.gson.JsonSerializer
import com.sis.android.BuildConfig
import com.sis.android.data.session.SessionManager
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import java.lang.reflect.Type
import java.math.BigDecimal

object RetrofitClient {
    private val _sessionExpiredEvents = MutableSharedFlow<Unit>(
        extraBufferCapacity = 1
    )
    val sessionExpiredEvents: SharedFlow<Unit> =
        _sessionExpiredEvents.asSharedFlow()

    fun emitSessionExpired() {
        _sessionExpiredEvents.tryEmit(Unit)
    }

    /**
     * Base URL của backend Ktor.
     * - Máy ảo Android Emulator: 10.0.2.2 trỏ đến localhost của máy host
     * - Thiết bị thật: thay bằng IP của máy chủtrên cùng mạng LAN (VD: "http://192.168.1.x:8080/")
     */
    private const val BASE_URL = BuildConfig.API_BASE_URL

    // Lưu context để có thể lấy token động
    private var appContext: Context? = null

    /**
     * Khởi tạo RetrofitClient với context
     * Gọi hàm này trong Application.onCreate() hoặc MainActivity.onCreate()
     */
    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    fun getAppContext(): Context? = appContext

    /**
     * Auth Interceptor - Tự động thêm JWT token vào header
     * Token được lấy ĐỘNG từ SharedPreferences mỗi khi gọi API
     */
    private val authInterceptor = Interceptor { chain ->
        val originalRequest = chain.request()
        val requestUrl = originalRequest.url.toString()
        
        // Các endpoint không cần token
        val publicEndpoints = listOf(
            "/api/auth/login",
            "/api/auth/logout", 
            "/health"
        )
        
        // Kiểm tra xem endpoint có cần token không
        val isPublicEndpoint = publicEndpoints.any { requestUrl.contains(it) }
        
        val response = if (isPublicEndpoint) {
            // Public endpoint, không cần token
            android.util.Log.d("RetrofitAuth", "🔓 Public endpoint: $requestUrl")
            chain.proceed(originalRequest)
        } else {
            // Protected endpoint, lấy token ĐỘNG từ SharedPreferences
            val token = appContext?.getSharedPreferences("sis_session", Context.MODE_PRIVATE)
                ?.getString("token", null)
            
            if (!token.isNullOrBlank()) {
                Log.d("RetrofitAuth", "🔐 Protected endpoint với token: $requestUrl")
                val newRequest = originalRequest.newBuilder()
                    .addHeader("Authorization", "Bearer $token")
                    .build()
                chain.proceed(newRequest)
            } else {
                // Không có token
                android.util.Log.e("RetrofitAuth", "❌ Không có token cho protected endpoint: $requestUrl")
                chain.proceed(originalRequest)
            }
        }

        // Tự động xử lý khi gặp 401 Unauthorized
        if (response.code == 401 && !isPublicEndpoint) {
            Log.e("RetrofitAuth", "❌ 401 Unauthorized! Clearing session token...")
            appContext?.let { SessionManager(it).clearSession() }
            emitSessionExpired()
        }

        response
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val gson = GsonBuilder()
        .registerTypeAdapter(BigDecimal::class.java, object : JsonSerializer<BigDecimal> {
            override fun serialize(src: BigDecimal, type: Type, context: JsonSerializationContext): JsonElement =
                JsonPrimitive(src.toPlainString())
        })
        .registerTypeAdapter(BigDecimal::class.java, object : JsonDeserializer<BigDecimal> {
            override fun deserialize(json: JsonElement, type: Type, context: JsonDeserializationContext): BigDecimal =
                BigDecimal(json.asString)
        })
        .create()

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(authInterceptor)      // Thêm token vào header
        .addInterceptor(loggingInterceptor)   // Log request/response
        .authenticator(TokenAuthenticator())
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(150, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    val instance: Retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    val apiService: ApiService = instance.create(ApiService::class.java)
}

// Alias for backward compatibility
object RetrofitInstance {
    val api: ApiService = RetrofitClient.apiService
}
