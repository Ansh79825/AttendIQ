package com.attendiq.app.feature.notes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.attendiq.core.database.NoteDownloadEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * In-app offline PDF & image previewer for downloaded Bunkify Community Notes.
 * Uses Android's native PdfRenderer with zero extra dependencies.
 */
@Composable
fun NotePreviewDialog(
    download: NoteDownloadEntity,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val file = remember(download.localPath) { File(download.localPath) }
    val isPdf = remember(download) {
        download.mimeType == "application/pdf" || download.fileName.endsWith(".pdf", true)
    }
    val isImage = remember(download) {
        download.mimeType.startsWith("image/") ||
            listOf(".jpg", ".jpeg", ".png", ".webp").any { download.fileName.endsWith(it, true) }
    }

    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(1) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val pdfHandle = remember(file, isPdf) {
        if (isPdf && file.exists()) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                pfd to PdfRenderer(pfd)
            }.getOrNull()
        } else null
    }

    DisposableEffect(pdfHandle) {
        onDispose {
            runCatching { pdfHandle?.second?.close() }
            runCatching { pdfHandle?.first?.close() }
        }
    }

    LaunchedEffect(file, pageIndex, pdfHandle) {
        if (!file.exists()) {
            errorMsg = "Offline file missing. Please re-download."
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            if (isPdf && pdfHandle != null) {
                val renderer = pdfHandle.second
                pageCount = renderer.pageCount
                val idx = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                runCatching {
                    val page = renderer.openPage(idx)
                    val bmp = Bitmap.createBitmap(page.width * 2, page.height * 2, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(AndroidColor.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmap = bmp
                }.onFailure { errorMsg = it.message }
            } else if (isImage) {
                bitmap = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
                if (bitmap == null) errorMsg = "Unable to decode image preview."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(download.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${download.subjectCode} • ${download.fileName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                    IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, contentDescription = "Share") }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        !isPdf && !isImage -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            Icon(Icons.Rounded.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Preview not available for this document type.", style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onShare) { Text("Open / Share Externally") }
                        }
                        bitmap == null -> CircularProgressIndicator()
                        else -> Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = download.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(8.dp)
                        )
                    }
                }

                if (isPdf && pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { if (pageIndex > 0) pageIndex-- }, enabled = pageIndex > 0) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous page")
                        }
                        Text("Page ${pageIndex + 1} of $pageCount", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { if (pageIndex < pageCount - 1) pageIndex++ }, enabled = pageIndex < pageCount - 1) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next page")
                        }
                    }
                }
            }
        }
    }
}
