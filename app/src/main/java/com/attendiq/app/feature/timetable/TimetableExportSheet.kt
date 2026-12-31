package com.attendiq.app.feature.timetable

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendiq.core.database.HolidayEntity
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableSlotModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimetableExportSheet(
    profile: StudentProfileModel,
    slots: List<TimetableSlotModel>,
    subjectColors: Map<String, Long>,
    holidaysInSession: List<HolidayEntity>,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pdfFile by remember { mutableStateOf<File?>(null) }
    var pngFile by remember { mutableStateOf<File?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var darkExport by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pdfFile
        if (uri != null && file != null) {
            TimetablePdfGenerator.copyToUri(context, file, uri)
                .onSuccess { onMessage("Saved personalized timetable PDF!") }
                .onFailure { onMessage("Failed to save PDF: ${it.message}") }
        }
    }

    LaunchedEffect(profile, slots, holidaysInSession, darkExport) {
        withContext(Dispatchers.IO) {
            runCatching {
                val file = TimetablePdfGenerator.generatePdf(context, profile, slots, subjectColors, holidaysInSession, darkExport)
                val png = TimetablePdfGenerator.generatePng(context, profile, slots, subjectColors, holidaysInSession, darkExport)
                val bmp = TimetablePdfGenerator.renderPreviewBitmap(file)
                Triple(file, png, bmp)
            }.onSuccess { (f, p, b) ->
                pdfFile = f
                pngFile = p
                previewBitmap = b
            }.onFailure {
                errorMsg = it.message ?: "PDF generation failed"
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Personalized Timetable Export", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(
                "A4 Landscape PDF & Hi-Res PNG • ${slots.map { it.subjectCode }.distinct().size} subjects • ${holidaysInSession.size} DTU holidays.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !darkExport, onClick = { darkExport = false }, label = { Text("Light Theme") })
                FilterChip(selected = darkExport, onClick = { darkExport = true }, label = { Text("Dark Theme") })
            }

            Surface(
                modifier = Modifier.fillMaxWidth().aspectRatio(842f / 595f).clip(RoundedCornerShape(12.dp)),
                color = Color.White,
                tonalElevation = 2.dp,
                shadowElevation = 2.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    when {
                        errorMsg != null -> Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        previewBitmap != null -> Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "PDF Preview",
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.Fit
                        )
                        else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Rendering A4 preview…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = pdfFile != null,
                    onClick = { pdfFile?.let { saveLauncher.launch(it.name) } }
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download PDF")
                }
                Button(
                    enabled = pdfFile != null,
                    onClick = { pdfFile?.let { TimetablePdfGenerator.sharePdf(context, it) } }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PDF")
                }
                OutlinedButton(
                    enabled = pngFile != null,
                    onClick = { pngFile?.let { TimetablePdfGenerator.sharePng(context, it) } }
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PNG")
                }
                OutlinedButton(
                    enabled = pdfFile != null,
                    onClick = { pdfFile?.let { TimetablePdfGenerator.printPdf(context, it) } }
                ) {
                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Print")
                }
            }
        }
    }
}
