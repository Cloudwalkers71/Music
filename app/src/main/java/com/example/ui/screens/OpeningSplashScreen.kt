package com.example.ui.screens

import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.net.Uri
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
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
    var firstFrameRendered by remember { mutableStateOf(false) }
    var finishedTriggered by remember { mutableStateOf(false) }

    fun triggerFinish() {
        if (!finishedTriggered) {
            finishedTriggered = true
            onFinished()
        }
    }

    val exoPlayer = remember(context) {
        val uri = Uri.parse("android.resource://${context.packageName}/${R.raw.opening_splash}")
        ExoPlayer.Builder(context).build().apply {
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            setMediaItem(MediaItem.fromUri(uri))
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
        }
    }

    // Safety fallback timeout so codec stall never blocks entry
    LaunchedEffect(Unit) {
        delay(12_000L)
        triggerFinish()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                firstFrameRendered = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    exoPlayer.pause()
                    triggerFinish()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                triggerFinish()
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.clearVideoTextureView(null)
            exoPlayer.release()
        }
    }

    val shutterAlpha by animateFloatAsState(
        targetValue = if (firstFrameRendered) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "splashShutterAlpha"
    )

    Box(
        modifier = modifier
            .background(OledBlack)
            .testTag("opening_splash_screen")
    ) {
        AndroidView(
            factory = { ctx ->
                var lastViewW = 0
                var lastViewH = 0
                var lastVideoW = 0
                var lastVideoH = 0
                var prepared = false

                fun updateCropIfNeeded(view: TextureView, videoW: Int, videoH: Int) {
                    val vw = view.width
                    val vh = view.height
                    if (vw <= 0 || vh <= 0 || videoW <= 0 || videoH <= 0) return
                    if (vw == lastViewW && vh == lastViewH && videoW == lastVideoW && videoH == lastVideoH) {
                        return
                    }
                    lastViewW = vw
                    lastViewH = vh
                    lastVideoW = videoW
                    lastVideoH = videoH
                    applyCenterCropMatrix(view, videoW.toFloat(), videoH.toFloat())
                }

                TextureView(ctx).apply {
                    isOpaque = true
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            exoPlayer.setVideoTextureView(this@apply)
                            if (!prepared) {
                                prepared = true
                                exoPlayer.prepare()
                            }
                            val size = exoPlayer.videoSize
                            updateCropIfNeeded(this@apply, size.width, size.height)
                        }

                        override fun onSurfaceTextureSizeChanged(
                            surface: SurfaceTexture,
                            width: Int,
                            height: Int
                        ) {
                            val size = exoPlayer.videoSize
                            updateCropIfNeeded(this@apply, size.width, size.height)
                        }

                        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                            exoPlayer.clearVideoTextureView(this@apply)
                            return true
                        }

                        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                    }

                    exoPlayer.addListener(object : Player.Listener {
                        override fun onVideoSizeChanged(videoSize: VideoSize) {
                            updateCropIfNeeded(this@apply, videoSize.width, videoSize.height)
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Opaque shutter prevents uninitialized TextureView flash before frame 0 renders
        if (shutterAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OledBlack.copy(alpha = shutterAlpha))
            )
        }

        // Translucent Skip pill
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
                    triggerFinish()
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
