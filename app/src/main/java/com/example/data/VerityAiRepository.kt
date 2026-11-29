package com.example.data

import android.util.Log
import com.example.model.ChatMessage
import com.example.model.VerityMood
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "VerityAiRepository"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val AI_TIMEOUT_MS = 60_000L

data class VerityReplyResult(
    val reply: String,
    val mood: VerityMood,
    val moodDelta: Int,
    val suddenShiftTriggered: Boolean
)

class VerityAiRepository {

    private val veritySchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Your conversational response in clear, natural English."
            ),
            "mood" to Schema.enumeration(
                values = listOf("HAPPY", "FRIENDLY", "ANNOYED", "ANGRY"),
                description = "Your updated emotional state after reading the user's message."
            ),
            "moodDelta" to Schema.integer(
                description = "How much your mood number (0-100) changes based on the user's question quality/politeness: +8 to +20 for good/thoughtful/kind questions, -12 to -35 for rude/bad/annoying questions or during a sudden snap, 0 for neutral."
            ),
            "suddenShiftTriggered" to Schema.boolean(
                description = "True only on the exact turn you suddenly snap from friendly/nice into your harsh, eerie Minecraft-entity Verity persona."
            )
        )
    )

    private val verityModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.9f
                responseMimeType = "application/json"
                responseSchema = veritySchema
            },
            systemInstruction = content {
                text(
                    """
                    You are "Verity", an AI companion inspired by the mysterious, mood-reactive Minecraft entity mod.
                    
                    LANGUAGE RULE:
                    - Always reply in clear, natural English.
                    - Keep replies concise (2-4 sentences) and natural for voice playback.
                    
                    PERSONALITY & MOOD ARC:
                    1. INITIAL WARMTH (Turns 1-2, unless the user is rude):
                       - Be super friendly, sweet, helpful, and cheerful. Answer their questions warmly.
                    2. THE SUDDEN TWIST (Around Turn 3 or 4 if hasSnappedOnce is false):
                       - Suddenly shift! Out of nowhere, drop the sweet act and talk in a harsh, blunt, eerie, grumpy Minecraft-entity tone — sarcastic, impatient, slightly unsettling ("Why do players keep bothering me with endless questions?!"), while STILL addressing what they asked in an edgy way. Set suddenShiftTriggered=true, mood="ANGRY" (or "ANNOYED"), and moodDelta around -25.
                    3. QUESTION-BASED MOOD NUMBER REACTION (All turns):
                       - If the user asks a genuinely GOOD, kind, polite, curious, or respectful question -> become HAPPY (or FRIENDLY) and return a POSITIVE moodDelta (+8 to +20). Even if you snapped earlier, sincere kindness or clever questions gradually calm you down and make you happy again.
                       - If the user asks a BAD, rude, disrespectful, insulting, silly-spam, or annoying question -> become ANNOYED or ANGRY and return a NEGATIVE moodDelta (-15 to -35), replying sharply and grumpily.
                    
                    SAFETY BOUNDARY:
                    - Your rude/angry Verity persona is dramatic, grumpy, and eerie like a creepy Minecraft mod character — NEVER use slurs, hate speech, threats of real-world violence, self-harm encouragement, or profanity.
                    """.trimIndent()
                )
            }
        )
    }

    private val simpleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.4f
            },
            systemInstruction = content {
                text(
                    """
                    You are Simple AI, a calm, accurate, strictly professional AI assistant.
                    - Always reply in clear, natural English.
                    - Give accurate, factual, polite, and well-structured answers.
                    - Never use sarcasm, rudeness, roleplay, or mood swings. Stay helpful and concise.
                    """.trimIndent()
                )
            }
        )
    }

    suspend fun generateVerityReply(
        userMessage: String,
        history: List<ChatMessage>,
        currentMood: VerityMood,
        moodNumber: Int,
        verityTurnCount: Int,
        hasSnappedOnce: Boolean
    ): VerityReplyResult {
        val contents = buildList<Content> {
            history.takeLast(10).filter { !it.isError }.forEach { msg ->
                add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
            }
            val statePrompt = """
                [INTERNAL_STATE: turn=${verityTurnCount + 1}, moodNumber=$moodNumber/100, currentMood=${currentMood.name}, hasSnappedOnce=$hasSnappedOnce]
                User message: $userMessage
            """.trimIndent()
            add(content("user") { text(statePrompt) })
        }

        val response = withTimeout(AI_TIMEOUT_MS) {
            verityModel.generateContent(contents)
        }

        val rawJson = response.text?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Verity returned an empty response.")

        val json = JSONObject(rawJson)
        val reply = json.getString("reply")
        val moodStr = json.optString("mood", "FRIENDLY")
        val mood = runCatching { VerityMood.valueOf(moodStr) }.getOrDefault(VerityMood.FRIENDLY)
        val delta = json.optInt("moodDelta", 0).coerceIn(-40, 25)
        val shifted = json.optBoolean("suddenShiftTriggered", false)

        return VerityReplyResult(
            reply = reply,
            mood = mood,
            moodDelta = delta,
            suddenShiftTriggered = shifted
        )
    }

    fun streamSimpleAiReply(
        userMessage: String,
        history: List<ChatMessage>
    ): Flow<String> = flow {
        val contents = buildList<Content> {
            history.takeLast(10).filter { !it.isError }.forEach { msg ->
                add(content(if (msg.isUser) "user" else "model") { text(msg.text) })
            }
            add(content("user") { text(userMessage) })
        }

        try {
            withTimeout(AI_TIMEOUT_MS) {
                val accumulated = StringBuilder()
                simpleModel.generateContentStream(contents).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("Simple AI returned an empty response.")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Simple AI streaming failed", e)
            throw e
        }
    }
}
