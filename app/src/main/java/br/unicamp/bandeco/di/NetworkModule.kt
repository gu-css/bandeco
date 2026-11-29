package br.unicamp.bandeco.di

import br.unicamp.bandeco.data.remote.BandecoBackendApi
import br.unicamp.bandeco.data.remote.CameraApi
import br.unicamp.bandeco.data.remote.CardapioApi
import br.unicamp.bandeco.data.remote.GitHubReleaseApi
import br.unicamp.bandeco.data.remote.SaldoApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    const val BASE_PREFEITURA = "https://mobile.unicamp.br/"
    const val BASE_CAMERAS = "https://webservices.prefeitura.unicamp.br/"
    const val BASE_SISTCORP = "https://sistcorp.unicamp.br/"
    const val BASE_BACKEND = "https://bandeco-api.bandeco-backend.workers.dev/"
    const val BASE_GITHUB = "https://api.github.com/"

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
        isLenient = true
    }

    /**
     * Cliente HTTP padrão com validação TLS estrita do sistema Android (sem TrustManager
     * permissivo) e logging BASIC para nunca expor credenciais ou corpos autenticados.
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            },
        )
        .build()

    /** Cliente dedicado ao Sistcorp: `ConsultaSaldo` pode levar ~3–7s em auth válida. */
    @Provides
    @Singleton
    @SistcorpOkHttpClient
    fun provideSistcorpOkHttpClient(baseClient: OkHttpClient): OkHttpClient =
        baseClient.newBuilder()
            .readTimeout(25, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()

    private fun retrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    @PrefeituraRetrofit
    fun providePrefeituraRetrofit(client: OkHttpClient, json: Json): Retrofit =
        retrofit(BASE_PREFEITURA, client, json)

    @Provides
    @Singleton
    @CamerasRetrofit
    fun provideCamerasRetrofit(client: OkHttpClient, json: Json): Retrofit =
        retrofit(BASE_CAMERAS, client, json)

    @Provides
    @Singleton
    @SistcorpRetrofit
    fun provideSistcorpRetrofit(@SistcorpOkHttpClient client: OkHttpClient, json: Json): Retrofit =
        retrofit(BASE_SISTCORP, client, json)

    @Provides
    @Singleton
    @BackendRetrofit
    fun provideBackendRetrofit(client: OkHttpClient, json: Json): Retrofit =
        retrofit(BASE_BACKEND, client, json)

    @Provides
    @Singleton
    @GitHubRetrofit
    fun provideGitHubRetrofit(client: OkHttpClient, json: Json): Retrofit =
        retrofit(BASE_GITHUB, client, json)

    @Provides
    @Singleton
    fun provideCardapioApi(@PrefeituraRetrofit retrofit: Retrofit): CardapioApi =
        retrofit.create(CardapioApi::class.java)

    @Provides
    @Singleton
    fun provideCameraApi(@CamerasRetrofit retrofit: Retrofit): CameraApi =
        retrofit.create(CameraApi::class.java)

    @Provides
    @Singleton
    fun provideSaldoApi(@SistcorpRetrofit retrofit: Retrofit): SaldoApi =
        retrofit.create(SaldoApi::class.java)

    @Provides
    @Singleton
    fun provideBandecoBackendApi(@BackendRetrofit retrofit: Retrofit): BandecoBackendApi =
        retrofit.create(BandecoBackendApi::class.java)

    @Provides
    @Singleton
    fun provideGitHubReleaseApi(@GitHubRetrofit retrofit: Retrofit): GitHubReleaseApi =
        retrofit.create(GitHubReleaseApi::class.java)
}
