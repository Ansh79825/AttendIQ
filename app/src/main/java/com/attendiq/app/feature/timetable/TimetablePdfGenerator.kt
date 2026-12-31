package com.attendiq.app.feature.timetable

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.attendiq.core.common.CampusClock
import com.attendiq.core.database.HolidayEntity
import com.attendiq.core.model.StudentProfileModel
import com.attendiq.core.model.TimetableSlotModel
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object TimetablePdfGenerator {

    // A4 Landscape at 72 dpi points
    private const val PAGE_W = 842
    private const val PAGE_H = 595

    fun generatePdf(
        context: Context,
        profile: StudentProfileModel,
        slots: List<TimetableSlotModel>,
        subjectColors: Map<String, Long>,
        holidaysInSession: List<HolidayEntity>,
        darkTheme: Boolean = false
    ): File {
        val dir = File(context.cacheDir, "timetables").apply { mkdirs() }
        val suffix = if (darkTheme) "_Dark" else ""
        val safeName = "Bunkify_${profile.branchCode}_Sem${profile.semesterNumber}_${profile.sectionName}_${profile.labBatch}$suffix.pdf"
        val outFile = File(dir, safeName)

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create()
        val page = doc.startPage(pageInfo)
        drawTimetablePage(page.canvas, profile, slots, subjectColors, holidaysInSession, darkTheme)
        doc.finishPage(page)

        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generatePng(
        context: Context,
        profile: StudentProfileModel,
        slots: List<TimetableSlotModel>,
        subjectColors: Map<String, Long>,
        holidaysInSession: List<HolidayEntity>,
        darkTheme: Boolean = false
    ): File {
        val scale = 2.5f
        val bmp = Bitmap.createBitmap((PAGE_W * scale).toInt(), (PAGE_H * scale).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        drawTimetablePage(canvas, profile, slots, subjectColors, holidaysInSession, darkTheme)
        val dir = File(context.cacheDir, "timetables").apply { mkdirs() }
        val suffix = if (darkTheme) "_Dark" else ""
        val outFile = File(dir, "Bunkify_${profile.branchCode}_Sem${profile.semesterNumber}_${profile.sectionName}_${profile.labBatch}$suffix.png")
        FileOutputStream(outFile).use { bmp.compress(Bitmap.CompressFormat.PNG, 95, it) }
        bmp.recycle()
        return outFile
    }

    fun sharePng(context: Context, pngFile: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, pngFile.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Timetable PNG").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun renderPreviewBitmap(pdfFile: File): Bitmap? = runCatching {
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(pfd)
        val page = renderer.openPage(0)
        val scale = 2
        val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.WHITE)
        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        page.close()
        renderer.close()
        pfd.close()
        bmp
    }.getOrNull()

    fun sharePdf(context: Context, pdfFile: File) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, pdfFile.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share Personalized Timetable PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun printPdf(context: Context, pdfFile: File) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: android.os.Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled(); return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        val attrs = PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4.asLandscape())
            .build()
        printManager.print(pdfFile.name, adapter, attrs)
    }

    fun copyToUri(context: Context, pdfFile: File, targetUri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            FileInputStream(pdfFile).use { inp -> inp.copyTo(out) }
        } ?: error("Unable to open destination file.")
    }

    private fun drawTimetablePage(
        c: Canvas,
        profile: StudentProfileModel,
        slots: List<TimetableSlotModel>,
        subjectColors: Map<String, Long>,
        holidaysInSession: List<HolidayEntity>,
        darkTheme: Boolean = false
    ) {
        val margin = 20f
        val bgPaint = Paint().apply { color = if (darkTheme) Color.parseColor("#0B1120") else Color.WHITE }
        c.drawRect(0f, 0f, PAGE_W.toFloat(), PAGE_H.toFloat(), bgPaint)

        // Header Banner
        val hdrRect = RectF(margin, margin, PAGE_W - margin, margin + 54f)
        c.drawRoundRect(hdrRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A237E") })

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C7D2FE")
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val rightPaint = Paint(subPaint).apply { textAlign = Paint.Align.RIGHT }

        c.drawText("Bunkify  •  DTU Personalized Timetable", margin + 14f, margin + 22f, titlePaint)
        c.drawText(
            "Student: ${profile.fullName}${if (profile.rollNumber.isNotBlank()) " (${profile.rollNumber})" else ""}  |  ${profile.branchCode} • Sem ${profile.semesterNumber} • Sec ${profile.sectionName} • Batch ${profile.labBatch}",
            margin + 14f, margin + 40f, subPaint
        )
        c.drawText(
            "${profile.sessionName}",
            PAGE_W - margin - 14f, margin + 22f,
            Paint(titlePaint).apply { textSize = 11.5f; textAlign = Paint.Align.RIGHT; color = Color.parseColor("#FBBF24") }
        )
        c.drawText(
            "${CampusClock.formatShortDate(profile.sessionStartDate)} – ${CampusClock.formatShortDate(profile.sessionEndDate)} (Teaching Period)",
            PAGE_W - margin - 14f, margin + 40f, rightPaint
        )

        // Grid geometry
        val hasSat = slots.any { it.dayOfWeek == 6 }
        val dayCount = if (hasSat) 6 else 5
        val dayNames = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT").take(dayCount)

        val gridTop = margin + 62f
        val legendHeight = 104f
        val gridBottom = PAGE_H - margin - legendHeight
        val gridW = PAGE_W - margin * 2
        val dayColW = 44f
        val hourStart = 8
        val hourEnd = 18
        val periodCount = hourEnd - hourStart // 10 periods
        val colW = (gridW - dayColW) / periodCount
        val hdrH = 24f
        val rowH = (gridBottom - gridTop - hdrH) / dayCount

        val borderPaint = Paint().apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val periodHdrPaint = Paint().apply { color = Color.parseColor("#283593") }
        val hdrTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dayBgPaint = Paint().apply { color = if (darkTheme) Color.parseColor("#1E293B") else Color.parseColor("#EEF2F8") }
        val lunchBgPaint = Paint().apply { color = if (darkTheme) Color.parseColor("#131C31") else Color.parseColor("#F1F5F9") }

        // Draw Period Header
        c.drawRect(margin, gridTop, margin + dayColW, gridTop + hdrH, periodHdrPaint)
        c.drawText("DAY", margin + dayColW / 2f, gridTop + 15.5f, hdrTextPaint)
        for (p in 0 until periodCount) {
            val x = margin + dayColW + p * colW
            c.drawRect(x, gridTop, x + colW, gridTop + hdrH, periodHdrPaint)
            c.drawRect(x, gridTop, x + colW, gridTop + hdrH, borderPaint)
            val h1 = hourStart + p
            val label = String.format("%02d–%02d", h1, h1 + 1)
            c.drawText(label, x + colW / 2f, gridTop + 15.5f, hdrTextPaint)
        }

        // Draw Day Rows + Cells
        for (d in 0 until dayCount) {
            val y = gridTop + hdrH + d * rowH
            c.drawRect(margin, y, margin + dayColW, y + rowH, dayBgPaint)
            c.drawRect(margin, y, margin + dayColW, y + rowH, borderPaint)
            val dayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (darkTheme) Color.parseColor("#E2E8F0") else Color.parseColor("#1A237E")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            c.drawText(dayNames[d], margin + dayColW / 2f, y + rowH / 2f + 3f, dayTextPaint)

            // Draw empty grid cells & shade 13:00–14:00 as Lunch/Free
            for (p in 0 until periodCount) {
                val x = margin + dayColW + p * colW
                if (hourStart + p == 13) {
                    c.drawRect(x, y, x + colW, y + rowH, lunchBgPaint)
                    c.drawText(
                        "LUNCH",
                        x + colW / 2f,
                        y + rowH / 2f + 3f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = Color.parseColor("#94A3B8")
                            textSize = 6.5f
                            textAlign = Paint.Align.CENTER
                        }
                    )
                }
                c.drawRect(x, y, x + colW, y + rowH, borderPaint)
            }

            // Place slots for this day handling overlaps & merged multi-hour cells
            val daySlots = slots.filter { it.dayOfWeek == d + 1 }.sortedBy { it.startTime }
            val occupiedByHour = mutableMapOf<Int, MutableList<TimetableSlotModel>>()
            for (slot in daySlots) {
                val sHour = slot.startTime.substringBefore(":").toIntOrNull() ?: continue
                val eHour = slot.endTime.substringBefore(":").toIntOrNull() ?: (sHour + 1)
                for (h in sHour until eHour.coerceAtLeast(sHour + 1)) {
                    occupiedByHour.getOrPut(h) { mutableListOf() }.add(slot)
                }
            }

            // Group overlapping slots into horizontal bands
            val slotStackIndex = mutableMapOf<String, Pair<Int, Int>>() // slotId -> (idx, total)
            for (slot in daySlots) {
                val sHour = slot.startTime.substringBefore(":").toIntOrNull() ?: continue
                val eHour = slot.endTime.substringBefore(":").toIntOrNull() ?: (sHour + 1)
                var maxOverlap = 1
                for (h in sHour until eHour.coerceAtLeast(sHour + 1)) {
                    maxOverlap = maxOf(maxOverlap, occupiedByHour[h]?.size ?: 1)
                }
                val siblings = occupiedByHour[sHour].orEmpty()
                val idx = siblings.indexOf(slot).coerceAtLeast(0)
                slotStackIndex[slot.id] = idx to maxOverlap
            }

            for (slot in daySlots) {
                val sHour = slot.startTime.substringBefore(":").toFloatOrNull() ?: continue
                val eHour = slot.endTime.substringBefore(":").toFloatOrNull() ?: (sHour + 1f)
                val span = (eHour - sHour).coerceAtLeast(1f)
                val (idx, total) = slotStackIndex[slot.id] ?: (0 to 1)

                val x1 = margin + dayColW + (sHour - hourStart) * colW + 2f
                val x2 = x1 + span * colW - 4f
                val sliceH = (rowH - 4f) / total
                val y1 = y + 2f + idx * sliceH
                val y2 = y1 + sliceH - 2f
                val rect = RectF(x1, y1, x2, y2)

                val baseColor = (subjectColors[slot.subjectCode] ?: 0xFF3949ABL).toInt()
                val softBg = Color.argb(46, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = softBg }
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = baseColor
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                c.drawRoundRect(rect, 4f, 4f, fillPaint)
                c.drawRoundRect(rect, 4f, 4f, strokePaint)

                // Accent left bar
                c.drawRect(rect.left, rect.top + 2f, rect.left + 3f, rect.bottom - 2f, Paint().apply { color = baseColor })

                val textW = (rect.width() - 8f).toInt().coerceAtLeast(12)
                val lineText = buildString {
                    append("${slot.subjectCode} (${slot.lectureType.shortCode})")
                    slot.electiveGroup?.let { append(" [$it]") }
                    append("\n${slot.room}")
                    val fac = slot.facultyNames.firstOrNull()?.substringBefore(" (") ?: ""
                    if (total == 1 && fac.isNotBlank()) append("\n$fac")
                }
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (darkTheme) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
                    textSize = if (total >= 3) 5.6f else if (total == 2) 6.3f else 7.2f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                val layout = StaticLayout.Builder.obtain(lineText, 0, lineText.length, tp, textW)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setLineSpacing(0f, 1.05f)
                    .setMaxLines(4)
                    .build()
                c.save()
                val ty = rect.top + ((rect.height() - layout.height) / 2f).coerceAtLeast(1f)
                c.translate(rect.left + 5f, ty)
                layout.draw(c)
                c.restore()
            }
        }

        // Bottom Legend & Holiday Exceptions Section
        val legTop = gridBottom + 10f
        val legMidX = PAGE_W * 0.62f

        // Subject Legend Box
        val legBox = RectF(margin, legTop, legMidX - 6f, PAGE_H - margin - 14f)
        c.drawRoundRect(legBox, 6f, 6f, Paint().apply { color = Color.parseColor("#F8FAFC") })
        c.drawRoundRect(legBox, 6f, 6f, borderPaint)
        c.drawText(
            "SUBJECT LEGEND (${slots.map { it.subjectCode }.distinct().size} Enrolled)",
            legBox.left + 10f, legBox.top + 13f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A237E"); textSize = 7.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        val distinctSubjects = slots.distinctBy { it.subjectCode }.sortedBy { it.subjectCode }
        val cols = 2
        val perCol = ((distinctSubjects.size + cols - 1) / cols).coerceAtLeast(1)
        val itemW = (legBox.width() - 20f) / cols
        distinctSubjects.forEachIndexed { i, s ->
            val colIdx = i / perCol
            val rowIdx = i % perCol
            val ix = legBox.left + 10f + colIdx * itemW
            val iy = legBox.top + 25f + rowIdx * 11.5f
            if (iy < legBox.bottom - 4f) {
                val dotColor = (subjectColors[s.subjectCode] ?: 0xFF3949ABL).toInt()
                c.drawCircle(ix + 3f, iy - 2.5f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })
                val label = "${s.subjectCode}: ${s.subjectName.take(28)}${s.electiveGroup?.let { " [$it]" } ?: ""}"
                c.drawText(
                    label, ix + 9f, iy,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1E293B"); textSize = 6.7f }
                )
            }
        }

        // Holiday Exceptions Box
        val holBox = RectF(legMidX + 6f, legTop, PAGE_W - margin, PAGE_H - margin - 14f)
        c.drawRoundRect(holBox, 6f, 6f, Paint().apply { color = Color.parseColor("#FFFBEB") })
        c.drawRoundRect(holBox, 6f, 6f, Paint().apply { color = Color.parseColor("#D97706"); style = Paint.Style.STROKE; strokeWidth = 0.8f })
        c.drawText(
            "HOLIDAY EXCEPTIONS IN TEACHING PERIOD (${holidaysInSession.size})",
            holBox.left + 10f, holBox.top + 13f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#92400E"); textSize = 7.5f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
        )
        holidaysInSession.take(7).forEachIndexed { idx, h ->
            val hy = holBox.top + 26f + idx * 10.2f
            c.drawText(
                "• ${CampusClock.formatShortDate(h.date)} — ${h.title}",
                holBox.left + 10f, hy,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#78350F"); textSize = 6.8f }
            )
        }

        // Footer disclaimer
        c.drawText(
            "Generated offline by Bunkify (Bunk Smart. Stay on Track.)  •  Delhi Technological University  •  Even Semester 2026-27",
            PAGE_W / 2f, PAGE_H - 9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 6.5f
                textAlign = Paint.Align.CENTER
            }
        )
    }
}
