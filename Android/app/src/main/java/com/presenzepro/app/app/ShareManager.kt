package com.presenzepro.app.app

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/**
 * Condivisione file tramite FileProvider e invio diretto dell'immagine tessera su WhatsApp.
 * L'app non ha il permesso INTERNET: la condivisione passa solo dall'app di messaggistica scelta.
 */
object ShareManager {
    val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    fun fileUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /** Scrive un file temporaneo nella cartella cache condivisibile e restituisce l'URI. */
    fun writeSharedFile(context: Context, fileName: String, bytes: ByteArray): Uri {
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(bytes) }
        return fileUri(context, file)
    }

    fun shareFile(
        context: Context,
        uri: Uri,
        mimeType: String,
        chooserTitle: String,
        text: String? = null
    ) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            if (!text.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, text)
            clipData = ClipData.newUri(context.contentResolver, "file", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun installedWhatsAppPackages(context: Context): List<String> =
        WHATSAPP_PACKAGES.filter { pkg ->
            try {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }

    /**
     * Condivide l'immagine tessera con didascalia preimpostata.
     * Se WhatsApp (o WhatsApp Business) è installato, apre direttamente l'app;
     * altrimenti restituisce false così la UI può mostrare il chooser generico.
     */
    fun shareImageToWhatsApp(
        context: Context,
        uri: Uri,
        caption: String,
        chooserTitle: String = "Invia tessera via WhatsApp"
    ): Boolean {
        val installed = installedWhatsAppPackages(context)
        if (installed.isEmpty()) return false
        val base = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = ClipData.newUri(context.contentResolver, "tessera", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (installed.size == 1) {
            return try {
                base.setPackage(installed[0])
                context.startActivity(base)
                true
            } catch (_: Exception) {
                false
            }
        }
        // Entrambe le versioni di WhatsApp installate: chooser limitato ai due pacchetti.
        val initial = installed.drop(1).map { pkg ->
            Intent(base).setPackage(pkg)
        }.toTypedArray()
        val chooser = Intent.createChooser(base.setPackage(installed[0]), chooserTitle).apply {
            putExtra(Intent.EXTRA_INITIAL_INTENTS, initial)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Salva la tessera nella galleria (Pictures/Presenze Pro) per condividerla manualmente. */
    fun saveImageToGallery(context: Context, bitmap: Bitmap, displayName: String): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$displayName.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Presenze Pro")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        return try {
            val uri = resolver.insert(collection, values) ?: return false
            val ok = resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } ?: false
            if (!ok) {
                resolver.delete(uri, null, null)
                return false
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
