package com.example.ui

import android.graphics.Matrix
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.data.PhotoItem
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.delay

object VideoViewportMath {
    /**
     * Computes aspect-fit dimensions (width, height) that fit completely inside the viewport
     * in both portrait and landscape orientations without clipping.
     */
    fun computeAspectFitSize(
        containerWidth: Float,
        containerHeight: Float,
        videoAspectRatio: Float
    ): Pair<Float, Float> {
        val safeW = containerWidth.coerceAtLeast(1f)
        val safeH = containerHeight.coerceAtLeast(1f)
        val safeAspect = if (videoAspectRatio.isFinite() && videoAspectRatio > 0.05f) {
            videoAspectRatio.coerceIn(0.2f, 5f)
        } else {
            16f / 9f
        }
        val containerAspect = safeW / safeH
        return if (safeAspect > containerAspect) {
            safeW to (safeW / safeAspect)
        } else {
            (safeH * safeAspect) to safeH
        }
    }

    /**
     * Computes the effective display aspect ratio accounting for pixel aspect ratio and any
     * unapplied rotation degrees reported by the decoder.
     */
    fun computeEffectiveAspectRatio(
        width: Int,
        height: Int,
        pixelWidthHeightRatio: Float = 1f,
        unappliedRotationDegrees: Int = 0
    ): Float {
        if (width <= 0 || height <= 0) return 16f / 9f
        val safePar = if (pixelWidthHeightRatio.isFinite() && pixelWidthHeightRatio > 0f) {
            pixelWidthHeightRatio
        } else {
            1f
        }
        val raw = (width * safePar) / height.toFloat()
        val normalizedRotation = ((unappliedRotationDegrees % 360) + 360) % 360
        val effective = if (normalizedRotation == 90 || normalizedRotation == 270) {
            1f / raw
        } else {
            raw
        }
        return if (effective.isFinite() && effective > 0f) {
            effective.coerceIn(0.25f, 3.5f)
        } else {
            16f / 9f
        }
    }
}

@Composable
fun VideoPlayerPage(
    video: PhotoItem,
    isCurrentPage: Boolean,
    showControls: Boolean,
    onToggleControls: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPlaying by remember(video.id) { mutableStateOf(false) }
    var isBuffering by remember(video.id) { mutableStateOf(true) }
    var isEnded by remember(video.id) { mutableStateOf(false) }
    var isMuted by remember(video.id) { mutableStateOf(false) }
    var hasPlaybackError by remember(video.id) { mutableStateOf(false) }
    var durationMs by remember(video.id) { mutableLongStateOf(video.durationMillis.coerceAtLeast(0L)) }
    var positionMs by remember(video.id) { mutableLongStateOf(0L) }
    var isScrubbing by remember(video.id) { mutableStateOf(false) }
    var scrubPositionMs by remember(video.id) { mutableLongStateOf(0L) }
    var unappliedRotation by remember(video.id) { mutableIntStateOf(0) }
    var videoAspectRatio by remember(video.id) {
        val ratio = VideoViewportMath.computeEffectiveAspectRatio(video.width, video.height)
        mutableFloatStateOf(ratio)
    }

    val exoPlayer = remember(video.id) {
        ExoPlayer.Builder(context.applicationContext).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            repeatMode = Player.REPEAT_MODE_OFF
            prepare()
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    isEnded = false
                    hasPlaybackError = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isEnded = playbackState == Player.STATE_ENDED
                if (exoPlayer.duration > 0L) {
                    durationMs = exoPlayer.duration
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    @Suppress("DEPRECATION")
                    val rot = videoSize.unappliedRotationDegrees
                    unappliedRotation = rot
                    videoAspectRatio = VideoViewportMath.computeEffectiveAspectRatio(
                        width = videoSize.width,
                        height = videoSize.height,
                        pixelWidthHeightRatio = videoSize.pixelWidthHeightRatio,
                        unappliedRotationDegrees = rot
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                hasPlaybackError = true
                isBuffering = false
                AppLogger.e(
                    AppLogCategory.VIDEO,
                    "VideoPlayerPage",
                    "ExoPlayer error playing ${video.displayName}",
                    error
                )
            }
        }
        exoPlayer.addListener(listener)

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.playWhenReady = false
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isCurrentPage, exoPlayer) {
        if (isCurrentPage) {
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, isCurrentPage) {
        while (true) {
            if (isCurrentPage && !isScrubbing) {
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            delay(180L)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(video.id) {
                detectTapGestures(onTap = { onToggleControls() })
            }
    ) {
        val density = LocalDensity.current
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val isCompactHeight = maxHeight < 480.dp

        val (fitW, fitH) = VideoViewportMath.computeAspectFitSize(
            containerWidth = containerW,
            containerHeight = containerH,
            videoAspectRatio = videoAspectRatio
        )

        AndroidView(
            factory = { ctx ->
                TextureView(ctx).also { textureView ->
                    exoPlayer.setVideoTextureView(textureView)
                }
            },
            update = { textureView ->
                val normalizedRot = ((unappliedRotation % 360) + 360) % 360
                if (normalizedRot == 0) {
                    textureView.setTransform(null)
                } else {
                    val vw = textureView.width.toFloat()
                    val vh = textureView.height.toFloat()
                    if (vw > 0f && vh > 0f) {
                        val matrix = Matrix().apply {
                            postRotate(normalizedRot.toFloat(), vw / 2f, vh / 2f)
                            if (normalizedRot == 90 || normalizedRot == 270) {
                                postScale(vh / vw, vw / vh, vw / 2f, vh / 2f)
                            }
                        }
                        textureView.setTransform(matrix)
                    }
                }
            },
            modifier = Modifier
                .align(Alignment.Center)
                .size(
                    width = with(density) { fitW.toDp() },
                    height = with(density) { fitH.toDp() }
                )
                .testTag("video_player_surface")
        )

        if (isBuffering && !hasPlaybackError) {
            CircularProgressIndicator(
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(42.dp)
            )
        }

        if (hasPlaybackError) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.72f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Unable to decode this video format on device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        // Center playback controls
        AnimatedVisibility(
            visible = showControls && !hasPlaybackError,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    IconButton(
                        onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            positionMs = target
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("video_rewind_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = stringResource(R.string.video_rewind),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f)
                ) {
                    IconButton(
                        onClick = {
                            when {
                                isEnded -> {
                                    exoPlayer.seekTo(0L)
                                    exoPlayer.playWhenReady = true
                                    exoPlayer.play()
                                }
                                isPlaying -> {
                                    exoPlayer.playWhenReady = false
                                    exoPlayer.pause()
                                }
                                else -> {
                                    exoPlayer.playWhenReady = true
                                    exoPlayer.play()
                                }
                            }
                        },
                        modifier = Modifier
                            .size(68.dp)
                            .testTag("video_play_pause_button")
                    ) {
                        Icon(
                            imageVector = when {
                                isEnded -> Icons.Filled.Replay
                                isPlaying -> Icons.Filled.Pause
                                else -> Icons.Filled.PlayArrow
                            },
                            contentDescription = when {
                                isEnded -> stringResource(R.string.video_replay)
                                isPlaying -> stringResource(R.string.video_pause)
                                else -> stringResource(R.string.video_play)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f)
                ) {
                    IconButton(
                        onClick = {
                            val maxDur = durationMs.coerceAtLeast(0L)
                            val target = if (maxDur > 0L) {
                                (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                            } else {
                                exoPlayer.currentPosition + 10_000L
                            }
                            exoPlayer.seekTo(target)
                            positionMs = target
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("video_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = stringResource(R.string.video_forward),
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }

        // Bottom scrubber bar above viewer action dock (compact clearance in landscape)
        AnimatedVisibility(
            visible = showControls && !hasPlaybackError,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (isCompactHeight) 84.dp else 112.dp
                )
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    val effectiveDuration = durationMs.coerceAtLeast(1L)
                    val activePos = if (isScrubbing) scrubPositionMs else positionMs
                    val fraction = (activePos.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = Formatters.formatDuration(activePos),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = fraction,
                            onValueChange = { nextFraction ->
                                isScrubbing = true
                                scrubPositionMs = (nextFraction * effectiveDuration).toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(scrubPositionMs)
                                positionMs = scrubPositionMs
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(28.dp)
                                .testTag("video_seek_slider")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("video_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) {
                                    Icons.AutoMirrored.Filled.VolumeOff
                                } else {
                                    Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = stringResource(
                                    if (isMuted) R.string.video_unmute else R.string.video_mute
                                ),
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
