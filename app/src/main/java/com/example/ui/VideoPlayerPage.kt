package com.example.ui

import android.graphics.Matrix
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.PhotoItem
import com.example.logging.AppLogCategory
import com.example.logging.AppLogger
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun VideoPlayerPage(
    video: PhotoItem,
    isCurrentPage: Boolean,
    showChrome: Boolean,
    pausePlayback: Boolean,
    onTapToggleChrome: () -> Unit,
    onPullUpDetails: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val pullUpThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }

    var pullUpOffsetY by remember(video.id) { mutableFloatStateOf(0f) }
    val animatedPullUpY by animateFloatAsState(
        targetValue = pullUpOffsetY,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 450f),
        label = "videoPullUpRubberBand"
    )

    var isPlaying by remember(video.id) { mutableStateOf(false) }
    var isBuffering by remember(video.id) { mutableStateOf(false) }
    var isEnded by remember(video.id) { mutableStateOf(false) }
    var isMuted by remember(video.id) { mutableStateOf(false) }
    var hasRenderedFirstFrame by remember(video.id) { mutableStateOf(false) }
    var currentPositionMs by remember(video.id) { mutableLongStateOf(0L) }
    var durationMs by remember(video.id) { mutableLongStateOf(video.durationMillis.coerceAtLeast(0L)) }
    var isScrubbing by remember(video.id) { mutableStateOf(false) }
    var scrubPositionMs by remember(video.id) { mutableLongStateOf(0L) }
    var videoWidth by remember(video.id) { mutableIntStateOf(video.width) }
    var videoHeight by remember(video.id) { mutableIntStateOf(video.height) }

    val exoPlayer = remember(video.id) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(video.uri))
                prepare()
            }
    }

    val textureViewRef = remember(video.id) { mutableStateOf<TextureView?>(null) }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY && exoPlayer.duration > 0L) {
                    durationMs = exoPlayer.duration
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                AppLogger.d(AppLogCategory.VIDEO, "VideoPlayer", "Rendered first frame for ${video.displayName}")
            }

            override fun onPlayerError(error: PlaybackException) {
                AppLogger.e(
                    AppLogCategory.VIDEO,
                    "VideoPlayer",
                    "Playback error for ${video.displayName} (code=${error.errorCodeName})",
                    error
                )
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    videoWidth = videoSize.width
                    videoHeight = videoSize.height
                    textureViewRef.value?.let { tv ->
                        applyVideoAspectMatrix(tv, videoSize.width, videoSize.height)
                    }
                }
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.clearVideoTextureView(textureViewRef.value)
            exoPlayer.release()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(isCurrentPage, pausePlayback) {
        if (isCurrentPage && !pausePlayback) {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0L)
            }
            exoPlayer.playWhenReady = true
        } else {
            exoPlayer.pause()
        }
    }

    LaunchedEffect(isMuted) {
        exoPlayer.volume = if (isMuted) 0f else 1f
    }

    LaunchedEffect(exoPlayer, isCurrentPage) {
        while (isCurrentPage) {
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                val playerDuration = exoPlayer.duration
                if (playerDuration > 0L) {
                    durationMs = playerDuration
                }
            }
            delay(200L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(video.id) {
                detectTapGestures(
                    onTap = { onTapToggleChrome() }
                )
            }
            .pointerInput(video.id) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var totalDx = 0f
                    var totalDy = 0f
                    var isVerticalPullUp = false
                    var triggeredPullUp = false

                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        val panChange = event.calculatePan()

                        if (pointerCount == 1) {
                            totalDx += panChange.x
                            totalDy += panChange.y

                            if (!isVerticalPullUp && totalDy < -18f && abs(totalDy) > abs(totalDx) * 1.35f) {
                                isVerticalPullUp = true
                            }

                            if (isVerticalPullUp) {
                                pullUpOffsetY = (totalDy * 0.35f).coerceIn(-110f, 0f)
                                event.changes.forEach { it.consume() }
                                if (!triggeredPullUp && totalDy < -pullUpThresholdPx) {
                                    triggeredPullUp = true
                                    onPullUpDetails()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    pullUpOffsetY = 0f
                }
            }
            .testTag("video_player_page"),
        contentAlignment = Alignment.Center
    ) {
        // Video rendering TextureView (avoids SurfaceView z-order glitches inside HorizontalPager)
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                        val tv = view as TextureView
                        applyVideoAspectMatrix(tv, videoWidth, videoHeight)
                    }
                    textureViewRef.value = this
                    exoPlayer.setVideoTextureView(this)
                }
            },
            update = { tv ->
                applyVideoAspectMatrix(tv, videoWidth, videoHeight)
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = animatedPullUpY
                }
        )

        // Show crisp video poster thumbnail until first frame is rendered
        if (!hasRenderedFirstFrame) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(video.uri)
                    .crossfade(false)
                    .build(),
                contentDescription = video.displayName,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = animatedPullUpY
                    }
            )
        }

        // Center playback controls
        AnimatedVisibility(
            visible = showChrome || isBuffering || !isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (showChrome) {
                    Surface(
                        onClick = {
                            val target = (exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)
                            exoPlayer.seekTo(target)
                            currentPositionMs = target
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.52f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_rewind_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Replay10,
                                contentDescription = stringResource(R.string.video_rewind),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                Surface(
                    onClick = {
                        when {
                            isEnded -> {
                                exoPlayer.seekTo(0L)
                                exoPlayer.play()
                            }
                            isPlaying -> exoPlayer.pause()
                            else -> exoPlayer.play()
                        }
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f),
                    contentColor = Color.White,
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("video_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            Icon(
                                imageVector = when {
                                    isEnded -> Icons.Filled.Replay
                                    isPlaying -> Icons.Filled.Pause
                                    else -> Icons.Filled.PlayArrow
                                },
                                contentDescription = stringResource(
                                    when {
                                        isEnded -> R.string.video_replay
                                        isPlaying -> R.string.video_pause
                                        else -> R.string.video_play
                                    }
                                ),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }

                if (showChrome) {
                    Surface(
                        onClick = {
                            val maxDur = durationMs.coerceAtLeast(0L)
                            val target = if (maxDur > 0L) {
                                (exoPlayer.currentPosition + 10_000L).coerceAtMost(maxDur)
                            } else {
                                exoPlayer.currentPosition + 10_000L
                            }
                            exoPlayer.seekTo(target)
                            currentPositionMs = target
                        },
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.52f),
                        contentColor = Color.White,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("video_forward_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Forward10,
                                contentDescription = stringResource(R.string.video_forward),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }

        // Scrubber bar floating cleanly above the bottom viewer action dock
        AnimatedVisibility(
            visible = showChrome,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 112.dp)
        ) {
            val safeDuration = durationMs.coerceAtLeast(1L)
            val displayedPosition = if (isScrubbing) scrubPositionMs else currentPositionMs
            val sliderProgress = (displayedPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.58f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_scrubber_bar")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Formatters.formatDuration(displayedPosition),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Slider(
                            value = sliderProgress,
                            onValueChange = { fraction ->
                                isScrubbing = true
                                scrubPositionMs = (fraction * safeDuration).toLong()
                            },
                            onValueChangeFinished = {
                                exoPlayer.seekTo(scrubPositionMs)
                                currentPositionMs = scrubPositionMs
                                isScrubbing = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .testTag("video_timeline_slider")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Formatters.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = { isMuted = !isMuted },
                            modifier = Modifier
                                .size(40.dp)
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

private fun applyVideoAspectMatrix(
    textureView: TextureView,
    videoWidth: Int,
    videoHeight: Int
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0 || videoHeight <= 0) return

    val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
    val viewRatio = viewWidth / viewHeight

    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    } else {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}
