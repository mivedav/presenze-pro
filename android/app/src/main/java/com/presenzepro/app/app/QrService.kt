package com.presenzepro.app.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

/**
 * Generazione del QR (stesso payload dell'app iOS: codice tessera dell'iscritto)
 * e della tessera grafica condivisibile via WhatsApp.
 */
object QrService {
    private const val BRAND = 0xFF0F5C57.toInt()
    private const val BRAND_DARK = 0xFF0A383D.toInt()
    private const val ACCENT = 0xFF1FB8A3.toInt()
    private const val INK = 0xFF0F172A.toInt()
    private const val MUTED = 0xFF64748B.toInt()

    fun qrBitmap(content: String, size: Int = 720): Bitmap {
        val safeSize = size.coerceAtLeast(64)
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, safeSize, safeSize, hints)
        val width = matrix.width
        val height = matrix.height
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            val offset = y * width
            for (x in 0 until width) {
                pixels[offset + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
            }
        }
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, width, 0, 0, width, height)
        }
    }

    /**
     * Tessera grafica 1080x1350: intestazione con nome attività e sede, nome iscritto,
     * QR, codice tessera e istruzioni per la reception.
     */
    fun badgeBitmap(
        businessName: String,
        locationName: String?,
        memberName: String,
        cardCode: String
    ): Bitmap {
        val width = 1080
        val height = 1350
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        // Intestazione brand
        canvas.drawRect(0f, 0f, width.toFloat(), 230f, fillPaint(BRAND))
        canvas.drawRect(0f, 224f, width.toFloat(), 230f, fillPaint(ACCENT))

        val headerTitle = fitText(businessName.trim().ifEmpty { "Presenze Pro" }, 60f, 44f, 936f, bold = true)
        drawCentered(canvas, headerTitle, 105f, 60f, Color.WHITE, bold = true, maxWidth = 960f)
        if (!locationName.isNullOrBlank()) {
            drawCentered(
                canvas,
                fitText(locationName, 32f, 22f, 900f, bold = false),
                172f, 32f, 0xCCFFFFFF.toInt(), bold = false, maxWidth = 920f
            )
        }

        // Nome iscritto
        val name = fitText(memberName.trim().ifEmpty { "Iscritto" }, 56f, 34f, 940f, bold = true)
        drawCentered(canvas, name, 320f, 56f, INK, bold = true, maxWidth = 960f)

        // QR
        val qrSize = 520
        val qr = qrBitmap(cardCode, qrSize)
        val qrLeft = (width - qrSize) / 2f
        val qrTop = 385f
        canvas.drawRoundRect(qrLeft - 20f, qrTop - 20f, qrLeft + qrSize + 20f, qrTop + qrSize + 20f, 32f, 32f, fillPaint(0xFFF1F5F9.toInt()))
        canvas.drawBitmap(qr, qrLeft, qrTop, null)
        qr.recycle()

        // Codice tessera
        val codePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND
            textSize = 50f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText(cardCode, width / 2f, 1025f, codePaint)

        // Istruzioni
        val line1 = "Mostra il QR in reception"
        val line2 = "per registrare l'ingresso."
        drawCentered(canvas, line1, 1105f, 34f, MUTED, bold = false, maxWidth = 940f)
        drawCentered(canvas, line2, 1155f, 34f, MUTED, bold = false, maxWidth = 940f)

        // Footer
        canvas.drawRect(0f, height - 110f, width.toFloat(), height.toFloat(), fillPaint(BRAND_DARK))
        drawCentered(canvas, "Presenze Pro", height - 42f, 30f, Color.WHITE, bold = true, maxWidth = 900f)

        return bitmap
    }

    fun saveBadge(context: Context, bitmap: Bitmap, cardCode: String): Uri {
        val dir = File(context.cacheDir, "qr").apply { mkdirs() }
        val safe = cardCode.replace(Regex("[^A-Za-z0-9._-]"), "-").ifEmpty { "tessera" }
        val file = File(dir, "tessera-$safe.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun drawCentered(
        canvas: Canvas,
        text: String,
        baseline: Float,
        textSize: Float,
        color: Int,
        bold: Boolean,
        maxWidth: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = textSize
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val fitted = if (paint.measureText(text) > maxWidth) {
            var size = textSize
            while (size > 14f && paint.measureText(text) > maxWidth) {
                size -= 2f
                paint.textSize = size
            }
            text
        } else text
        canvas.drawText(fitted, canvas.width / 2f, baseline, paint)
    }

    private fun fitText(text: String, maxSize: Float, minSize: Float, maxWidth: Float, bold: Boolean): String {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = maxSize
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        if (paint.measureText(text) <= maxWidth) return text
        var size = maxSize
        while (size > minSize && paint.measureText(text) > maxWidth) {
            size -= 2f
            paint.textSize = size
        }
        if (paint.measureText(text) <= maxWidth) return text
        var cut = text
        while (cut.length > 1 && paint.measureText("$cut…") > maxWidth) {
            cut = cut.dropLast(1)
        }
        return "$cut…"
    }
}
