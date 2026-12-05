package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.BitmapFactoryDecoder
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.MediaStoreThumbnailFetcher
import com.example.data.ThemeMode
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.example.ui.ApertureApp
import com.example.ui.theme.ApertureTheme
import com.example.viewmodel.GalleryViewModel

class MainActivity : FragmentActivity() {

    private val galleryViewModel: GalleryViewModel by viewModels {
        GalleryViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogger.initialize(applicationContext)
        AppLogger.i(AppLogCategory.APP, "MainActivity", "onCreate completed; configuring image loader and edge-to-edge UI")
        if (savedInstanceState == null) {
            galleryViewModel.handleIncomingExternalIntent(intent)
        }
        Coil.setImageLoader {
            ImageLoader.Builder(applicationContext)
                .components {
                    add(MediaStoreThumbnailFetcher.Factory(applicationContext))
                    add(BitmapFactoryDecoder.Factory(maxParallelism = 8))
                    add(VideoFrameDecoder.Factory())
                }
                .memoryCache {
                    MemoryCache.Builder(applicationContext)
                        .maxSizePercent(0.35)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(applicationContext.cacheDir.resolve("coil_thumb_cache"))
                        .maxSizeBytes(250L * 1024L * 1024L)
                        .build()
                }
                .allowRgb565(true)
                .crossfade(false)
                .build()
        }
        enableEdgeToEdge()
        setContent {
            val uiState by galleryViewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val effectiveDarkTheme = when (uiState.themeConfig.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            LaunchedEffect(effectiveDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (effectiveDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (effectiveDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            ApertureTheme(
                darkTheme = effectiveDarkTheme,
                themeConfig = uiState.themeConfig
            ) {
                ApertureApp(viewModel = galleryViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        galleryViewModel.handleIncomingExternalIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        galleryViewModel.onAppResumed()
        AppLogger.d(AppLogCategory.APP, "MainActivity", "Activity resumed")
    }

    override fun onStop() {
        super.onStop()
        galleryViewModel.lockPrivateVault()
    }
}
