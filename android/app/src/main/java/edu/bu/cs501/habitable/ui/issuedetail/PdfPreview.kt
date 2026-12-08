package edu.bu.cs501.habitable.ui.issuedetail

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Full-screen preview of the evidence packet, every page, rendered on the phone with
 * Android's built-in PdfRenderer. The share sheet only shows a thumbnail of page 1,
 * so this is where the tenant (or a demo audience) sees the whole packet before sending it.
 */
@Composable
fun PdfPreviewDialog(file: File, onShare: () -> Unit, onDismiss: () -> Unit) {
    val result by produceState<PreviewResult>(PreviewResult.Loading, file) {
        value = withContext(Dispatchers.IO) {
            try {
                PreviewResult.Ready(renderPdfPages(file, PAGE_WIDTH_PX))
            } catch (e: Exception) {
                PreviewResult.Failed(e.message ?: "unknown error")
            }
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize().testTag("pdf_preview"), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val title = when (val r = result) {
                        is PreviewResult.Ready -> "Evidence packet · ${r.pages.size} " + if (r.pages.size == 1) "page" else "pages"
                        else -> "Evidence packet"
                    }
                    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Close") }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = onShare, modifier = Modifier.testTag("btn_share_pdf")) { Text("Share") }
                }
                when (val r = result) {
                    PreviewResult.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    is PreviewResult.Failed -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("Could not show the PDF here (${r.message}). Use Share to open it in another app.")
                    }
                    is PreviewResult.Ready -> LazyColumn(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(r.pages) { index, page ->
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                                Image(
                                    bitmap = page,
                                    contentDescription = "Page ${index + 1} of ${r.pages.size}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier.fillMaxWidth().background(Color.White),
                                )
                                Text(
                                    "Page ${index + 1} of ${r.pages.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private sealed interface PreviewResult {
    data object Loading : PreviewResult
    data class Ready(val pages: List<ImageBitmap>) : PreviewResult
    data class Failed(val message: String) : PreviewResult
}

/** Renders every page of [file] to a white bitmap [widthPx] wide. Call off the main thread. */
internal fun renderPdfPages(file: File, widthPx: Int): List<ImageBitmap> {
    // PdfRenderer takes ownership of the descriptor and closes it with the renderer.
    val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    val renderer = PdfRenderer(descriptor)
    try {
        return (0 until renderer.pageCount).map { i ->
            val page = renderer.openPage(i)
            try {
                val heightPx = (widthPx.toFloat() * page.height / page.width).toInt()
                val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                bitmap.eraseColor(android.graphics.Color.WHITE)
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap.asImageBitmap()
            } finally {
                page.close()
            }
        }
    } finally {
        renderer.close()
    }
}

private const val PAGE_WIDTH_PX = 1080
