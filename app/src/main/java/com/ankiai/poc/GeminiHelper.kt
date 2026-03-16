package com.ankiai.poc

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * A question-answer pair representing one flashcard.
 */
data class CardPair(val front: String, val back: String) : java.io.Serializable

/**
 * Helper class for calling the Gemini API to generate and analyse flashcards.
 *
 * Replace YOUR_GEMINI_API_KEY with a real key from:
 *   https://aistudio.google.com/app/apikey
 *
 * All methods are suspend functions and must be called from a coroutine context.
 * They use Dispatchers.IO internally for the network call.
 */
class GeminiHelper {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    // ─────────────────────────────────────────────────────────────────────────
    // IMPORTANT: Replace with your real Gemini API key from:
    //            https://aistudio.google.com/app/apikey
    // ─────────────────────────────────────────────────────────────────────────
    private val API_KEY = BuildConfig.GEMINI_API_KEY
    private val MODEL = "gemini-2.5-flash"

    private val API_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent?key=$API_KEY"

    var lastError: String? = null

    /**
     * Calls the Gemini API to generate exactly 5 flashcard question-answer pairs
     * from the provided input text.
     *
     * @param inputText The source text/topic/URL description to generate cards from
     * @return A list of [CardPair] objects, or an empty list on failure
     */
    suspend fun generateCards(inputText: String): List<CardPair> = withContext(Dispatchers.IO) {
        lastError = null
        val prompt = buildPrompt(inputText)
        val responseText = callGeminiApi(prompt) ?: return@withContext emptyList<CardPair>()
        parseCardPairs(responseText)
    }

    /**
     * Calls the Gemini API to analyse a set of existing cards and return AI suggestions
     * in a structured JSON format covering: better wording, missing concepts, and duplicates.
     *
     * @param cards The list of existing cards to analyse
     * @return An [AiAnalysisResult] or null on failure
     */
    suspend fun analyseCards(cards: List<CardPair>): AiAnalysisResult? = withContext(Dispatchers.IO) {
        lastError = null
        if (cards.isEmpty()) return@withContext null

        val cardsSummary = cards.take(20).joinToString("\n") { "Q: ${it.front} | A: ${it.back}" }
        val prompt = """
            You are a flashcard quality analyzer. Review the following flashcards and provide suggestions in JSON format.
            Return ONLY a JSON object with this exact structure:
            {
              "betterWording": { "original": "...", "suggested": "..." },
              "missingConcept": { "title": "...", "description": "..." },
              "duplicate1": "...",
              "duplicate2": "..."
            }
            Flashcards:
            $cardsSummary
        """.trimIndent()

        val responseText = callGeminiApi(prompt, isAnalysis = true) ?: return@withContext null
        parseAnalysisResult(responseText)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Private helpers
    // ─────────────────────────────────────────────────────────────────────────

    private fun buildPrompt(inputText: String): String = """
        Generate exactly 5 flashcards from the text below. 
        Return a JSON array where each item has "front" (question) and "back" (answer).
        Keep items educational and concise.
        
        Text: $inputText
    """.trimIndent()

    private fun callGeminiApi(prompt: String, isAnalysis: Boolean = false): String? {
        return try {
            val requestObject = mapOf(
                "contents" to listOf(
                    mapOf(
                        "parts" to listOf(
                            mapOf("text" to prompt)
                        )
                    )
                ),
                "generationConfig" to mapOf(
                    "response_mime_type" to "application/json",
                    "temperature" to 0.7,
                    "maxOutputTokens" to 2048
                )
            )
            val requestBody = gson.toJson(requestObject)

            val request = Request.Builder()
                .url(API_URL)
                .post(requestBody.toRequestBody("application/json".toMediaType()))
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string()

            if (!response.isSuccessful) {
                val errorTitle = "API Error: ${response.code}"
                lastError = errorTitle
                android.util.Log.e("GeminiHelper", errorTitle)
                android.util.Log.e("GeminiHelper", "Full Error Body: $responseBody")
                
                // If we get a 400/404, the error body will tell us why (e.g. unsupported parameter)
                // Try to extract the message field from the error JSON
                try {
                   val errorJson = gson.fromJson(responseBody, Map::class.java)
                   val errorObj = errorJson["error"] as? Map<*, *>
                   val msg = errorObj?.get("message") as? String
                   if (msg != null) lastError = "$errorTitle: $msg"
                } catch (e: Exception) {}
                
                return null
            }

            if (responseBody == null) {
                lastError = "Empty response"
                return null
            }
            extractTextFromResponse(responseBody)
        } catch (e: Exception) {
            lastError = "Network Error: ${e.message}"
            e.printStackTrace()
            null
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun extractTextFromResponse(responseBody: String): String? {
        return try {
            val jsonResponse = gson.fromJson(responseBody, Map::class.java)
            val candidates = jsonResponse["candidates"] as? List<*>
            val content = (candidates?.firstOrNull() as? Map<*, *>)?.get("content") as? Map<*, *>
            val parts = content?.get("parts") as? List<*>
            (parts?.firstOrNull() as? Map<*, *>)?.get("text") as? String
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun parseCardPairs(rawText: String): List<CardPair> {
        return try {
            // More robust JSON array extraction
            val startIndex = rawText.indexOf("[")
            val endIndex = rawText.lastIndexOf("]")
            if (startIndex == -1 || endIndex == -1) {
                lastError = "Invalid JSON format"
                return emptyList()
            }
            val cleanText = rawText.substring(startIndex, endIndex + 1)
            gson.fromJson(cleanText, Array<CardPair>::class.java).toList()
        } catch (e: Exception) {
            lastError = "Parsing failed"
            e.printStackTrace()
            emptyList()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseAnalysisResult(rawText: String): AiAnalysisResult? {
        return try {
            val startIndex = rawText.indexOf("{")
            val endIndex = rawText.lastIndexOf("}")
            if (startIndex == -1 || endIndex == -1) return null
            
            val cleanText = rawText.substring(startIndex, endIndex + 1)
            val map = gson.fromJson(cleanText, Map::class.java)

            val betterWordingMap = map["betterWording"] as? Map<*, *>
            val missingConceptMap = map["missingConcept"] as? Map<*, *>

            AiAnalysisResult(
                originalText = betterWordingMap?.get("original") as? String ?: "",
                suggestedText = betterWordingMap?.get("suggested") as? String ?: "",
                missingConceptTitle = missingConceptMap?.get("title") as? String ?: "",
                missingConceptDescription = missingConceptMap?.get("description") as? String ?: "",
                duplicate1 = map["duplicate1"] as? String ?: "",
                duplicate2 = map["duplicate2"] as? String ?: ""
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}

/**
 * Holds the structured AI analysis result for an existing deck of cards.
 */
data class AiAnalysisResult(
    val originalText: String,
    val suggestedText: String,
    val missingConceptTitle: String,
    val missingConceptDescription: String,
    val duplicate1: String,
    val duplicate2: String
)
