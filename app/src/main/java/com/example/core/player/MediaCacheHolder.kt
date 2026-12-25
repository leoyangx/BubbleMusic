package com.example.core.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Process-wide Media3 SimpleCache (512 MB LRU) for seamless "stream-while-caching"
 * on online HTTP/HTTPS tracks while bypassing the cache for local SAF / MediaStore files.
 */
@OptIn(UnstableApi::class)
object MediaCacheHolder {

    private const val MAX_CACHE_BYTES = 512L * 1024L * 1024L // 512 MB
    private const val CACHE_DIR_NAME = "qipao_audio_stream_cache"

    @Volatile
    private var simpleCache: SimpleCache? = null

    private val streamOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun getCache(context: Context): SimpleCache {
        return simpleCache ?: synchronized(this) {
            simpleCache ?: run {
                val appContext = context.applicationContext
                val cacheDir = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
                val evictor = LeastRecentlyUsedCacheEvictor(MAX_CACHE_BYTES)
                val dbProvider = StandaloneDatabaseProvider(appContext)
                SimpleCache(cacheDir, evictor, dbProvider).also {
                    simpleCache = it
                }
            }
        }
    }

    fun buildRoutingDataSourceFactory(context: Context): DataSource.Factory {
        val appContext = context.applicationContext
        val okHttpFactory = OkHttpDataSource.Factory(streamOkHttpClient)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0.0.0 Mobile Safari/537.36")

        val localFactory = DefaultDataSource.Factory(appContext, okHttpFactory)
        val cache = getCache(appContext)
        val cacheSinkFactory = CacheDataSink.Factory()
            .setCache(cache)
            .setFragmentSize(2L * 1024L * 1024L)

        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(okHttpFactory)
            .setCacheWriteDataSinkFactory(cacheSinkFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        return DataSource.Factory {
            RoutingAudioDataSource(
                networkCachedDataSource = cacheDataSourceFactory.createDataSource(),
                localDataSource = localFactory.createDataSource()
            )
        }
    }

    suspend fun getCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        try {
            getCache(context).cacheSpace
        } catch (_: Throwable) {
            0L
        }
    }

    suspend fun clearCache(context: Context) = withContext(Dispatchers.IO) {
        try {
            val cache = getCache(context)
            cache.keys.toList().forEach { key ->
                try {
                    cache.removeResource(key)
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }

    private class RoutingAudioDataSource(
        private val networkCachedDataSource: DataSource,
        private val localDataSource: DataSource
    ) : DataSource {
        private var activeSource: DataSource? = null

        override fun addTransferListener(transferListener: TransferListener) {
            networkCachedDataSource.addTransferListener(transferListener)
            localDataSource.addTransferListener(transferListener)
        }

        override fun open(dataSpec: DataSpec): Long {
            val scheme = dataSpec.uri.scheme?.lowercase()
            val target = if (scheme == "http" || scheme == "https") {
                networkCachedDataSource
            } else {
                localDataSource
            }
            activeSource = target
            return target.open(dataSpec)
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            return activeSource?.read(buffer, offset, length) ?: -1
        }

        override fun getUri(): Uri? = activeSource?.uri

        override fun close() {
            try {
                activeSource?.close()
            } finally {
                activeSource = null
            }
        }
    }
}
