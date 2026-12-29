package com.zyvo.stylereply.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.zyvo.stylereply.data.db.MessagePair
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class OcrLine(val text: String, val centerRatio: Float)
data class OcrResult(val lines: List<OcrLine>, val rawText: String)

object OcrParser {

    suspend fun recognize(context: Context, uri: Uri): OcrResult {
        val bitmap: Bitmap = context.contentResolver.openInputStream(uri).use { stream ->
            requireNotNull(stream) { "Не удалось открыть изображение" }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, bounds)
            val maxDim = 2048
            val scale = maxOf(1, kotlin.math.ceil(maxOf(bounds.outWidth, bounds.outHeight) / maxDim.toFloat()).toInt())
            context.contentResolver.openInputStream(uri).use { s2 ->
                BitmapFactory.decodeStream(s2, null, BitmapFactory.Options().apply { inSampleSize = scale })
                    ?: throw IllegalArgumentException("Не удалось декодировать изображение")
            }
        }
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val text = suspendCancellableCoroutine<com.google.mlkit.vision.text.Text> { cont ->
            recognizer.process(image)
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        val w = bitmap.width.coerceAtLeast(1)
        val lines = mutableListOf<OcrLine>()
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val raw = line.text.trim()
                if (raw.isEmpty()) continue
                val box = line.boundingBox
                val center = if (box != null) (box.left + box.right) / 2f / w else 0.5f
                lines.add(OcrLine(raw, center))
            }
        }
        return OcrResult(lines, text.text.trim())
    }

    /**
     * Telegram bubbles: мои — справа, её — слева.
     * myOnRight=false меняет стороны (для инвертированной темы/скриншота).
     */
    fun extractPairs(result: OcrResult, myOnRight: Boolean = true): List<MessagePair> {
        val useful = result.lines.filter { line ->
            val t = line.text
            !Regex("^\\d{1,2}[:.]\\d{2}(\\s*[-–]\\s*\\d{1,2}[:.]\\d{2})?$").matches(t) &&
            !Regex("^[\\d\\s:.,]+$").matches(t) &&
            t.length >= 2
        }
        val out = mutableListOf<MessagePair>()
        var pendingHer: StringBuilder? = null
        var pendingMe: StringBuilder? = null

        for (line in useful) {
            val isRight = line.centerRatio > 0.58f
            val isLeft = line.centerRatio < 0.42f
            val isMine = if (myOnRight) isRight else isLeft
            val isHers = if (myOnRight) isLeft else isRight

            when {
                isHers -> {
                    pendingMe?.let { me -> pendingHer?.let { her -> emit(out, her, me) } }
                    pendingMe = null
                    if (pendingHer == null) pendingHer = StringBuilder(line.text)
                    else pendingHer.append(' ').append(line.text)
                }
                isMine -> {
                    if (pendingMe == null) pendingMe = StringBuilder(line.text)
                    else pendingMe.append(' ').append(line.text)
                }
                else -> {
                    // Центр экрана: дата/имя/заголовок — пропускаем, если короткое
                    if (line.text.length > 3 && pendingHer != null) {
                        pendingHer.append(' ').append(line.text)
                    }
                }
            }
        }
        pendingMe?.let { me -> pendingHer?.let { her -> emit(out, her, me) } }
        return out
    }

    private fun emit(out: MutableList<MessagePair>, her: StringBuilder, me: StringBuilder) {
        val h = her.toString().trim()
        val m = me.toString().trim()
        if (h.isNotEmpty() && m.isNotEmpty()) {
            out.add(MessagePair(herMessage = h, myReply = m, source = "ocr"))
        }
    }
}
