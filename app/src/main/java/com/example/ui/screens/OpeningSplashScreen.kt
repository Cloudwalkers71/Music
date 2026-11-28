package com.example.ui.screens

import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.ui.haptics.LocalHapticController
import com.example.ui.theme.OledBlack
import com.example.ui.theme.TextPrimary
import kotlinx.coroutines.delay

@Composable
fun OpeningSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticController.current

    val exoPlayer = remember(context) {
        val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.opening_splash}")
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
            prepare()
        }
    }

    // Safety fallback timeout so emulator or codec stall never traps the user
    LaunchedEffect(Unit) {
        delay(12_000L)
        onFinished()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onFinished()
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onFinished()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    Box(
        modifier = modifier
            .background(OledBlack)
            .testTag("opening_splash_screen")
    ) {
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    exoPlayer.setVideoTextureView(this)
                    exoPlayer.addListener(object : Player.Listener {
                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            if (videoSize.width > 0 && videoSize.height > 0 && width > 0 && height > 0) {
                                applyCenterCropMatrix(
                                    textureView = this@apply,
                                    videoWidth = videoSize.width.toFloat(),
                                    videoHeight = videoSize.height.toFloat()
                                )
                            }
                        }
                    })
                    addOnLayoutChangeListener { _, left, top, right, bottom, _, _, _, _ ->
                        val size = exoPlayer.videoSize
                        if (size.width > 0 && size.height > 0 && right > left && bottom > top) {
                            applyCenterCropMatrix(
                                textureView = this,
                                videoWidth = size.width.toFloat(),
                                videoHeight = size.height.toFloat()
                            )
                        }
                    }
                }
            },
            modifier = Modifier.matchParentSize()
        )

        // Subtle translucent Skip pill
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 16.dp, end = 16.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.42f))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                .clickable {
                    haptics?.lightClick()
                    onFinished()
                }
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("splash_skip_button")
        ) {
            Text(
                text = "Skip",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

private fun applyCenterCropMatrix(
    textureView: TextureView,
    videoWidth: Float,
    videoHeight: Float
) {
    val viewWidth = textureView.width.toFloat()
    val viewHeight = textureView.height.toFloat()
    if (viewWidth <= 0f || viewHeight <= 0f || videoWidth <= 0f || videoHeight <= 0f) return

    val viewRatio = viewWidth / viewHeight
    val videoRatio = videoWidth / videoHeight

    val scaleX: Float
    val scaleY: Float
    if (videoRatio > viewRatio) {
        scaleX = videoRatio / viewRatio
        scaleY = 1f
    } else {
        scaleX = 1f
        scaleY = viewRatio / videoRatio
    }

    val matrix = Matrix().apply {
        setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    }
    textureView.setTransform(matrix)
}
