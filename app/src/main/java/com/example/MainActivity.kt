package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.example.ai.configureAppCheck
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import com.example.ui.ApertureApp
import com.example.ui.theme.ApertureTheme
import com.example.viewmodel.GalleryViewModel

class MainActivity : ComponentActivity() {

    private val galleryViewModel: GalleryViewModel by viewModels {
        GalleryViewModel.Factory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLogger.initialize(applicationContext)
        configureAppCheck(this, intent)
        AppLogger.i(AppLogCategory.APP, "MainActivity", "onCreate completed; configuring image loader and edge-to-edge UI")
        Coil.setImageLoader {
            ImageLoader.Builder(applicationContext)
                .components {
                    add(VideoFrameDecoder.Factory())
                }
                .crossfade(true)
                .build()
        }
        enableEdgeToEdge()
        setContent {
            val uiState by galleryViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (uiState.darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (uiState.darkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            ApertureTheme(darkTheme = uiState.darkTheme) {
                ApertureApp(viewModel = galleryViewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppLogger.d(AppLogCategory.APP, "MainActivity", "Activity resumed")
    }
}
