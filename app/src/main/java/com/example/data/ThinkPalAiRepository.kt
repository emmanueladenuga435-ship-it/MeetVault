package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

private const val TAG = "ThinkPalAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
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
    "deadline exceeded",
)

data class ChatMessageUi(
    val id: String,
    val isUser: Boolean,
    val text: String
)

class ThinkPalAiRepository {

    private val systemPrompt = content {
        text(
            "You are ThinkPal AI, the built-in learning and session interaction companion inside Meetvault. " +
                "Help students, seminar attendees, and hosts summarize live meetings, organize structured notes, " +
                "study uploaded files, and prepare for assessments clearly and concisely."
        )
    }

    private fun createGeneralModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryChatModel by lazy {
        createGeneralModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createGeneralModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "quizTitle" to Schema.string(description = "Title of the generated quiz"),
            "topic" to Schema.string(description = "Core subject or session topic"),
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(description = "Clear multiple-choice question"),
                        "options" to Schema.array(
                            items = Schema.string(),
                            description = "Exactly 4 concise answer options"
                        ),
                        "correctIndex" to Schema.integer(description = "0-based index of the correct option (0..3)")
                    )
                ),
                description = "List of multiple choice questions"
            )
        )
    )

    private fun quizConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = quizSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = quizConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackQuizModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = quizConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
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
        primary: GenerativeModel = primaryChatModel,
        fallback: GenerativeModel = fallbackChatModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatTurn(
        history: List<ChatMessageUi>,
        userPrompt: String,
        contextSnippet: String = "",
        attachedBitmap: Bitmap? = null,
        onPartialText: (String) -> Unit
    ): String {
        val geminiHistory: List<Content> = history.takeLast(12).map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }
        val effectivePrompt = buildString {
            if (contextSnippet.isNotBlank()) {
                append("Session / Note Context:\n")
                append(contextSnippet.take(6000))
                append("\n\nUser Question:\n")
            }
            append(userPrompt)
        }

        return runWithFallback { model ->
            val accumulated = StringBuilder()
            if (attachedBitmap != null) {
                val multimodal = content {
                    image(attachedBitmap)
                    text(effectivePrompt)
                }
                model.generateContentStream(multimodal).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            } else {
                val chat = model.startChat(history = geminiHistory)
                chat.sendMessageStream(effectivePrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onPartialText(accumulated.toString())
                    }
                }
            }
            accumulated.toString()
        }
    }

    suspend fun streamStudyGuide(
        topicOrNotes: String,
        onPartialText: (String) -> Unit
    ): String {
        val prompt = """
            Create a clean, structured, exam-ready study guide for the following topic or session notes.
            Include:
            1. Executive Overview
            2. Key Concepts & Definitions
            3. Actionable Takeaways
            4. Quick Self-Check Prompts

            Source material:
            $topicOrNotes
        """.trimIndent()

        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun generateStructuredQuiz(
        topicOrSource: String,
        questionCount: Int = 5
    ): Pair<String, List<QuizQuestion>> {
        val count = questionCount.coerceIn(3, 10)
        val prompt = """
            Generate a $count-question multiple-choice assessment based on the following topic or notes.
            Each question must have 4 distinct options and a valid 0-based correctIndex (0, 1, 2, or 3).

            Source material:
            $topicOrSource
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryQuizModel,
            fallback = fallbackQuizModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("ThinkPal AI returned an empty quiz response.")
        }

        val root = JSONObject(jsonString)
        val title = root.optString("quizTitle", "ThinkPal AI Quiz").ifBlank { "ThinkPal AI Quiz" }
        val questionsArray = root.getJSONArray("questions")
        val questions = (0 until questionsArray.length()).map { idx ->
            val qObj = questionsArray.getJSONObject(idx)
            val optionsArray = qObj.getJSONArray("options")
            val options = (0 until optionsArray.length()).map { optIdx ->
                optionsArray.getString(optIdx)
            }
            val correctIdx = qObj.optLong("correctIndex", 0L).coerceIn(0L, (options.size - 1).coerceAtLeast(0).toLong())
            QuizQuestion(
                prompt = qObj.getString("prompt"),
                options = options,
                correctIndex = correctIdx
            )
        }
        return title to questions
    }
}
