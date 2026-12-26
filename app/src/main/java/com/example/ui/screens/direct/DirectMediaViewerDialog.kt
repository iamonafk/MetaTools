package com.example.ui.screens.direct

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.direct.DirectMediaManager
import com.example.model.DirectMessage
import com.example.model.MessageType
import java.io.File

@Composable
fun DirectMediaViewerDialog(
    message: DirectMessage,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hasLocalFile = remember(message.mediaLocalPath) {
        message.mediaLocalPath.isNotBlank() && File(message.mediaLocalPath).exists()
    }
    val bitmap = remember(message.mediaLocalPath, message.mediaThumbLocalPath) {
        when (MessageType.fromRaw(message.type)) {
            MessageType.PHOTO -> DirectMediaManager.decodeFileBitmap(
                message.mediaLocalPath.ifBlank { message.mediaThumbLocalPath },
                maxDim = 1920
            )
            MessageType.VIDEO -> DirectMediaManager.decodeFileBitmap(message.mediaThumbLocalPath, maxDim = 960)
            else -> null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (message.type == MessageType.PHOTO.name && bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = message.mediaFileName.ifBlank { "Local photo" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 72.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = message.mediaFileName.ifBlank { "Video preview" },
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    } else {
                        Icon(Icons.Default.Videocam, null, tint = Color.White, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    Text(
                        text = message.mediaFileName.ifBlank { "Local Media" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (hasLocalFile) {
                            message.mediaStorageNote.ifBlank { "Stored privately on this device." }
                        } else {
                            "Local file is no longer present in app-private storage."
                        },
                        color = Color(0xFFD1D5DB),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    if (hasLocalFile && message.type == MessageType.VIDEO.name) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = {
                            DirectMediaManager.openLocalVideoExternal(
                                context,
                                message.mediaLocalPath,
                                message.mediaMimeType
                            )
                        }) {
                            Icon(Icons.Default.PlayArrow, null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play Video")
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 8.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Close viewer", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = message.mediaFileName.ifBlank { message.type },
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = "${message.mediaQuality} · ${DirectMediaManager.formatBytes(message.mediaSizeBytes)}",
                        color = Color(0xFF9CA3AF),
                        fontSize = 11.sp
                    )
                }
                if (hasLocalFile) {
                    IconButton(
                        onClick = {
                            DirectMediaManager.shareLocalFile(
                                context,
                                message.mediaLocalPath,
                                message.mediaMimeType
                            )
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share local file", tint = Color.White)
                    }
                }
            }

            if (message.text.isNotBlank()) {
                Surface(
                    color = Color.Black.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(message.text, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
