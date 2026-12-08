package com.example.data.remote

import com.squareup.moshi.JsonClass
import java.io.File
import java.io.FileInputStream
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import okio.BufferedSink
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class HealthResponse(
  val ok: Boolean = false,
  val service: String? = null,
  val version: String? = null,
  val engineMode: String? = null,
  val easAvailable: Boolean = false,
  val gradleAvailable: Boolean = false,
  val activeJobs: Int = 0,
  val queuedJobs: Int = 0,
)

@JsonClass(generateAdapter = true)
data class StartBuildResponse(
  val buildId: String,
  val status: String,
  val stage: String? = null,
  val queuePosition: Int = 0,
  val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class BuildStatusResponse(
  val buildId: String,
  val status: String,
  val stage: String,
  val progress: Int = 0,
  val queuePosition: Int = 0,
  val appName: String? = null,
  val packageId: String? = null,
  val versionName: String? = null,
  val versionCode: Int = 1,
  val projectType: String? = null,
  val outputFormat: String? = null,
  val buildProfile: String? = null,
  val logs: List<String> = emptyList(),
  val errorMessage: String? = null,
  val failedStage: String? = null,
  val failedFile: String? = null,
  val apkUrl: String? = null,
  val apkFileName: String? = null,
  val apkSizeBytes: Long = 0L,
  val apkSha256: String? = null,
  val durationMs: Long = 0L,
)

interface BuildEngineApi {
  @GET("api/health")
  suspend fun health(): Response<HealthResponse>

  @Multipart
  @POST("api/builds")
  suspend fun startBuild(
    @Part projectZip: MultipartBody.Part,
    @Part("projectType") projectType: RequestBody,
    @Part("outputFormat") outputFormat: RequestBody,
    @Part("buildProfile") buildProfile: RequestBody,
    @Part("appName") appName: RequestBody,
    @Part("packageId") packageId: RequestBody,
    @Part("versionName") versionName: RequestBody,
    @Part("versionCode") versionCode: RequestBody,
    @Part("keystoreAlias") keystoreAlias: RequestBody,
    @Part keystoreFile: MultipartBody.Part?,
    @Header("X-Expo-Token") expoToken: String?,
    @Header("X-Builder-Api-Key") apiKey: String?,
    @Header("X-Keystore-Password") keystorePassword: String?,
  ): Response<StartBuildResponse>

  @GET("api/builds/{buildId}")
  suspend fun getBuildStatus(
    @Path("buildId") buildId: String,
    @Header("X-Builder-Api-Key") apiKey: String?,
  ): Response<BuildStatusResponse>

  @Streaming
  @GET("api/builds/{buildId}/download")
  suspend fun downloadApk(
    @Path("buildId") buildId: String,
    @Header("X-Builder-Api-Key") apiKey: String?,
  ): Response<ResponseBody>
}

class ProgressFileRequestBody(
  private val file: File,
  private val contentType: MediaType? = "application/zip".toMediaTypeOrNull(),
  private val onProgress: (Float) -> Unit,
) : RequestBody() {
  override fun contentType(): MediaType? = contentType

  override fun contentLength(): Long = file.length()

  override fun writeTo(sink: BufferedSink) {
    val total = file.length().coerceAtLeast(1L)
    val buffer = ByteArray(16 * 1024)
    var uploaded = 0L
    FileInputStream(file).use { input ->
      while (true) {
        val read = input.read(buffer)
        if (read == -1) break
        sink.write(buffer, 0, read)
        uploaded += read
        onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
      }
    }
  }
}

object BuildEngineClientFactory {
  private val moshi: Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

  private val okHttpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(20, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .writeTimeout(180, TimeUnit.SECONDS)
      .addInterceptor(
        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
      )
      .build()

  fun create(baseUrl: String): BuildEngineApi {
    val sanitized =
      baseUrl.trim().let { if (it.endsWith("/")) it else "$it/" }
    return Retrofit.Builder()
      .baseUrl(sanitized)
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(BuildEngineApi::class.java)
  }
}
