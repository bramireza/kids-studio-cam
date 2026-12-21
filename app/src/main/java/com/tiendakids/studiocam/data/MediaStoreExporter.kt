package com.tiendakids.studiocam.data

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.tiendakids.studiocam.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportRequest(
    val bitmap: Bitmap,
    val filePrefix: String = "tienda_kids",
    val jpegQuality: Int = 95,
)

class MediaStoreExporter(private val context: Context) {
    suspend fun saveToGallery(request: ExportRequest): Uri = withContext(Dispatchers.IO) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filename = "${request.filePrefix}_$timestamp.jpg"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/TiendaKidsStudio",
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Unable to create MediaStore image entry")

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                val written = request.bitmap.compress(
                    Bitmap.CompressFormat.JPEG,
                    request.jpegQuality.coerceIn(70, 100),
                    stream,
                )
                if (!written) {
                    throw IOException("Failed to encode JPEG image")
                }
            } ?: throw IOException("Unable to open output stream for $uri")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, ready, null, null)
            }
            uri
        } catch (ex: Exception) {
            resolver.delete(uri, null, null)
            throw ex
        }
    }

    fun buildShareIntent(imageUri: Uri, caption: String): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, imageUri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            clipData = ClipData.newRawUri("", imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, context.getString(R.string.share_chooser_title))
    }

    fun buildMultiShareIntent(imageUris: List<Uri>, caption: String): Intent {
        if (imageUris.size == 1) {
            return buildShareIntent(imageUris.first(), caption)
        }
        val uriList = ArrayList(imageUris)
        val clip = ClipData.newRawUri("", uriList.first()).apply {
            uriList.drop(1).forEach { uri -> addItem(ClipData.Item(uri)) }
        }
        val sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uriList)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, context.getString(R.string.share_folder_chooser_title))
    }
}
