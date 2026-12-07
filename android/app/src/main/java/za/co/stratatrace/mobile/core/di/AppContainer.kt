package za.co.stratatrace.mobile.core.di

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import za.co.stratatrace.mobile.BuildConfig
import za.co.stratatrace.mobile.data.local.SessionStore
import za.co.stratatrace.mobile.data.local.SettingsStore
import za.co.stratatrace.mobile.data.offline.OfflineOperationStore
import za.co.stratatrace.mobile.data.remote.AuthInterceptor
import za.co.stratatrace.mobile.data.remote.StrataTraceApi
import za.co.stratatrace.mobile.data.repository.StrataTraceRepository
import za.co.stratatrace.mobile.data.remote.weather.WeatherApi

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val authCallbackBus = MutableSharedFlow<Uri?>(extraBufferCapacity = 1)

    val sessionStore = SessionStore(context)
    val settingsStore = SettingsStore(context)
    val offlineStore = OfflineOperationStore(context)

    // OkHttp BASIC logging records request method/URL and response status only.
    // Bodies and Authorization header values are intentionally excluded.
    private val loggingInterceptor = HttpLoggingInterceptor { message ->
        Log.d(API_TAG, message)
    }.apply {
        level = if (BuildConfig.DEBUG) {
            HttpLoggingInterceptor.Level.BASIC
        } else {
            HttpLoggingInterceptor.Level.NONE
        }
    }

    private val okHttpClient = OkHttpClient.Builder()
        // Render free instances can sleep; a first request may take a minute to wake.
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(110, TimeUnit.SECONDS)
        .addInterceptor(AuthInterceptor(sessionStore))
        .addInterceptor(loggingInterceptor)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttpClient)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    private val weatherRetrofit = Retrofit.Builder()
    .baseUrl("https://api.open-meteo.com/")
    .addConverterFactory(GsonConverterFactory.create())
    .build()

    val weatherApi: WeatherApi =
        weatherRetrofit.create(WeatherApi::class.java)

    val api: StrataTraceApi = retrofit.create(StrataTraceApi::class.java)

    val repository = StrataTraceRepository(
        api = api,
	weatherApi = weatherApi,
        sessionStore = sessionStore,
        settingsStore = settingsStore,
        offlineStore = offlineStore,
        appContext = context.applicationContext
    )

    init {
        if (BuildConfig.API_BASE_URL.contains("example.invalid")) {
            Log.e(API_TAG, "Backend endpoint not configured. Provide STRATATRACE_API_BASE_URL for the build.")
        }
        Log.i(
            API_TAG,
            "API client initialized for ${BuildConfig.API_BASE_URL}"
        )
    }

    private companion object {
        const val API_TAG = "StrataTraceApi"
    }
}
