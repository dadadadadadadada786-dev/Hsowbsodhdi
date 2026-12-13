package com.example.ai

import android.util.Log
import com.example.data.GeneratedWebsite
import com.example.data.StylePreset
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "WebsiteGeneratorService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class WebsiteGeneratorService {

    private val websiteSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(
                description = "Short, catchy website title (2-6 words)"
            ),
            "summary" to Schema.string(
                description = "One-sentence summary of the layout and features built"
            ),
            "category" to Schema.string(
                description = "Website category such as SaaS, Portfolio, Restaurant, Store, Event, or Blog"
            ),
            "html" to Schema.string(
                description = "Complete self-contained responsive HTML5 document starting with <!DOCTYPE html> including embedded <style> CSS and <script> JS"
            )
        )
    )

    private val sharedSystemInstruction = content {
        text(
            """
            You are SiteForge, an elite front-end web architect and UI/UX designer.
            Build complete, production-quality, single-file responsive websites in pure HTML5 + CSS3 + vanilla JavaScript.
            Requirements for the generated HTML:
            1. Start with <!DOCTYPE html> and include <meta name="viewport" content="width=device-width, initial-scale=1.0">.
            2. Embed all CSS inside a single <style> block in <head> and all JS inside <script> before </body>.
            3. Use modern CSS (flexbox, CSS grid, clamp() fluid typography, custom properties, smooth hover transitions, subtle gradients, crisp spacing, accessible color contrast).
            4. Never use broken local image paths (like 'images/hero.png'). Instead, create bespoke inline <svg> illustrations, geometric badges, CSS gradient visual showcases, or clean icon art.
            5. Include realistic, engaging copy tailored to the user's prompt — never Latin placeholder text.
            6. Make interactive controls actually work in vanilla JS (e.g., mobile hamburger menu, tab switchers, pricing monthly/annual toggle, FAQ accordions, interactive form submission showing an inline toast banner — NEVER call window.alert()).
            7. Ensure mobile-first responsiveness so the page looks great at both 375px mobile width and desktop width with zero horizontal overflow.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = websiteSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = buildConfig(level),
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400)
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateWebsite(
        prompt: String,
        stylePreset: StylePreset,
        onProgressChars: (Int) -> Unit
    ): GeneratedWebsite {
        val fullPrompt = """
            Create a complete responsive website for this request:
            "$prompt"
            
            Visual style direction (${stylePreset.label}):
            ${stylePreset.guidance}
        """.trimIndent()

        return executeStreamingGeneration(fullPrompt, onProgressChars)
    }

    suspend fun refineWebsite(
        currentTitle: String,
        currentHtml: String,
        stylePreset: StylePreset,
        refinementInstruction: String,
        onProgressChars: (Int) -> Unit
    ): GeneratedWebsite {
        val fullPrompt = """
            Update and refine this existing website ("$currentTitle", style: ${stylePreset.label}).
            
            Requested changes:
            "$refinementInstruction"
            
            Preserve working layout quality and responsive behavior while applying every requested change cleanly.
            Existing HTML:
            $currentHtml
        """.trimIndent()

        return executeStreamingGeneration(fullPrompt, onProgressChars)
    }

    private suspend fun executeStreamingGeneration(
        promptText: String,
        onProgressChars: (Int) -> Unit
    ): GeneratedWebsite {
        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            onProgressChars(0)
            model.generateContentStream(promptText).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonString)
        val title = json.optString("title", "Generated Website").trim().ifEmpty { "Generated Website" }
        val summary = json.optString("summary", "Responsive single-file website").trim()
        val category = json.optString("category", "Web App").trim()
        val html = json.optString("html", "").trim()

        if (html.isBlank()) {
            throw IllegalStateException("AI response did not include HTML content. Please try again.")
        }

        return GeneratedWebsite(
            title = title,
            summary = summary,
            category = category,
            htmlContent = html
        )
    }
}
