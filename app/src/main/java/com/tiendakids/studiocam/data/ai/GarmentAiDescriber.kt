package com.tiendakids.studiocam.data.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import com.tiendakids.studiocam.BuildConfig
import com.tiendakids.studiocam.domain.ai.GarmentAiParser
import com.tiendakids.studiocam.domain.ai.GarmentAiResult
import com.tiendakids.studiocam.domain.model.PresetCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class GarmentAiDescriber(
    private val endpointUrl: String = BuildConfig.AI_DESCRIBE_URL,
) {
    suspend fun describe(
        garmentBitmap: Bitmap,
        category: PresetCategory,
    ): GarmentAiResult = withContext(Dispatchers.IO) {
        val imageBase64 = encodeCompactWhiteBackdropJpeg(garmentBitmap)
        val payload = JSONObject().apply {
            put("imageBase64", imageBase64)
            put("category", category.name)
        }.toString()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-Studio-App", "tienda-kids-studio")
                setRequestProperty("User-Agent", "TiendaKidsStudio/${BuildConfig.VERSION_NAME}")
            }

            connection.outputStream.use { out ->
                out.write(payload.toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext GarmentAiResult.Unavailable
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = GarmentAiParser.parseResponseJson(body)
                ?: return@withContext GarmentAiResult.Unavailable
            GarmentAiResult.Success(parsed)
        } catch (_: UnknownHostException) {
            GarmentAiResult.NoInternet
        } catch (_: ConnectException) {
            GarmentAiResult.NoInternet
        } catch (_: SocketTimeoutException) {
            GarmentAiResult.NoInternet
        } catch (_: Exception) {
            GarmentAiResult.Unavailable
        } finally {
            connection?.disconnect()
        }
    }

    private fun encodeCompactWhiteBackdropJpeg(source: Bitmap): String {
        val maxSide = 512
        val scale = minOf(
            1f,
            maxSide.toFloat() / maxOf(source.width, source.height).coerceAtLeast(1),
        )
        val targetW = (source.width * scale).toInt().coerceAtLeast(1)
        val targetH = (source.height * scale).toInt().coerceAtLeast(1)

        val flattened = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
        val canvas = Canvas(flattened)
        canvas.drawColor(Color.WHITE)
        val scaled = if (targetW == source.width && targetH == source.height) {
            source
        } else {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        }
        canvas.drawBitmap(scaled, 0f, 0f, null)
        if (scaled !== source) {
            scaled.recycle()
        }

        val stream = ByteArrayOutputStream()
        flattened.compress(Bitmap.CompressFormat.JPEG, 80, stream)
        flattened.recycle()
        return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
    }
}
