package com.example.util

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.Coil
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.example.BuildConfig
import java.io.File

/**
 * Provides persistent on-device LRU disk & memory caching for ExoPlayer videos/audio
 * and Coil images so repeat loops, replays, avatars, and feed scrollbacks load
 * instantaneously without consuming repeat Supabase egress bandwidth.
 */
object MediaCacheProvider {
    private const val VIDEO_CACHE_MAX_BYTES = 250L * 1024L * 1024L // 250 MB LRU
    private const val IMAGE_CACHE_MAX_BYTES = 250L * 1024L * 1024L // 250 MB LRU

    @Volatile
    private var coilConfigured = false

    @Volatile
    private var simpleCache: SimpleCache? = null

    private val cacheLock = Any()

    fun ensureCoilConfigured(context: Context) {
        if (coilConfigured) return
        synchronized(cacheLock) {
            if (coilConfigured) return
            val appCtx = context.applicationContext
            Coil.setImageLoader {
                ImageLoader.Builder(appCtx)
                    .memoryCache {
                        MemoryCache.Builder(appCtx)
                            .maxSizePercent(0.25)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(File(appCtx.cacheDir, "momi_image_cache"))
                            .maxSizeBytes(IMAGE_CACHE_MAX_BYTES)
                            .build()
                    }
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .respectCacheHeaders(false)
                    .crossfade(true)
                    .build()
            }
            coilConfigured = true
        }
    }

    @OptIn(UnstableApi::class)
    fun getVideoCache(context: Context): SimpleCache {
        simpleCache?.let { return it }
        return synchronized(cacheLock) {
            simpleCache ?: run {
                val appCtx = context.applicationContext
                val cacheDir = File(appCtx.cacheDir, "momi_video_cache").apply {
                    if (!exists()) mkdirs()
                }
                val evictor = LeastRecentlyUsedCacheEvictor(VIDEO_CACHE_MAX_BYTES)
                val dbProvider = StandaloneDatabaseProvider(appCtx)
                SimpleCache(cacheDir, evictor, dbProvider).also { created ->
                    simpleCache = created
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    fun buildCachedMediaSourceFactory(context: Context): DefaultMediaSourceFactory {
        val appCtx = context.applicationContext
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("Momi-Android/${BuildConfig.VERSION_NAME}")
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)

        val upstreamFactory = DefaultDataSource.Factory(appCtx, httpFactory)
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(getVideoCache(appCtx))
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        return DefaultMediaSourceFactory(appCtx).setDataSourceFactory(cacheDataSourceFactory)
    }
}
