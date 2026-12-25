package com.example.data.remote

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface NeteaseApiService {

    @GET("register/anonimous")
    suspend fun registerAnonymous(
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("login/qr/key")
    suspend fun getQrKey(
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("login/qr/create")
    suspend fun createQr(
        @Query("key") key: String,
        @Query("qrimg") qrimg: Boolean = true,
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("login/qr/check")
    suspend fun checkQr(
        @Query("key") key: String,
        @Query("noCookie") noCookie: Boolean = true,
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("login/status")
    suspend fun getLoginStatus(
        @Query("cookie") cookie: String? = null,
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("logout")
    suspend fun logout(
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("personalized")
    suspend fun getPersonalizedPlaylists(
        @Query("limit") limit: Int = 18
    ): ResponseBody

    @GET("personalized/newsong")
    suspend fun getPersonalizedNewSongs(
        @Query("limit") limit: Int = 20
    ): ResponseBody

    @GET("toplist/detail")
    suspend fun getTopListDetail(): ResponseBody

    @GET("recommend/songs")
    suspend fun getDailyRecommendSongs(
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("user/playlist")
    suspend fun getUserPlaylists(
        @Query("uid") uid: Long,
        @Query("limit") limit: Int = 50,
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("likelist")
    suspend fun getLikeList(
        @Query("uid") uid: Long,
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("search/hot/detail")
    suspend fun getHotSearchDetail(): ResponseBody

    @GET("cloudsearch")
    suspend fun cloudSearch(
        @Query("keywords") keywords: String,
        @Query("type") type: Int = 1,
        @Query("limit") limit: Int = 30,
        @Query("offset") offset: Int = 0
    ): ResponseBody

    @GET("playlist/detail")
    suspend fun getPlaylistDetail(
        @Query("id") id: Long
    ): ResponseBody

    @GET("playlist/track/all")
    suspend fun getPlaylistTracks(
        @Query("id") id: Long,
        @Query("limit") limit: Int = 60,
        @Query("offset") offset: Int = 0
    ): ResponseBody

    @GET("album")
    suspend fun getAlbumDetail(
        @Query("id") id: Long
    ): ResponseBody

    @GET("song/detail")
    suspend fun getSongDetail(
        @Query("ids") ids: String
    ): ResponseBody

    @GET("song/url/v1")
    suspend fun getSongUrlV1(
        @Query("id") id: String,
        @Query("level") level: String = "exhigh",
        @Query("unblock") unblock: Boolean = true,
        @Query("timestamp") timestamp: Long = System.currentTimeMillis()
    ): ResponseBody

    @GET("lyric")
    suspend fun getLyric(
        @Query("id") id: Long
    ): ResponseBody

    @GET("simi/song")
    suspend fun getSimilarSongs(
        @Query("id") id: Long
    ): ResponseBody

    companion object {
        const val BASE_URL = "https://netease-cloud-music-api-pearl-sigma-25.vercel.app/"
        private const val CHINA_REAL_IP = "116.25.146.177"

        fun create(
            cookieProvider: () -> String,
            sharedOkHttpClient: OkHttpClient? = null
        ): Pair<NeteaseApiService, OkHttpClient> {
            val neteaseInterceptor = Interceptor { chain ->
                val original = chain.request()
                val originalUrl = original.url
                val urlBuilder = originalUrl.newBuilder()

                if (originalUrl.queryParameter("realIP") == null) {
                    urlBuilder.addQueryParameter("realIP", CHINA_REAL_IP)
                }

                val skipCookie = originalUrl.queryParameter("noCookie") == "true" ||
                    originalUrl.encodedPath.contains("register/anonimous") ||
                    originalUrl.encodedPath.contains("login/qr/")

                val activeCookie = if (skipCookie) "" else cookieProvider().trim()
                val requestBuilder = original.newBuilder()
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                    )

                if (activeCookie.isNotEmpty()) {
                    requestBuilder.header("Cookie", activeCookie)
                    if (originalUrl.queryParameter("cookie") == null) {
                        urlBuilder.addQueryParameter("cookie", activeCookie)
                    }
                }

                requestBuilder.url(urlBuilder.build())
                chain.proceed(requestBuilder.build())
            }

            val client = (sharedOkHttpClient?.newBuilder() ?: OkHttpClient.Builder())
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(18, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .addInterceptor(neteaseInterceptor)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .build()

            return retrofit.create(NeteaseApiService::class.java) to client
        }
    }
}
