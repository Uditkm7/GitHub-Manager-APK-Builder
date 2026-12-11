package com.jhdev.github.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

data class RateLimitSnapshot(
  val remaining: Int? = null,
  val limit: Int? = null,
  val scopes: String? = null,
)

class GitHubClientProvider {
  @Volatile
  var token: String? = null

  @Volatile
  var lastRateLimit: RateLimitSnapshot = RateLimitSnapshot()

  val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  private val authAndHeaderInterceptor = Interceptor { chain ->
    val original = chain.request()
    val builder = original.newBuilder()
      .header("X-GitHub-Api-Version", "2022-11-28")
      .header("User-Agent", "GitHubPro-Android/1.0")

    if (original.header("Accept") == null) {
      builder.header("Accept", "application/vnd.github+json")
    }

    val currentToken = token?.trim()
    if (!currentToken.isNullOrEmpty() && original.header("Authorization") == null) {
      builder.header("Authorization", "Bearer $currentToken")
    }

    val response = chain.proceed(builder.build())

    val remaining = response.header("X-RateLimit-Remaining")?.toIntOrNull()
    val limit = response.header("X-RateLimit-Limit")?.toIntOrNull()
    val scopes = response.header("X-OAuth-Scopes")
    if (remaining != null || scopes != null) {
      lastRateLimit = RateLimitSnapshot(
        remaining = remaining ?: lastRateLimit.remaining,
        limit = limit ?: lastRateLimit.limit,
        scopes = scopes ?: lastRateLimit.scopes,
      )
    }

    response
  }

  private val loggingInterceptor = HttpLoggingInterceptor().apply {
    level = HttpLoggingInterceptor.Level.BASIC
  }

  val okHttpClient: OkHttpClient = OkHttpClient.Builder()
    .addInterceptor(authAndHeaderInterceptor)
    .addInterceptor(loggingInterceptor)
    .connectTimeout(25, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .build()

  val apiService: GitHubApiService = Retrofit.Builder()
    .baseUrl("https://api.github.com/")
    .client(okHttpClient)
    .addConverterFactory(MoshiConverterFactory.create(moshi))
    .build()
    .create(GitHubApiService::class.java)

  val oauthService: GitHubOAuthService = Retrofit.Builder()
    .baseUrl("https://github.com/")
    .client(
      OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    )
    .addConverterFactory(MoshiConverterFactory.create(moshi))
    .build()
    .create(GitHubOAuthService::class.java)
}
