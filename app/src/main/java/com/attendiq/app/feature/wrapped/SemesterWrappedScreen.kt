package com.attendiq.app.feature.wrapped

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.attendiq.core.common.AttendanceCalculationEngine
import com.attendiq.core.model.SemesterWrappedStats
import java.io.File
import java.io.FileOutputStream

private data class WrappedSlide(
    val eyebrow: String,
    val bigNumber: String,
    val title: String,
    val subtitle: String,
    val colors: List<Color>,
    val shareColors: Pair<Int, Int>
)

@Composable
fun SemesterWrappedScreen(
    stats: SemesterWrappedStats,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val slides = remember(stats) {
        listOf(
            WrappedSlide(
                eyebrow = "BUNKIFY WRAPPED • ${stats.sessionName.uppercase()}",
                bigNumber = AttendanceCalculationEngine.formatPct(stats.overallPct),
                title = stats.personaTitle,
                subtitle = stats.personaTagline,
                colors = listOf(Color(0xFF0F172A), Color(0xFF312E81), Color(0xFF4F46E5)),
                shareColors = AndroidColor.parseColor("#0F172A") to AndroidColor.parseColor("#4F46E5")
            ),
            WrappedSlide(
                eyebrow = "HOURS IN CLASSROOMS",
                bigNumber = "${String.format("%.0f", stats.totalLectureHoursAttended)} hrs",
                title = "${stats.totalAttended} lectures attended",
                subtitle = "${stats.totalBunked} bunked • ${stats.totalAbsent} absent • ${stats.totalCancelled} cancelled by faculty",
                colors = listOf(Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF14B8A6)),
                shareColors = AndroidColor.parseColor("#042F2E") to AndroidColor.parseColor("#14B8A6")
            ),
            WrappedSlide(
                eyebrow = "CONSISTENCY & STREAKS",
                bigNumber = "${stats.longestStreakLectures} in a row",
                title = "Best Weekday: ${stats.mostConsistentWeekday ?: "Not enough data"}",
                subtitle = if (stats.highestSubjectCode != null)
                    "Top: ${stats.highestSubjectCode} (${AttendanceCalculationEngine.formatPct(stats.highestSubjectPct)}) • Needs love: ${stats.lowestSubjectCode ?: "—"} (${AttendanceCalculationEngine.formatPct(stats.lowestSubjectPct)})"
                else "Mark a few classes to unlock your top & lowest subjects!",
                colors = listOf(Color(0xFF4C0519), Color(0xFF9F1239), Color(0xFFE11D48)),
                shareColors = AndroidColor.parseColor("#4C0519") to AndroidColor.parseColor("#E11D48")
            ),
            WrappedSlide(
                eyebrow = "ACADEMIC HUSTLE",
                bigNumber = "${stats.notesCreated} notes",
                title = "${stats.assignmentsCompleted} assignments completed",
                subtitle = "${stats.totalHolidays} official DTU holidays in your term. Stay smart, stay ahead!",
                colors = listOf(Color(0xFF3B0764), Color(0xFF6D28D9), Color(0xFFA855F7)),
                shareColors = AndroidColor.parseColor("#3B0764") to AndroidColor.parseColor("#A855F7")
            )
        )
    }

    var page by remember { mutableIntStateOf(0) }
    val cur = slides[page]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(cur.colors))
            .padding(22.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            // Top progress & close
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    slides.indices.forEach { idx ->
                        LinearProgressIndicator(
                            progress = { if (idx <= page) 1f else 0f },
                            modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(999.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.28f)
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stats.branchSemSec, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold)
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White) }
                }
            }

            // Center animated story card
            AnimatedContent(targetState = cur, label = "wrappedSlide") { slide ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(shape = RoundedCornerShape(999.dp), color = Color.White.copy(alpha = 0.16f)) {
                        Text(
                            slide.eyebrow,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        slide.bigNumber,
                        fontSize = 52.sp,
                        lineHeight = 56.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        slide.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        slide.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White.copy(alpha = 0.88f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }

            // Bottom controls & share card PNG
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { shareWrappedCardImage(context, cur, stats.studentName) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF0F172A)),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share This Card as Image", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { if (page > 0) page-- },
                        enabled = page > 0,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Prev")
                    }
                    Button(
                        onClick = { if (page < slides.lastIndex) page++ else onClose() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.22f), contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (page < slides.lastIndex) "Next" else "Done")
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    "Generated locally from self-reported records • Bunkify",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun shareWrappedCardImage(context: Context, slide: WrappedSlide, studentName: String) {
    runCatching {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), slide.shareColors.first, slide.shareColors.second, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bgPaint)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE; textAlign = Paint.Align.CENTER }
        paint.textSize = 34f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.alpha = 210
        canvas.drawText(slide.eyebrow, w / 2f, 280f, paint)

        paint.alpha = 255
        paint.textSize = 112f
        canvas.drawText(slide.bigNumber, w / 2f, 590f, paint)

        paint.textSize = 54f
        canvas.drawText(slide.title, w / 2f, 700f, paint)

        paint.textSize = 36f
        paint.typeface = Typeface.DEFAULT
        paint.alpha = 220
        val words = slide.subtitle.split(" ")
        var line = ""
        var y = 800f
        for (word in words) {
            val test = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(test) > w - 160f) {
                canvas.drawText(line, w / 2f, y, paint)
                line = word
                y += 50f
            } else {
                line = test
            }
        }
        if (line.isNotEmpty()) canvas.drawText(line, w / 2f, y, paint)

        paint.textSize = 30f
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.alpha = 185
        canvas.drawText("Bunkify • Bunk Smart. Stay on Track. • $studentName", w / 2f, h - 120f, paint)

        val dir = File(context.cacheDir, "wrapped").apply { mkdirs() }
        val file = File(dir, "Bunkify_Wrapped_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Bunkify Wrapped").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
