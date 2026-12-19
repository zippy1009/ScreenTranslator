package com.screentranslator.mlkit

import android.graphics.Bitmap
import android.graphics.Rect
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class TranslatedBlock(
    val boundingBox: Rect,
    val originalText: String,
    val translatedText: String
)

class OcrTranslatePipeline(
    sourceLang: String = TranslateLanguage.ENGLISH,
    targetLang: String = TranslateLanguage.KOREAN
) {
    private val recognizer: TextRecognizer = when (sourceLang) {
        TranslateLanguage.JAPANESE ->
            TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        TranslateLanguage.CHINESE ->
            TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        else ->
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val translator: Translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(targetLang)
            .build()
    )

    suspend fun ensureModelDownloaded() {
        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions).await()
    }

    suspend fun process(
        fullBitmap: Bitmap,
        cropRect: Rect? = null
    ): List<TranslatedBlock> = withContext(Dispatchers.Default) {
        val safeRect = cropRect?.let { rect ->
            Rect(
                rect.left.coerceIn(0, fullBitmap.width - 1),
                rect.top.coerceIn(0, fullBitmap.height - 1),
                rect.right.coerceIn(1, fullBitmap.width),
                rect.bottom.coerceIn(1, fullBitmap.height)
            )
        }

        val targetBitmap = if (safeRect != null && safeRect.width() > 0 && safeRect.height() > 0) {
            Bitmap.createBitmap(
                fullBitmap,
                safeRect.left,
                safeRect.top,
                safeRect.width(),
                safeRect.height()
            )
        } else {
            fullBitmap
        }

        try {
            val inputImage = InputImage.fromBitmap(targetBitmap, 0)
            val visionText = recognizer.process(inputImage).await()

            val offsetX = safeRect?.left ?: 0
            val offsetY = safeRect?.top ?: 0

            visionText.textBlocks.mapNotNull { block ->
                val box = block.boundingBox ?: return@mapNotNull null
                val rawText = block.text.replace("\n", " ").trim()
                if (rawText.isBlank()) return@mapNotNull null

                val translated = translator.translate(rawText).await()
                val absoluteBox = Rect(box).apply { offset(offsetX, offsetY) }
                TranslatedBlock(absoluteBox, rawText, translated)
            }
        } finally {
            if (targetBitmap !== fullBitmap) {
                targetBitmap.recycle()
            }
        }
    }

    fun close() {
        recognizer.close()
        translator.close()
    }
}
