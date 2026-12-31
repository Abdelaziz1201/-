package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.DriverApplication
import com.example.data.DriverApprovalStatus
import com.example.data.DriverDocType
import com.example.data.TaxiType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DriverDossierExporter {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    suspend fun saveDossierPdfToDownloads(
        context: Context,
        app: DriverApplication,
        docs: Map<DriverDocType, String>?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val pdfBytes = buildDossierPdfBytes(app, docs)
            val fileName = buildFileName(app, "pdf")
            saveBytesToDownloads(
                context = context,
                fileName = fileName,
                mimeType = "application/pdf",
                bytes = pdfBytes
            )
            Result.success(fileName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun shareDossierPdf(
        context: Context,
        app: DriverApplication,
        docs: Map<DriverDocType, String>?
    ): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val pdfBytes = buildDossierPdfBytes(app, docs)
            val fileName = buildFileName(app, "pdf")
            val dir = File(context.cacheDir, "driver_docs").apply { if (!exists()) mkdirs() }
            val outFile = File(dir, fileName)
            outFile.writeBytes(pdfBytes)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            Result.success(uri)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveDocImageToDownloads(
        context: Context,
        app: DriverApplication,
        docType: DriverDocType,
        base64: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext Result.failure(IllegalArgumentException("صورة الوثيقة غير صالحة"))
            }
            val safeTaxi = sanitizeSlug(
                app.taxiNumber.ifBlank { app.agrementNumber }.ifBlank { app.driverId.take(8) }
            )
            val fileName = "taxi_${safeTaxi}_${docType.key}_${timestampSuffix()}.jpg"
            saveBytesToDownloads(
                context = context,
                fileName = fileName,
                mimeType = "image/jpeg",
                bytes = bytes
            )
            Result.success(fileName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun saveBytesToDownloads(
        context: Context,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TaxiNador")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("تعذر إنشاء الملف في التنزيلات")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: throw IllegalStateException("تعذر الكتابة إلى التنزيلات")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            val dir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                "TaxiNador"
            ).apply { if (!exists()) mkdirs() }
            File(dir, fileName).writeBytes(bytes)
        }
    }

    private fun buildDossierPdfBytes(
        app: DriverApplication,
        docs: Map<DriverDocType, String>?
    ): ByteArray {
        val pdf = PdfDocument()
        try {
            val usableWidth = (PAGE_WIDTH - MARGIN * 2).toInt()
            val permitNo = app.taxiNumber.ifBlank { app.agrementNumber }.ifBlank { "—" }
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#7A0D25") }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E0E0E0")
                strokeWidth = 1f
            }
            val boxBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F7F5F6") }
            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 20f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FFE4EA")
                textSize = 12.5f
            }
            val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#7A0D25")
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val labelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#555555")
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1A1A1A")
                textSize = 12.5f
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#777777")
                textSize = 10f
            }

            // Page 1: Driver Profile & Archival Record
            var pageNum = 1
            val page1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create())
            val c1 = page1.canvas
            c1.drawColor(Color.WHITE)

            // Header banner
            c1.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 108f, headerPaint)
            var y = drawStaticText(
                canvas = c1,
                text = "طاكسي الناظور — ملف أرشيف السائق",
                paint = titlePaint,
                x = MARGIN,
                y = 22f,
                width = usableWidth
            )
            drawStaticText(
                canvas = c1,
                text = "${app.displayName.ifBlank { "سائق طاكسي" }} • ${TaxiType.safeValueOf(app.taxiType).labelAr} (مأذونية $permitNo)",
                paint = subHeaderPaint,
                x = MARGIN,
                y = y + 4f,
                width = usableWidth
            )

            y = 128f
            y = drawStaticText(
                canvas = c1,
                text = "البيانات الإدارية والمهنية",
                paint = sectionPaint,
                x = MARGIN,
                y = y,
                width = usableWidth
            )
            y += 8f

            val statusLabel = DriverApprovalStatus.safeValueOf(app.status).labelAr
            val exportDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
            val rows = buildList {
                add("الاسم الكامل" to app.displayName.ifBlank { "—" })
                add("الحالة الإدارية" to statusLabel)
                add("الصنف" to TaxiType.safeValueOf(app.taxiType).labelAr)
                add("رقم المأذونية" to permitNo)
                if (app.agrementNumber.isNotBlank() && app.agrementNumber != app.taxiNumber) {
                    add("مرجع إضافي" to app.agrementNumber)
                }
                add("نوع السيارة" to app.vehicleModel.ifBlank { "—" })
                add("منطقة العمل بالناظور" to app.preferredZone.ifBlank { "—" })
                add("رقم الهاتف" to app.phone.ifBlank { "—" })
                add("البريد الإلكتروني" to app.email.ifBlank { "—" })
                if (app.trustLicenseExpiry.isNotBlank()) add("انتهاء رخصة الثقة" to app.trustLicenseExpiry)
                if (app.insuranceExpiry.isNotBlank()) add("انتهاء التأمين" to app.insuranceExpiry)
                add("معرّف السائق" to app.driverId)
                add("ملاحظة الإدارة" to app.adminNote.ifBlank { "لا توجد ملاحظات" })
            }

            val cardTop = y
            val rowLayouts = rows.map { (k, v) ->
                val text = "$k:  $v"
                StaticLayout.Builder.obtain(text, 0, text.length, valuePaint, usableWidth - 24)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.ANYRTL_LTR)
                    .build()
            }
            val totalRowsHeight = rowLayouts.sumOf { it.height + 12 } + 16
            c1.drawRoundRect(
                RectF(MARGIN, cardTop, PAGE_WIDTH - MARGIN, cardTop + totalRowsHeight),
                12f,
                12f,
                boxBgPaint
            )

            var rowY = cardTop + 12f
            rowLayouts.forEachIndexed { idx, layout ->
                c1.save()
                c1.translate(MARGIN + 12f, rowY)
                layout.draw(c1)
                c1.restore()
                rowY += layout.height + 6f
                if (idx < rowLayouts.lastIndex) {
                    c1.drawLine(MARGIN + 12f, rowY, PAGE_WIDTH - MARGIN - 12f, rowY, dividerPaint)
                }
                rowY += 6f
            }

            y = cardTop + totalRowsHeight + 18f
            y = drawStaticText(
                canvas = c1,
                text = "جرد الوثائق المرفقة",
                paint = sectionPaint,
                x = MARGIN,
                y = y,
                width = usableWidth
            )
            y += 6f

            val docSummary = listOf(
                DriverDocType.TAXI_PHOTO to app.hasTaxiPhoto,
                DriverDocType.CIN_FRONT to app.hasCinFront,
                DriverDocType.CIN_BACK to app.hasCinBack,
                DriverDocType.TRUST_LICENSE to app.hasTrustLicense
            ).filter { (type, hasFlag) ->
                type == DriverDocType.TAXI_PHOTO || hasFlag || !docs?.get(type).isNullOrBlank()
            }.joinToString("   |   ") { (type, hasFlag) ->
                val loaded = !docs?.get(type).isNullOrBlank()
                val mark = if (loaded || hasFlag) "✓" else "✗"
                "${type.labelAr}: $mark"
            }
            drawStaticText(
                canvas = c1,
                text = docSummary,
                paint = labelPaint,
                x = MARGIN,
                y = y,
                width = usableWidth
            )

            drawStaticText(
                canvas = c1,
                text = "تم إنشاء الملف بواسطة طاكسي الناظور • $exportDate • صفحة 1",
                paint = footerPaint,
                x = MARGIN,
                y = PAGE_HEIGHT - 34f,
                width = usableWidth
            )
            pdf.finishPage(page1)

            // Subsequent Pages: one high-clarity page per attached document image
            DriverDocType.entries.forEach { docType ->
                val base64 = docs?.get(docType)
                if (!base64.isNullOrBlank()) {
                    val decodedBytes = Base64.decode(base64, Base64.DEFAULT)
                    val bitmap = decodeSampledBitmap(decodedBytes, maxDimensionPx = 1600)
                    if (bitmap != null) {
                        try {
                            pageNum += 1
                            val page = pdf.startPage(
                                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                            )
                            val canvas = page.canvas
                            canvas.drawColor(Color.WHITE)

                            canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 84f, headerPaint)
                            val hY = drawStaticText(
                                canvas = canvas,
                                text = docType.labelAr,
                                paint = titlePaint,
                                x = MARGIN,
                                y = 18f,
                                width = usableWidth
                            )
                            drawStaticText(
                                canvas = canvas,
                                text = "${app.displayName.ifBlank { "سائق" }} • رقم المأذونية: $permitNo",
                                paint = subHeaderPaint,
                                x = MARGIN,
                                y = hY + 4f,
                                width = usableWidth
                            )

                            val availLeft = MARGIN
                            val availTop = 104f
                            val availRight = PAGE_WIDTH - MARGIN
                            val availBottom = PAGE_HEIGHT - 54f
                            val destRect = fitBitmapRect(
                                bitmap.width,
                                bitmap.height,
                                availLeft,
                                availTop,
                                availRight - availLeft,
                                availBottom - availTop
                            )
                            canvas.drawBitmap(bitmap, null, destRect, null)

                            drawStaticText(
                                canvas = canvas,
                                text = "وثيقة: ${docType.labelAr} (${docType.labelFr}) • صفحة $pageNum",
                                paint = footerPaint,
                                x = MARGIN,
                                y = PAGE_HEIGHT - 34f,
                                width = usableWidth
                            )
                            pdf.finishPage(page)
                        } finally {
                            bitmap.recycle()
                        }
                    }
                }
            }

            val out = ByteArrayOutputStream()
            pdf.writeTo(out)
            return out.toByteArray()
        } finally {
            pdf.close()
        }
    }

    private fun drawStaticText(
        canvas: Canvas,
        text: String,
        paint: TextPaint,
        x: Float,
        y: Float,
        width: Int
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.ANYRTL_LTR)
            .build()
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
        return y + layout.height
    }

    private fun fitBitmapRect(
        bmpW: Int,
        bmpH: Int,
        left: Float,
        top: Float,
        boxW: Float,
        boxH: Float
    ): RectF {
        if (bmpW <= 0 || bmpH <= 0) return RectF(left, top, left + boxW, top + boxH)
        val scale = minOf(boxW / bmpW.toFloat(), boxH / bmpH.toFloat())
        val drawW = bmpW * scale
        val drawH = bmpH * scale
        val dx = left + (boxW - drawW) / 2f
        val dy = top + (boxH - drawH) / 2f
        return RectF(dx, dy, dx + drawW, dy + drawH)
    }

    private fun buildFileName(app: DriverApplication, ext: String): String {
        val safeTaxi = sanitizeSlug(
            app.taxiNumber.ifBlank { app.agrementNumber }.ifBlank { app.driverId.take(8) }
        )
        val safeName = sanitizeSlug(app.displayName.take(18).ifBlank { "driver" })
        return "dossier_taxi_${safeTaxi}_${safeName}_${timestampSuffix()}.$ext"
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDimensionPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val outW = bounds.outWidth
        val outH = bounds.outHeight
        if (outW <= 0 || outH <= 0) return null
        var inSampleSize = 1
        while ((outW / inSampleSize) > maxDimensionPx || (outH / inSampleSize) > maxDimensionPx) {
            inSampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun sanitizeSlug(raw: String): String {
        return raw.trim()
            .replace(Regex("[^a-zA-Z0-9\\u0600-\\u06FF_-]+"), "_")
            .trim('_')
            .ifBlank { "driver" }
    }

    private fun timestampSuffix(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
    }
}
