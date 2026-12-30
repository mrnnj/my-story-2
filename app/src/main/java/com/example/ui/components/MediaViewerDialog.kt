package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage

data class ViewerMediaItem(
    val uriString: String,
    val isVideo: Boolean
)

@Composable
fun MediaViewerDialog(
    items: List<ViewerMediaItem>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) {
        onDismiss()
        return
    }
    var currentIndex by remember(items, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, items.lastIndex))
    }
    val current = items[currentIndex]
    val context = LocalContext.current
    val backdrop = Color(0xFF0E0D0C)
    val foreground = Color(0xFFF6F1E9)
    val pillBg = Color(0x88000000)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backdrop)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("media_viewer_dialog")
        ) {
            if (current.isVideo) {
                InAppVideoPlayer(
                    uriString = current.uriString,
                    foregroundColor = foreground,
                    onOpenExternal = { openMediaExternally(context, current.uriString, true) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ZoomablePhoto(
                    uriString = current.uriString,
                    description = "Photo ${currentIndex + 1} of ${items.size}",
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .background(pillBg, CircleShape)
                        .testTag("media_viewer_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close viewer",
                        tint = foreground
                    )
                }

                if (items.size > 1) {
                    Surface(
                        color = pillBg,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "${currentIndex + 1} / ${items.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = foreground,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                IconButton(
                    onClick = { openMediaExternally(context, current.uriString, current.isVideo) },
                    modifier = Modifier
                        .background(pillBg, CircleShape)
                        .testTag("media_viewer_open_external")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = "Open in another app",
                        tint = foreground
                    )
                }
            }

            // Bottom prev/next controls when multiple items
            if (items.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { currentIndex = (currentIndex - 1 + items.size) % items.size },
                        modifier = Modifier
                            .background(pillBg, CircleShape)
                            .testTag("media_viewer_prev")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Previous item",
                            tint = foreground
                        )
                    }
                    IconButton(
                        onClick = { currentIndex = (currentIndex + 1) % items.size },
                        modifier = Modifier
                            .background(pillBg, CircleShape)
                            .testTag("media_viewer_next")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = "Next item",
                            tint = foreground
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(
    uriString: String,
    description: String,
    modifier: Modifier = Modifier
) {
    var scale by remember(uriString) { mutableFloatStateOf(1f) }
    var offset by remember(uriString) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .pointerInput(uriString) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.4f
                        }
                    }
                )
            }
            .pointerInput(uriString) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = nextScale
                    offset = if (nextScale > 1.01f) {
                        offset + pan
                    } else {
                        Offset.Zero
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = Uri.parse(uriString),
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
private fun InAppVideoPlayer(
    uriString: String,
    foregroundColor: Color,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isLoading by remember(uriString) { mutableStateOf(true) }
    var hasError by remember(uriString) { mutableStateOf(false) }
    var videoViewRef by remember(uriString) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(uriString) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (!hasError) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        val controller = MediaController(ctx)
                        controller.setAnchorView(this)
                        setMediaController(controller)
                        setOnPreparedListener { mp ->
                            isLoading = false
                            mp.isLooping = false
                            start()
                        }
                        setOnErrorListener { _, _, _ ->
                            isLoading = false
                            hasError = true
                            true
                        }
                        setVideoURI(Uri.parse(uriString))
                        videoViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 64.dp)
            )
        }

        if (isLoading && !hasError) {
            CircularProgressIndicator(
                color = foregroundColor,
                strokeWidth = 2.dp,
                modifier = Modifier.size(36.dp)
            )
        }

        if (hasError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Text(
                    text = "This video couldn't play inside the app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = foregroundColor
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenExternal) {
                    Text("Open in Video Player")
                }
            }
        }
    }
}

private fun openMediaExternally(context: Context, uriString: String, isVideo: Boolean) {
    val uri = Uri.parse(uriString)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, if (isVideo) "video/*" else "image/*")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        runCatching {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(fallback)
        }
    }
}
