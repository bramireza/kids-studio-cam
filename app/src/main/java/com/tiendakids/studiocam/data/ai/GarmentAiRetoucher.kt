package com.tiendakids.studiocam.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.tiendakids.studiocam.BuildConfig
import com.tiendakids.studiocam.domain.ai.RetouchFailureReason
import com.tiendakids.studiocam.domain.ai.RetouchResponseClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

sealed interface GarmentRetouchResult {
    data class Success(val bitmap: Bitmap) : GarmentRetouchResult
    data class Failure(val reason: RetouchFailureReason) : GarmentRetouchResult
}

class GarmentAiRetoucher(
    private val endpointUrl: String = BuildConfig.AI_RETOUCH_URL,
) {
    suspend fun retouchStage(stageBitmap: Bitmap): GarmentRetouchResult = withContext(Dispatchers.IO) {
        val stream = ByteArrayOutputStream()
        stageBitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        val imageBase64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

        val payload = JSONObject().apply {
            put("imageBase64", imageBase64)
            put("width", stageBitmap.width)
            put("height", stageBitmap.height)
        }.toString()

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 45_000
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
                val errBody = runCatching {
                    connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                return@withContext GarmentRetouchResult.Failure(
                    RetouchResponseClassifier.classifyHttpError(code, errBody),
                )
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(body)
            val resultBase64 = json.optString("imageBase64", "").trim()
            if (resultBase64.isEmpty()) {
                return@withContext GarmentRetouchResult.Failure(RetouchFailureReason.UNAVAILABLE)
            }

            val decodedBytes = Base64.decode(resultBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                ?: return@withContext GarmentRetouchResult.Failure(RetouchFailureReason.UNAVAILABLE)
            GarmentRetouchResult.Success(bitmap)
        } catch (_: UnknownHostException) {
            GarmentRetouchResult.Failure(RetouchFailureReason.NO_INTERNET)
        } catch (_: ConnectException) {
            GarmentRetouchResult.Failure(RetouchFailureReason.NO_INTERNET)
        } catch (_: SocketTimeoutException) {
            GarmentRetouchResult.Failure(RetouchFailureReason.NO_INTERNET)
        } catch (_: Exception) {
            GarmentRetouchResult.Failure(RetouchFailureReason.UNAVAILABLE)
        } finally {
            connection?.disconnect()
        }
    }
}
