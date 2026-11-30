package com.hitech.di

import com.hitech.BuildConfig
import com.hitech.data.remote.ApiService
import com.hitech.data.remote.AuthApi
import com.hitech.data.remote.AuthInterceptor
import com.hitech.data.remote.TokenAuthenticator
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private fun baseBuilder(): OkHttpClient.Builder = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                // BASIC only: BODY would print passwords and tokens into logcat
                addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
            }
        }

    private fun retrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    @Named("plain")
    fun plainClient(): OkHttpClient = baseBuilder().build()

    @Provides
    @Singleton
    fun authApi(@Named("plain") client: OkHttpClient): AuthApi =
        retrofit(client).create(AuthApi::class.java)

    @Provides
    @Singleton
    @Named("authed")
    fun authedClient(interceptor: AuthInterceptor, authenticator: TokenAuthenticator): OkHttpClient =
        baseBuilder().addInterceptor(interceptor).authenticator(authenticator).build()

    @Provides
    @Singleton
    fun apiService(@Named("authed") client: OkHttpClient): ApiService =
        retrofit(client).create(ApiService::class.java)
}
