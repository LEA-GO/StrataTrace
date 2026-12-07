package za.co.stratatrace.mobile.data.remote

import okhttp3.Interceptor
import okhttp3.Response
import za.co.stratatrace.mobile.data.local.SessionStore

class AuthInterceptor(
    private val sessionStore: SessionStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = sessionStore.currentToken()

        val request = if (token.isNullOrBlank()) {
            original
        } else {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        }

        return chain.proceed(request)
    }
}
