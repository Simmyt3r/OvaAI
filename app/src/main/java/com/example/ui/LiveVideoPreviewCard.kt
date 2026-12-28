package com.example.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.model.BatchPhoto
import com.example.model.FilterAdjustments
import com.example.model.FilterPreset
import com.example.model.formatMediaDuration
import com.example.processing.VideoFilterEngine
import com.example.ui.theme.StudioColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(UnstableApi::class)
@Composable
fun LiveVideoPreviewContent(
    video: BatchPhoto,
    activeFilter: FilterPreset,
    strength: Float,
    adjustments: FilterAdjustments,
    muteVideoAudio: Boolean,
    onMuteVideoAudioChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPlaying by remember(video.id) { mutableStateOf(true) }
    var positionMs by remember(video.id) { mutableLongStateOf(0L) }
    var durationMs by remember(video.id, video.durationMs) {
        mutableLongStateOf(video.durationMs ?: 0L)
    }
    var isScrubbing by remember { mutableStateOf(false) }
    var videoAspect by remember(video.id) { mutableStateOf(16f / 9f) }

    val videoEffects = remember(activeFilter, strength, adjustments) {
        VideoFilterEngine.buildVideoEffects(activeFilter, strength, adjustments)
    }

    val exoPlayer = remember(context) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true
        }
    }

    LaunchedEffect(video.id, video.sourceUri) {
        exoPlayer.setMediaItem(MediaItem.fromUri(video.sourceUri))
        exoPlayer.setVideoEffects(videoEffects)
        exoPlayer.volume = if (muteVideoAudio) 0f else 1f
        exoPlayer.prepare()
        exoPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(videoEffects) {
        exoPlayer.setVideoEffects(videoEffects)
    }

    LaunchedEffect(muteVideoAudio) {
        exoPlayer.volume = if (muteVideoAudio) 0f else 1f
    }

    LaunchedEffect(exoPlayer, isPlaying, isScrubbing) {
        while (isActive) {
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            val playerDur = exoPlayer.duration
            if (playerDur > 0L) {
                durationMs = playerDur
            }
            delay(180L)
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner) {
        val playerListener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    val rawRatio = (videoSize.width * videoSize.pixelWidthHeightRatio) / videoSize.height
                    videoAspect = rawRatio.coerceIn(0.65f, 1.9f)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val dur = exoPlayer.duration
                if (dur > 0L) durationMs = dur
            }
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                else -> Unit
            }
        }
        exoPlayer.addListener(playerListener)
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            exoPlayer.removeListener(playerListener)
            exoPlayer.release()
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp, max = 300.dp)
                .aspectRatio(videoAspect)
                .clip(RoundedCornerShape(14.dp))
                .background(Color.Black)
                .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(14.dp))
                .clickable {
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                        isPlaying = false
                    } else {
                        exoPlayer.play()
                        isPlaying = true
                    }
                }
                .testTag("live_video_preview_surface")
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "LIVE · ${activeFilter.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = StudioColors.Accent,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.68f),
                border = BorderStroke(
                    1.dp,
                    if (muteVideoAudio) StudioColors.SkippedBg.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (muteVideoAudio) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = null,
                        tint = if (muteVideoAudio) StudioColors.SkippedBg else Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (muteVideoAudio) "MUTED" else "AUDIO ON",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (muteVideoAudio) StudioColors.SkippedBg else Color.White
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(StudioColors.SurfaceInset)
                .border(1.dp, StudioColors.BorderLine, RoundedCornerShape(12.dp))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                        isPlaying = false
                    } else {
                        exoPlayer.play()
                        isPlaying = true
                    }
                },
                modifier = Modifier.testTag("video_preview_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause video preview" else "Play video preview",
                    tint = StudioColors.Accent
                )
            }

            val safeDuration = durationMs.coerceAtLeast(1L)
            Slider(
                value = positionMs.coerceIn(0L, safeDuration).toFloat(),
                onValueChange = { newPos ->
                    isScrubbing = true
                    positionMs = newPos.toLong()
                },
                onValueChangeFinished = {
                    exoPlayer.seekTo(positionMs)
                    isScrubbing = false
                },
                valueRange = 0f..safeDuration.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = StudioColors.Accent,
                    activeTrackColor = StudioColors.Accent,
                    inactiveTrackColor = StudioColors.ProgressTrack
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("video_preview_scrubber")
            )

            Spacer(modifier = Modifier.width(6.dp))

            Text(
                text = "${formatMediaDuration(positionMs)} / ${formatMediaDuration(durationMs)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = StudioColors.TextSoft
            )

            IconButton(
                onClick = { onMuteVideoAudioChange(!muteVideoAudio) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("video_preview_mute_toggle")
            ) {
                Icon(
                    imageVector = if (muteVideoAudio) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = if (muteVideoAudio) "Unmute video audio" else "Mute video audio",
                    tint = if (muteVideoAudio) StudioColors.SkippedBg else StudioColors.TextPrimary
                )
            }
        }
    }
}
