/**
 * Monta Retrofit e OkHttp com a URL da variante Android. Consulta o token atual a cada requisição e
 * adiciona o cabeçalho Bearer quando há sessão.
 */
package com.MatheusFoganholi.marquesautodetail.network

import android.content.Context
import com.MatheusFoganholi.marquesautodetail.api.ApiService
import com.MatheusFoganholi.marquesautodetail.util.SessionManager
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {

    // Emulador Android: 10.0.2.2 acessa o localhost da máquina onde o Spring Boot está rodando.
    // Apos o deploy da API, troque para a URL publica do backend Spring Boot:
    // private const val BASE_URL = "https://sua-api-online.com/api/"
    private val BASE_URL = com.MatheusFoganholi.marquesautodetail.BuildConfig.API_BASE_URL

    fun api(
        context: Context,
        baseUrl: String = BASE_URL,
        readTimeoutMillis: Long = 10_000,
    ): ApiService {
        val appContext = context.applicationContext
        // Senhas e corpos JSON não são gravados no log. Em release, o log HTTP fica desabilitado.
        val logging =
            HttpLoggingInterceptor().apply {
                redactHeader("Authorization")
                level =
                    if (com.MatheusFoganholi.marquesautodetail.BuildConfig.DEBUG)
                        HttpLoggingInterceptor.Level.BASIC
                    else HttpLoggingInterceptor.Level.NONE
            }
        val client =
            OkHttpClient.Builder()
                .readTimeout(readTimeoutMillis, TimeUnit.MILLISECONDS)
                .addInterceptor { chain ->
                    val token = SessionManager(appContext).tokenAtual()
                    val requestBuilder = chain.request().newBuilder()
                    if (!token.isNullOrBlank()) {
                        requestBuilder.addHeader("Authorization", "Bearer $token")
                    }
                    chain.proceed(requestBuilder.build())
                }
                .addInterceptor(logging)
                .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(
                GsonConverterFactory.create(
                    com.MatheusFoganholi.marquesautodetail.dto.JsonContracts.create()
                )
            )
            .build()
            .create(ApiService::class.java)
    }
}
