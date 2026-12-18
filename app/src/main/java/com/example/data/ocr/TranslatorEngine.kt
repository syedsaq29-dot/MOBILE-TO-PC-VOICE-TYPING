package com.example.data.ocr

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class TranslationLanguageOption(
    val code: String,
    val label: String
)

object TranslatorEngine {
    val supportedLanguages = listOf(
        TranslationLanguageOption(TranslateLanguage.ENGLISH, "English"),
        TranslationLanguageOption(TranslateLanguage.KANNADA, "Kannada"),
        TranslationLanguageOption(TranslateLanguage.HINDI, "Hindi"),
        TranslationLanguageOption(TranslateLanguage.URDU, "Urdu"),
        TranslationLanguageOption(TranslateLanguage.TAMIL, "Tamil"),
        TranslationLanguageOption(TranslateLanguage.TELUGU, "Telugu"),
        TranslationLanguageOption(TranslateLanguage.SPANISH, "Spanish"),
        TranslationLanguageOption(TranslateLanguage.FRENCH, "French"),
        TranslationLanguageOption(TranslateLanguage.GERMAN, "German"),
        TranslationLanguageOption(TranslateLanguage.ARABIC, "Arabic")
    )

    suspend fun translateText(
        text: String,
        sourceCode: String,
        targetCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (text.isBlank() || sourceCode == targetCode) {
            return@withContext Result.success(text)
        }
        runCatching {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(sourceCode)
                .setTargetLanguage(targetCode)
                .build()
            val translator = Translation.getClient(options)
            try {
                val conditions = DownloadConditions.Builder().build()
                translator.downloadModelIfNeeded(conditions).await()
                translator.translate(text).await()
            } finally {
                translator.close()
            }
        }
    }
}
