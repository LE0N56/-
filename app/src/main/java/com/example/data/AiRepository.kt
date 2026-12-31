package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.NoteItem
import com.example.data.model.StudyFlashcard
import com.example.data.model.StudyQuizQuestion
import com.example.data.model.SuggestedNoteMeta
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

private const val TAG = "AiRepository"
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

enum class NoteAiAction(val instructionArabic: String) {
    SUMMARIZE("قدّم ملخصاً واضحاً وموجزاً لهذه الملاحظة في نقاط قصيرة مركزة باللغة العربية (أو بلغة الملاحظة الأصلية)."),
    POLISH("حسّن الصياغة العربية وأصلح الأخطاء الإملائية والنحوية واجعل النص أكثر وضوحاً وأناقة مع الحفاظ التام على المعنى والأفكار. أعد النص المحسّن مباشرة دون مقدمات."),
    EXPAND("طوّر هذه الفكرة ووسّعها بأفكار عملية وتفاصيل مفيدة ومنظمة بعناوين فرعية أو نقاط واضحة باللغة العربية."),
    TONE_FORMAL("أعد صياغة هذا النص بأسلوب رسمي واحترافي واضح ومباشر دون مقدمات."),
    TONE_CONCISE("اختصر هذا النص إلى صياغة مركزة جداً وسريعة القراءة تحتفظ بجوهر المعلومة فقط دون مقدمات."),
    TRANSLATE_EN("Translate the following note cleanly and naturally into English. Return only the translated text."),
    TRANSLATE_AR("ترجم الملاحظة التالية إلى اللغة العربية الفصحى السلسة والطبيعية. أعد الترجمة فقط دون مقدمات.")
}

class AiRepository {
    private val noteSystemInstruction = content {
        text(
            "أنت مساعد ذكي مدمج داخل تطبيق ملاحظات عربي راقٍ يُدعى «مداد». " +
                "إجاباتك دقيقة، واضحة، منظمة، ومباشرة دون حشو أو مقدمات طويلة. " +
                "احترم لغة المستخدم وأجب دائماً بالعربية السلسة إلا إذا طلب الترجمة إلى لغة أخرى."
        )
    }

    private fun createTextModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = noteSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTextModel by lazy {
        createTextModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTextModel by lazy {
        createTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val tasksSchema = Schema.obj(
        properties = mapOf(
            "tasks" to Schema.array(
                items = Schema.string(description = "A clear, concise actionable task in Arabic"),
                description = "List of extracted action items"
            )
        )
    )

    private fun createTasksModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = noteSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = tasksSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryTasksModel by lazy {
        createTasksModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackTasksModel by lazy {
        createTasksModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val metaSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short descriptive title (2 to 7 words) matching the note"),
            "tags" to Schema.array(
                items = Schema.string(description = "Short single-word or two-word tag without #"),
                description = "Up to 5 relevant tags"
            )
        )
    )

    private fun createMetaModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = noteSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = metaSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryMetaModel by lazy {
        createMetaModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackMetaModel by lazy {
        createMetaModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val flashcardsSchema = Schema.obj(
        properties = mapOf(
            "cards" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "front" to Schema.string(description = "Question, term, or prompt on the front of the flashcard in Arabic"),
                        "back" to Schema.string(description = "Clear, concise answer or definition on the back in Arabic")
                    )
                ),
                description = "List of 6 to 10 study flashcards covering the key concepts"
            )
        )
    )

    private fun createFlashcardsModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = noteSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = flashcardsSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryFlashcardsModel by lazy {
        createFlashcardsModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackFlashcardsModel by lazy {
        createFlashcardsModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val quizSchema = Schema.obj(
        properties = mapOf(
            "questions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "question" to Schema.string(description = "Clear multiple-choice question in Arabic"),
                        "options" to Schema.array(
                            items = Schema.string(description = "Answer choice text in Arabic"),
                            description = "Exactly 4 distinct answer choices"
                        ),
                        "correctIndex" to Schema.integer(description = "Zero-based index (0 to 3) of the correct option"),
                        "explanation" to Schema.string(description = "Brief explanation in Arabic of why the answer is correct")
                    )
                ),
                description = "List of 5 to 8 multiple-choice quiz questions"
            )
        )
    )

    private fun createQuizModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = noteSystemInstruction,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = quizSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryQuizModel by lazy {
        createQuizModel(PRIMARY_MODEL, ThinkingLevel.LOW)
    }

    private val fallbackQuizModel by lazy {
        createQuizModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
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
        primary: GenerativeModel = primaryTextModel,
        fallback: GenerativeModel = fallbackTextModel,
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

    suspend fun streamNoteAction(
        prompt: String,
        onChunk: (String) -> Unit
    ): String {
        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun extractActionItems(noteText: String): List<String> {
        val prompt = buildString {
            append("استخرج جميع المهام والخطوات العملية القابلة للتنفيذ من النص التالي. ")
            append("اجعل كل مهمة واضحة ومختصرة. إذا لم تكن هناك مهام صريحة، اقترح خطوات عملية منطقية:\n\n")
            append(noteText.take(16_000))
        }
        val jsonString = runWithFallback(
            primary = primaryTasksModel,
            fallback = fallbackTasksModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonString)
        val array = json.optJSONArray("tasks") ?: return emptyList()
        return (0 until array.length())
            .map { array.optString(it).trim() }
            .filter { it.isNotEmpty() }
            .take(30)
    }

    suspend fun suggestTitleAndTags(noteText: String): SuggestedNoteMeta {
        val prompt = buildString {
            append("اقترح عنواناً جذاباً وموجزاً (2 إلى 6 كلمات) و3 إلى 5 وسوم مناسبة للملاحظة التالية بدون رمز #:\n\n")
            append(noteText.take(12_000))
        }
        val jsonString = runWithFallback(
            primary = primaryMetaModel,
            fallback = fallbackMetaModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonString)
        val title = json.optString("title").trim().take(200)
        val tagsArray = json.optJSONArray("tags")
        val tags = if (tagsArray != null) {
            (0 until tagsArray.length())
                .map { tagsArray.optString(it).trim().removePrefix("#").take(32) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(5)
        } else {
            emptyList()
        }
        return SuggestedNoteMeta(title = title, tags = tags)
    }

    suspend fun generateFlashcards(documentText: String): List<StudyFlashcard> {
        val prompt = buildString {
            append("أنشئ من 6 إلى 10 بطاقات حفظ ومراجعة دراسية (سؤال أو مصطلح على الوجه الأمامي، وإجابة دقيقة ومختصرة على الوجه الخلفي) باللغة العربية اعتماداً على المحتوى التالي:\n\n")
            append(documentText.take(18_000))
        }
        val jsonString = runWithFallback(
            primary = primaryFlashcardsModel,
            fallback = fallbackFlashcardsModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        val json = JSONObject(jsonString)
        val arr = json.optJSONArray("cards") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val front = obj.optString("front").trim()
            val back = obj.optString("back").trim()
            if (front.isEmpty() || back.isEmpty()) null else StudyFlashcard(front = front, back = back)
        }.take(12)
    }

    suspend fun generateQuiz(documentText: String): List<StudyQuizQuestion> {
        val prompt = buildString {
            append("أنشئ اختباراً دراسياً من 5 إلى 8 أسئلة اختيار من متعدد باللغة العربية اعتماداً على المحتوى التالي. ")
            append("كل سؤال يجب أن يحتوي على 4 خيارات واضحة وفهرس الإجابة الصحيحة (من 0 إلى 3) وشرح موجز للإجابة:\n\n")
            append(documentText.take(18_000))
        }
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
        val json = JSONObject(jsonString)
        val arr = json.optJSONArray("questions") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            val question = obj.optString("question").trim()
            val optsArr = obj.optJSONArray("options") ?: return@mapNotNull null
            val options = (0 until optsArr.length())
                .map { optsArr.optString(it).trim() }
                .filter { it.isNotEmpty() }
            if (question.isEmpty() || options.size < 2) return@mapNotNull null
            val correctIdx = obj.optInt("correctIndex", 0).coerceIn(0, options.lastIndex)
            val explanation = obj.optString("explanation").trim()
            StudyQuizQuestion(
                question = question,
                options = options.take(4),
                correctIndex = correctIdx.coerceIn(0, options.take(4).lastIndex),
                explanation = explanation
            )
        }.take(10)
    }

    suspend fun streamAnalyzeImage(
        bitmap: Bitmap,
        instruction: String,
        onChunk: (String) -> Unit
    ): String {
        val scaledBitmap = scaleBitmapSafely(bitmap, maxSide = 1280)
        val multimodalPrompt = content {
            image(scaledBitmap)
            text(instruction)
        }
        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun streamAssistantReply(
        history: List<Content>,
        userMessage: String,
        notesContext: List<NoteItem>,
        onChunk: (String) -> Unit
    ): String {
        val activeNotes = notesContext.filter { !it.trashed }.take(25)
        val notesSummaryBlock = if (activeNotes.isEmpty()) {
            "المستخدم ليس لديه ملاحظات محفوظة بعد."
        } else {
            buildString {
                append("هذه خلاصة ملاحظات المستخدم الحالية للاستعانة بها عند الإجابة (لا تختلق معلومات غير موجودة فيها):\n")
                activeNotes.forEachIndexed { idx, note ->
                    val title = note.title.ifBlank { "بلا عنوان" }
                    val tags = if (note.tags.isNotEmpty()) " [الوسوم: ${note.tags.joinToString("، ")}]" else ""
                    val openTasks = note.checklist.filter { !it.checked }
                    val doneTasks = note.checklist.count { it.checked }
                    append("${idx + 1}. «$title»$tags")
                    if (note.archived) append(" (مؤرشفة)")
                    if (note.pinned) append(" (مثبتة)")
                    append(": ")
                    val excerpt = note.content.replace("\n", " ").trim().take(260)
                    if (excerpt.isNotEmpty()) append(excerpt)
                    if (note.checklist.isNotEmpty()) {
                        append(" | مهام منجزة: $doneTasks/${note.checklist.size}")
                        if (openTasks.isNotEmpty()) {
                            append("، المتبقي: ${openTasks.take(5).joinToString("؛ ") { it.text }}")
                        }
                    }
                    append('\n')
                }
            }
        }

        val enrichedMessage = if (history.isEmpty()) {
            "$notesSummaryBlock\n---\nسؤال المستخدم:\n$userMessage"
        } else {
            "$userMessage\n\n(مرجع محدث سريع لملاحظات المستخدم: ${activeNotes.size} ملاحظة نشطة)\n${notesSummaryBlock.take(3500)}"
        }

        return runWithFallback { model ->
            val chat = model.startChat(history = history)
            val accumulated = StringBuilder()
            chat.sendMessageStream(enrichedMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxSide: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxSide && height <= maxSide) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val newWidth: Int
        val newHeight: Int
        if (width >= height) {
            newWidth = maxSide
            newHeight = (maxSide / ratio).toInt().coerceAtLeast(1)
        } else {
            newHeight = maxSide
            newWidth = (maxSide * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }
}
