package com.arclife.app.ui.assistant

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.arclife.app.data.ai.AiException
import com.arclife.app.data.ai.AiSettings
import com.arclife.app.data.ai.AiSettingsRepository
import com.arclife.app.data.ai.AiQuotaException
import com.arclife.app.data.ai.AiServerMissingException
import com.arclife.app.data.ai.AiService
import com.arclife.app.data.ai.ArcReply
import com.arclife.app.data.ai.GroqClient
import com.arclife.app.data.ai.ServerAi
import com.arclife.app.data.ai.ToolCall
import com.arclife.app.domain.ArcToolAction
import com.arclife.app.domain.ArcTools
import com.arclife.app.domain.QueryKind
import com.arclife.app.data.backup.BackupManager
import com.arclife.app.data.branding.BrandingManager
import com.arclife.app.data.db.CalendarEventEntity
import com.arclife.app.data.db.ChatMessageEntity
import com.arclife.app.data.db.ReminderEntity
import com.arclife.app.data.db.TimetableBlockEntity
import com.arclife.app.data.prefs.AppearanceRepository
import com.arclife.app.data.repo.CardState
import com.arclife.app.data.repo.ChatRepository
import com.arclife.app.data.repo.PlannerRepository
import com.arclife.app.data.repo.ProfileRepository
import com.arclife.app.data.repo.ThemeRepository
import com.arclife.app.data.repo.TrackingRepository
import com.arclife.app.domain.AssistantContext
import com.arclife.app.domain.AssistantEngine
import com.arclife.app.domain.BrandingRules
import com.arclife.app.domain.ChatActionCodec
import com.arclife.app.domain.ChatIntent
import com.arclife.app.domain.ChatIntentParser
import com.arclife.app.domain.DayMask
import com.arclife.app.domain.DietPreference
import com.arclife.app.domain.FitnessExperience
import com.arclife.app.domain.Fuzzy
import com.arclife.app.domain.NutritionCalculator
import com.arclife.app.domain.QuickReplies
import com.arclife.app.domain.ReminderKind
import com.arclife.app.domain.ThemeCodec
import com.arclife.app.domain.ThemeGenerator
import com.arclife.app.domain.ThemeSpec
import com.arclife.app.domain.TimeParser
import com.arclife.app.domain.TimetableGenerator
import com.arclife.app.domain.WorkoutCalculator
import com.arclife.app.ui.common.ageYears
import com.arclife.app.ui.common.formatMinutes
import com.arclife.app.ui.common.guidance
import com.arclife.app.ui.common.waterTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/** A chat message as the screen shows it. */
data class ChatMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val createdAt: Long,
    val options: List<String>,
    val cardTitle: String?,
    val cardBody: String?,
    val cardState: CardState?,
    val action: ChatIntent?,
    val online: Boolean
) {
    val hasCard: Boolean get() = cardTitle != null
    val themeSpec: ThemeSpec? get() = (action as? ChatIntent.ThemePrompt)?.specText?.let { ThemeCodec.decode(it) }
}

/** Things the screen must do (open another screen, launch the export file picker). */
sealed class ChatNav {
    object Analytics : ChatNav()
    object Timetable : ChatNav()
    object Branding : ChatNav()
    object ThemeStudio : ChatNav()
    object AiSettings : ChatNav()
    object FoodScan : ChatNav()
    object Premium : ChatNav()
    data class Export(val fileName: String) : ChatNav()
}

private class UndoEntry(val label: String, val run: suspend () -> Unit)

/**
 * The coach: offline command engine first (intent parser → preview card → Apply), with
 * an optional online provider the user configures. Nothing is changed in the database
 * until the user taps Apply, and every change can be undone from the chat.
 */
class AssistantViewModel(
    private val profileRepo: ProfileRepository,
    private val tracking: TrackingRepository,
    private val planner: PlannerRepository,
    private val chat: ChatRepository,
    private val appearance: AppearanceRepository,
    private val themes: ThemeRepository,
    private val branding: BrandingManager,
    private val backup: BackupManager,
    private val aiSettingsRepo: AiSettingsRepository,
    private val server: ServerAi,
    private val aiService: AiService,
    private val groq: GroqClient,
    private val themeLookup: com.arclife.app.data.ai.ThemeLookupService
) : ViewModel() {
    /** A card ARC asked for: when the user taps Apply, the result goes back to ARC to confirm in its own words. */
    private class ToolBinding(
        val prior: List<Map<String, Any?>>,
        val calls: List<ToolCall>,
        val immediate: Map<String, String>,
        val callId: String,
        val context: String,
        val appName: String
    )

    private val toolBindings = HashMap<String, ToolBinding>()

    /** The reply ARC is "typing" (streaming-style reveal of the newest online message). */
    var revealingId by mutableStateOf<String?>(null)
        private set

    val messages: StateFlow<List<ChatMessage>> = chat.messages
        .map { list -> list.map { it.toUi() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val aiSettings: StateFlow<AiSettings?> = aiSettingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _nav = MutableSharedFlow<ChatNav>(extraBufferCapacity = 4)
    val nav: SharedFlow<ChatNav> = _nav

    var busy by mutableStateOf(false)
        private set

    /** Text put into the input box by "Edit" on a card. */
    var draft by mutableStateOf<String?>(null)
        private set

    private var pendingClarify: ChatIntent? = null
    private val undo = ArrayDeque<UndoEntry>()
    private var regenCount = 0

    init {
        viewModelScope.launch {
            if (chat.messages.first().isEmpty()) greet()
        }
    }

    val canUndo: Boolean get() = undo.isNotEmpty()

    fun consumeDraft() {
        draft = null
    }

    private suspend fun greet() {
        val name = appearance.current().branding.displayName
        chat.addAssistant(
            "Hi, I'm ARC, $name's coach. I can plan your day, log meals, water and workouts, set reminders, " +
                "change your theme and answer questions about the app. Tap a suggestion or just type.",
            ARC_START
        )
    }

    // ------------------------------------------------------------------ sending

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || busy) return
        if (trimmed == SEE_PREMIUM) {
            _nav.tryEmit(ChatNav.Premium)
            return
        }
        busy = true
        viewModelScope.launch {
            try {
                chat.addUser(trimmed)
                val pending = pendingClarify
                pendingClarify = null
                val intent = if (pending != null) ChatIntentParser.resolve(pending, trimmed) else ChatIntentParser.parse(trimmed)
                handle(intent, trimmed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                chat.addAssistant("Something went wrong (${e.javaClass.simpleName}). Nothing was changed.", QuickReplies.DEFAULT)
            } finally {
                busy = false
            }
        }
    }

    private suspend fun handle(intent: ChatIntent, userText: String) {
        when (intent) {
            is ChatIntent.Clarify -> {
                pendingClarify = intent.pending
                chat.addAssistant(intent.question, intent.options)
            }
            is ChatIntent.Ask -> answer(intent.text)
            ChatIntent.Help -> chat.addAssistant(
                "Here's what I can do:\n" +
                    "• Timetable: \"make a timetable for a student: gym 6am, college 9 to 4, study 7 to 9, sleep 11pm\", " +
                    "\"move gym to 7am on Monday\", \"remove gym on Friday\", \"clear Sunday\", \"cancel 12 March\"\n" +
                    "• Logging: \"log 500 ml water\", \"I ran for 30 minutes\", \"add 2 eggs for breakfast\"\n" +
                    "• Planner: \"remind me to stretch at 6pm every day\", \"add exam on 12 March at 9am\", \"add a habit: read 10 pages\"\n" +
                    "• App: \"show progress\", \"export my data\", \"Captain America theme, more glow\", \"rename the app to Fit Hub\", " +
                    "\"use this image as my logo\", \"make the text bigger\", \"undo last action\"\n" +
                    "• Or ask about water, food, meal ideas, workouts, sleep, BMI and weight.",
                QuickReplies.DEFAULT
            )
            ChatIntent.Undo -> undoLast()
            ChatIntent.ShowProgress -> {
                answer("how am I doing today")
                _nav.tryEmit(ChatNav.Analytics)
            }
            ChatIntent.ShowTimetable -> showTimetable()
            ChatIntent.SetLogo -> {
                chat.addAssistant("Pick a picture from your gallery on the App name & logo screen and crop it. Opening it now.", listOf("Rename the app", "Change my theme"))
                _nav.tryEmit(ChatNav.Branding)
            }
            is ChatIntent.TextSize -> {
                val before = appearance.current().text
                val after = before.copy(scale = before.scale + intent.delta).normalized()
                appearance.setText(after)
                pushUndo("text size") { appearance.setText(before) }
                chat.addAssistant("Text is now ${(after.scale * 100).toInt()}% of normal size.", listOf("Bigger text", "Smaller text", "Undo last action", "Open Text & fonts"))
            }
            is ChatIntent.ThemePrompt -> previewTheme(intent.prompt, variant = 0)
            is ChatIntent.MealNotFound -> {
                val hits = Fuzzy.words(intent.query).filter { it.length >= 3 }.flatMap { com.arclife.app.domain.FoodCatalog.search(it) }.distinct().take(6)
                if (hits.isEmpty()) chat.addAssistant(
                    "I don't have \"${intent.query}\" in my food list. You can add it with its calories on the Food screen, or tell me something similar.",
                    listOf("Rice", "Chicken", "Oats", "Salad")
                ) else {
                    pendingClarify = intent
                    chat.addAssistant("I couldn't find \"${intent.query}\" exactly. Did you mean one of these?", hits.map { it.name })
                }
            }
            else -> card(intent, userText)
        }
    }

    // ------------------------------------------------------------------ questions (offline first, online optional)

    private suspend fun answer(text: String) {
        val ctx = buildContext()
        if (ctx == null) {
            chat.addAssistant("Please set up your profile first.", emptyList())
            return
        }
        val reply = AssistantEngine.reply(text, ctx)
        val arcReady = server.available || groq.apiKey() != null
        // Known topics are answered on the phone (instant, free, offline); open questions go to ARC.
        if (reply.topic != AssistantEngine.Topic.UNKNOWN || !arcReady) {
            chat.addAssistant(reply.text, reply.suggestions.ifEmpty { QuickReplies.DEFAULT })
            if (reply.topic == AssistantEngine.Topic.UNKNOWN && !arcReady) {
                chat.addAssistant("Sign in (Settings > Account) so ARC can answer open questions and plan with you.", listOf("Help"))
            }
            return
        }
        arcTurn(text, ctx, reply.text, reply.suggestions)
    }

    // ------------------------------------------------------------------ ARC (server AI with app tools)

    /** Last 10 chat messages (text only) in OpenAI format, ending with the user's new message. */
    private suspend fun arcHistory(): List<Map<String, Any?>> =
        chat.messages.first().filter { it.cardTitle == null && it.text.isNotBlank() }.takeLast(ARC_HISTORY + 1)
            .dropWhile { !it.fromUser }
            .map { mapOf<String, Any?>("role" to if (it.fromUser) "user" else "assistant", "content" to it.text.take(3500)) }

    /** What ARC may know: the app name, the date and, only with consent, today's summary and goals. Never cycle data. */
    private fun arcContext(c: AssistantContext, share: Boolean, appName: String): String = buildString {
        val now = java.time.LocalDateTime.now()
        append("App name: ").append(appName).append(". Now: ").append(now.dayOfWeek.name.lowercase()).append(' ')
            .append(now.toLocalDate()).append(' ').append(formatMinutes(now.hour * 60 + now.minute)).append('.')
        if (share) {
            append("\nToday (shared with consent): water ${c.waterMl}/${c.waterTargetMl} ml; food about ${c.kcalEaten} kcal")
            c.kcalGuide?.let { append(" of a $it kcal guide") }
            append("; protein ${"%.0f".format(c.proteinG)} g")
            c.proteinGuideG?.let { append(" of $it g") }
            append("; workouts ${c.workoutMinToday} min today, ${c.workoutMinWeek} min this week")
            c.lastSleepMin?.let { append("; last sleep ${it / 60}h ${it % 60}m") }
            append("; habits ${c.habitsDone}/${c.habitsTotal}")
            c.nextBlock?.let { append("; next in timetable: $it") }
            append('.')
            val goals = buildList {
                val t = c.targetKg
                val w = c.weightKg
                if (t != null && w != null) add("weight ${"%.1f".format(w)} kg, target ${"%.1f".format(t)} kg")
                add("water ${c.waterTargetMl} ml/day")
                c.kcalGuide?.let { add("about $it kcal/day") }
            }
            append("\nGoals: ").append(goals.joinToString("; ")).append('.')
            val age = c.ageYears
            if (age != null && age < 18) append("\nThe user is under 18: no calorie or weight-loss targets.")
            if (c.pregnantOrBreastfeeding) append("\nPregnant or breastfeeding: no calorie restriction advice.")
        } else {
            append("\nThe user has not shared today's data (Settings > ARC AI > Share today's summary).")
        }
    }

    private suspend fun arcTurn(text: String, ctx: AssistantContext, offline: String, offlineChips: List<String>) {
        val ai = aiSettingsRepo.current()
        val appName = appearance.current().branding.displayName
        try {
            if (groq.apiKey() != null) {
                // Developer test key: plain chat straight to Groq (no app tools).
                val history = arcHistory().dropLast(1).map { (it["role"] == "user") to (it["content"] as? String).orEmpty() }
                val answer = aiService.chat(systemPrompt(ctx, ai.shareSummary), history, text)
                reveal(chat.addAssistant(answer, ARC_CHIPS, online = true).id)
                return
            }
            val history = arcHistory()
            val context = arcContext(ctx, ai.shareSummary, appName)
            val r = server.chat(history, context, appName, tools = true)
            handleArcReply(r, history, context, appName)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiServerMissingException) {
            // Cloud Functions not deployed yet: answer quietly from the offline engine.
            chat.addAssistant(offline, offlineChips.ifEmpty { QuickReplies.DEFAULT })
        } catch (e: AiQuotaException) {
            chat.addAssistant("${e.message}\n\nHere's my quick offline answer:\n\n$offline", listOf(SEE_PREMIUM) + offlineChips.ifEmpty { QuickReplies.DEFAULT }.take(3))
        } catch (e: AiException) {
            chat.addAssistant("${e.message} Here's my offline answer instead:\n\n$offline", offlineChips.ifEmpty { QuickReplies.DEFAULT })
        }
    }

    private fun toolMessage(id: String, name: String, content: String): Map<String, Any?> =
        mapOf("role" to "tool", "tool_call_id" to id, "name" to name, "content" to content.take(3500))

    private fun assistantToolMessage(content: String, calls: List<ToolCall>): Map<String, Any?> = mapOf(
        "role" to "assistant",
        "content" to content.ifBlank { null },
        "tool_calls" to calls.map { c ->
            mapOf("id" to c.id, "type" to "function", "function" to mapOf("name" to c.name, "arguments" to c.arguments))
        }
    )

    private suspend fun latestPendingCard(): String? =
        chat.messages.first().lastOrNull { it.cardState == CardState.PENDING.name }?.id

    private suspend fun handleArcReply(r: ArcReply, history: List<Map<String, Any?>>, context: String, appName: String) {
        if (r.toolCalls.isEmpty()) {
            reveal(chat.addAssistant(r.content.ifBlank { "I'm here. What would you like to do?" }, ARC_CHIPS, online = true).id)
            return
        }
        val calls = r.toolCalls.take(4)
        val assistantMsg = assistantToolMessage(r.content, calls)
        if (r.content.isNotBlank()) reveal(chat.addAssistant(r.content, emptyList(), online = true).id)
        val immediate = LinkedHashMap<String, String>()
        var cardFor: ToolCall? = null
        var cardId: String? = null
        for (call in calls) {
            when (val a = ArcTools.map(call.name, call.arguments)) {
                is ArcToolAction.Query -> immediate[call.id] = queryResult(a)
                is ArcToolAction.Open -> {
                    _nav.tryEmit(ChatNav.FoodScan)
                    immediate[call.id] = "Opened the food screen; the user can tap Scan to photograph the meal."
                }
                is ArcToolAction.Invalid -> immediate[call.id] = "Error: ${a.reason}"
                is ArcToolAction.Card -> {
                    if (cardFor != null) {
                        immediate[call.id] = "Not done yet: only one change is shown at a time. Offer it again after the user decides."
                    } else {
                        val before = latestPendingCard()
                        handle(a.intent, "")
                        val after = latestPendingCard()
                        if (after != null && after != before) {
                            cardFor = call
                            cardId = after
                        } else {
                            immediate[call.id] = "The app could not prepare this change (see the chat). Ask the user for the missing details."
                        }
                    }
                }
            }
        }
        val pendingCall = cardFor
        val pendingId = cardId
        if (pendingCall != null && pendingId != null) {
            toolBindings[pendingId] = ToolBinding(history + assistantMsg, calls, immediate, pendingCall.id, context, appName)
            return
        }
        // Only read-only calls: send the results straight back so ARC answers in its own words.
        val messages = history + assistantMsg + calls.map { c -> toolMessage(c.id, c.name, immediate[c.id] ?: "Done.") }
        arcFollowUp(messages, context, appName, fallback = immediate.values.joinToString("\n"))
    }

    /** Sends tool results to ARC (free: tool follow-ups don't count against the quota). */
    private suspend fun arcFollowUp(
        messages: List<Map<String, Any?>>,
        context: String,
        appName: String,
        fallback: String,
        chips: List<String> = ARC_CHIPS
    ): Boolean {
        return try {
            val r = server.chat(messages.takeLast(24), context, appName, tools = false)
            reveal(chat.addAssistant(r.content.ifBlank { fallback }, chips, online = true).id)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (fallback.isNotBlank()) chat.addAssistant(fallback, chips)
            false
        }
    }

    private suspend fun queryResult(q: ArcToolAction.Query): String {
        if (!aiSettingsRepo.current().shareSummary) {
            return "The user hasn't allowed sharing their data. Ask them to turn on 'Share today's summary' in Settings > ARC AI."
        }
        val c = buildContext() ?: return "No profile yet."
        return when (q.kind) {
            QueryKind.TODAY -> arcContext(c, share = true, appName = appearance.current().branding.displayName)
            QueryKind.PROGRESS -> {
                val today = LocalDate.now().toEpochDay()
                val from = today - (q.days - 1)
                val water = tracking.waterRange(from, today).first().groupBy { it.epochDay }.mapValues { e -> e.value.sumOf { it.amountMl } }
                val food = tracking.foodRange(from, today).first().groupBy { it.epochDay }.mapValues { e -> e.value.sumOf { it.kcal } }
                val workouts = tracking.workoutRange(from, today).first()
                val sleep = tracking.sleepRange(from, today).first()
                val avgSleep = if (sleep.isEmpty()) 0 else sleep.sumOf { it.durationMin } / sleep.size
                buildString {
                    append("Last ${q.days} days: ")
                    append("water logged on ${water.size} days, average ${if (water.isEmpty()) 0 else water.values.sum() / water.size} ml; ")
                    append("food logged on ${food.size} days, average ${if (food.isEmpty()) 0 else food.values.sum() / food.size} kcal; ")
                    append("${workouts.size} workouts, ${workouts.sumOf { it.durationMin }} min total; ")
                    append(if (sleep.isEmpty()) "no sleep logged." else "average sleep ${avgSleep / 60} h ${avgSleep % 60} m.")
                }
            }
        }
    }

    /** Streaming-style text: the screen types the newest ARC reply out word by word. */
    private fun reveal(id: String) {
        revealingId = id
    }

    fun revealDone(id: String) {
        if (revealingId == id) revealingId = null
    }

    /** What is sent to the user's provider: the app description and, only with consent, a plain daily summary. No cycle data, ever. */
    private fun systemPrompt(c: AssistantContext, shareSummary: Boolean): String = buildString {
        append("You are a friendly wellness coach inside a personal tracker app. Give short, practical, general wellness guidance. ")
        append("You are not a doctor: for medical questions, symptoms or extreme dieting, tell the user to see a professional. ")
        append("Never give calorie or weight-loss targets to under-18s or during pregnancy or breastfeeding.")
        if (shareSummary) {
            append("\nToday's summary (user consented to share): water ${c.waterMl}/${c.waterTargetMl} ml; food about ${c.kcalEaten} kcal")
            c.kcalGuide?.let { append(" of a ${it} kcal guide") }
            append("; workouts ${c.workoutMinToday} min today, ${c.workoutMinWeek} min this week")
            c.lastSleepMin?.let { append("; last sleep ${it / 60}h ${it % 60}m") }
            append("; habits ${c.habitsDone}/${c.habitsTotal}.")
        }
    }

    // ------------------------------------------------------------------ preview cards

    private suspend fun card(intent: ChatIntent, userText: String) {
        val (title, body) = describe(intent) ?: run {
            chat.addAssistant("I'm not sure how to do that yet.", QuickReplies.DEFAULT)
            return
        }
        chat.cancelPending()
        chat.addAssistant(
            "Here's a preview. Nothing changes until you tap Apply.",
            emptyList(), cardTitle = title, cardBody = body, cardPayload = ChatActionCodec.encode(intent)
        )
    }

    private suspend fun describe(i: ChatIntent): Pair<String, String>? = when (i) {
        is ChatIntent.CreateTimetable -> {
            val days = i.plan.blocks.map { it.day }.distinct().sortedBy { it.value }
            val existing = planner.timetable.first().count { b -> days.any { it.value == b.dayOfWeek } }
            "Weekly timetable" to buildString {
                append(TimetableGenerator.summary(i.plan))
                if (i.plan.unplaced.isNotEmpty()) append("\n\nNo time given for: ${i.plan.unplaced.joinToString(", ")} (add times and try again).")
                i.plan.assumptions.forEach { append("\n• ").append(it) }
                if (existing > 0) append("\n\nApplying replaces your $existing existing block(s) on ${days.joinToString(", ") { DayMask.shortName(it) }}.")
            }
        }
        is ChatIntent.ChangeBlock -> {
            val matches = findBlocks(i.activity, i.days)
            if (matches.isEmpty()) {
                chat.addAssistant("I couldn't find \"${i.activity}\" in your timetable${if (i.days.isNotEmpty()) " on those days" else ""}.", listOf("Show my timetable", "Make me a timetable"))
                null
            } else "Change ${matches.first().title}" to buildString {
                append("${matches.size} block(s) on ${matches.map { DayOfWeek.of(it.dayOfWeek) }.distinct().sortedBy { it.value }.joinToString(", ") { DayMask.shortName(it) }}")
                val s = i.startMinutes
                if (s != null) {
                    val e = i.endMinutes ?: (s + (matches.first().endMinutes - matches.first().startMinutes))
                    append("\nNew time: ${TimeParser.format(s)}–${TimeParser.format(e.coerceAtMost(1440))}")
                }
            }
        }
        is ChatIntent.RemoveBlocks -> {
            val matches = findBlocks(i.activity, i.days)
            if (matches.isEmpty()) {
                chat.addAssistant("There's nothing matching that in your timetable.", listOf("Show my timetable"))
                null
            } else "Remove ${i.activity ?: "all blocks"}" to "Removes ${matches.size} block(s):\n" +
                matches.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes })).joinToString("\n") { "• ${DayMask.shortName(DayOfWeek.of(it.dayOfWeek))} ${TimeParser.format(it.startMinutes)} ${it.title}" }
        }
        is ChatIntent.CancelDate -> {
            val d = i.date.toEpochDay()
            val events = planner.events(d, d).first()
            "Cancel ${i.date}" to buildString {
                append("Marks ${i.date} (${DayMask.shortName(i.date.dayOfWeek)}) as cancelled with an all-day note.")
                if (events.isNotEmpty()) append("\nRemoves ${events.size} event(s): ${events.joinToString(", ") { it.title }}.")
                append("\nYour weekly timetable itself isn't changed.")
            }
        }
        is ChatIntent.AddMeal -> {
            val total = NutritionCalculator.scale(i.food.per, i.servings)
            "Log ${i.food.name}" to "${i.meal.label} on ${i.day}: ${i.servings} × ${i.food.serving}\nAbout ${total.kcal} kcal, ${"%.0f".format(total.proteinG)} g protein (estimates)."
        }
        is ChatIntent.AddWater -> "Log ${i.ml} ml water" to "Added to ${i.day}."
        is ChatIntent.AddWorkout -> {
            val w = profileRepo.getProfile()?.currentWeightKg?.toDouble()
            val kcal = if (w != null && w > 0) WorkoutCalculator.estimateKcal(i.type, i.intensity, i.minutes, w) else 0
            "Log ${i.type.label}" to "${i.minutes} min, ${i.intensity.label.lowercase()} on ${i.day}." + (if (kcal > 0) "\nAbout $kcal kcal burned (estimate)." else "")
        }
        is ChatIntent.AddReminder -> "Reminder: ${i.title}" to "At ${TimeParser.format(i.timeMinutes)} on ${if (i.days.isEmpty() || i.days.size == 7) "every day" else i.days.sortedBy { it.value }.joinToString(", ") { DayMask.shortName(it) }}."
        is ChatIntent.AddIntervalReminder -> "Reminder: ${i.title}" to
            "Every ${i.everyMinutes} min from ${TimeParser.format(i.startMinutes)} to ${TimeParser.format(i.endMinutes)}, every day."
        is ChatIntent.AddEvent -> "Event: ${i.title}" to "${i.date} (${DayMask.shortName(i.date.dayOfWeek)})" + (i.startMinutes?.let { " at ${TimeParser.format(it)}, with a notification" } ?: ", all day")
        is ChatIntent.AddHabit -> "New daily habit" to "\"${i.title}\" is added to ${PlannerRepository.DEFAULT_LIST} and ticked each day."
        is ChatIntent.TextStyleChange -> "Text style" to textStyleSummary(i)
        is ChatIntent.RenameApp -> "Rename the app" to "Header, splash screen, notifications and this chat will say \"${i.name}\". The launcher icon keeps its preset name (Android rule); you can pin a custom shortcut on the App name & logo screen."
        ChatIntent.ExportData -> "Export my data" to "Saves a JSON backup of your logs, plan, reminders, habits and settings to a file you choose. Private cycle data is not included from the chat."
        else -> null
    }

    private suspend fun findBlocks(activity: String?, days: Set<DayOfWeek>): List<TimetableBlockEntity> {
        val all = planner.timetable.first()
        return all.filter { b ->
            (days.isEmpty() || days.any { it.value == b.dayOfWeek }) &&
                (activity.isNullOrBlank() || Fuzzy.containsPhrase(b.title, activity) || Fuzzy.containsPhrase(activity, b.title))
        }
    }

    private suspend fun previewTheme(prompt: String, variant: Int) {
        val current = appearance.current().theme
        val r = ThemeGenerator.generate(prompt, current)
        val namedTitle = r.changes.any { it.startsWith("Started from") || it.startsWith("Built the") }
        if (namedTitle || !r.changedAnything) {
            // A title or idea ("Bahubali", "KGF", "Diwali night"): silent web lookup -> brand-new theme.
            val look = themeLookup.lookup(prompt, current, refresh = variant > 0)
            chat.cancelPending()
            val lines = listOfNotNull(
                look.description.takeIf { it.isNotBlank() },
                look.elements.takeIf { it.isNotEmpty() }?.let { "Found: " + it.joinToString(", ") },
                look.source.label + (if (look.fromCache) " (saved search)" else "") + ".",
                look.notice
            )
            chat.addAssistant(
                "Here's a theme for \"$prompt\". Apply to use it, Tweak to fine-tune or add your own images in Theme Studio, or Regenerate for a fresh search.",
                emptyList(), cardTitle = look.spec.name, cardBody = lines.joinToString("\n"),
                cardPayload = ChatActionCodec.encode(ChatIntent.ThemePrompt(prompt, ThemeCodec.encode(look.spec)))
            )
            return
        }
        if (!r.changedAnything) {
            chat.addAssistant(
                "Tell me what to change: a pack (Captain America, Iron Man, Thor, Spider-Man, Doctor Strange, Black Panther, Avengers, Anime, Nature, Minimal), " +
                    "colours (\"purple buttons\", \"cyan glow\"), effects (\"more glow\", \"less glass\", \"no animation\"), corners, dark/light, or \"bigger text\".",
                QuickReplies.THEME
            )
            return
        }
        var spec = r.spec
        if (variant > 0) {
            // Regenerate: rotate the accent and shift the glow so each try looks different.
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV((spec.accent and 0xFFFFFFFFL).toInt(), hsv)
            hsv[0] = (hsv[0] + 40f * variant) % 360f
            val accent = android.graphics.Color.HSVToColor(hsv).toLong() and 0xFFFFFFFFL
            spec = spec.copy(accent = com.arclife.app.domain.DesignRules.opaque(accent), glow = ((spec.glow + 0.15f * variant) % 1f), name = spec.name.removeSuffix(" (custom)") + " v${variant + 1}").normalized()
        }
        chat.cancelPending()
        val body = r.changes.joinToString("\n") { "• $it" } + (if (r.textScaleDelta != 0f) "\n• Text size changes with it" else "")
        chat.addAssistant(
            "Here's a preview of your theme. Apply to use it, Tweak to fine-tune in Theme Studio, or Regenerate for a variation.",
            emptyList(), cardTitle = spec.name, cardBody = body,
            cardPayload = ChatActionCodec.encode(ChatIntent.ThemePrompt(prompt, ThemeCodec.encode(spec)))
        )
        if (r.textScaleDelta != 0f) pendingTextDelta = r.textScaleDelta
    }

    private var pendingTextDelta = 0f

    private fun textStyleSummary(i: ChatIntent.TextStyleChange): String = buildList {
        i.preset?.let { p -> com.arclife.app.domain.TextPreset.entries.firstOrNull { it.name == p } }?.let { p ->
            add("Style: ${p.label} (${com.arclife.app.domain.FontCatalog.displayName(p.headingFont)} + ${com.arclife.app.domain.FontCatalog.displayName(p.bodyFont)})")
        }
        if (i.fontId != null) add((if (i.forBody) "Body font: " else "Heading font: ") + com.arclife.app.domain.FontCatalog.displayName(i.fontId))
        else if (i.requested != null) add("\"${i.requested}\" isn't one of the bundled fonts; open Text & fonts to search all ${com.arclife.app.domain.FontCatalog.all.size}.")
        if (i.scaleDelta > 0f) add("Text a bit bigger") else if (i.scaleDelta < 0f) add("Text a bit smaller")
    }.joinToString("\n")

    // ------------------------------------------------------------------ card buttons

    fun apply(messageId: String) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                val m = chat.get(messageId) ?: return@launch
                if (m.cardState != CardState.PENDING.name) return@launch
                val intent = ChatActionCodec.decode(m.cardPayload)
                if (intent == null) {
                    chat.setCardState(messageId, CardState.CANCELLED)
                    chat.addAssistant("That card has expired. Ask again and I'll make a new one.", QuickReplies.DEFAULT)
                    return@launch
                }
                val done = perform(intent)
                chat.setCardState(messageId, CardState.APPLIED)
                val b = toolBindings.remove(messageId)
                if (b == null) {
                    chat.addAssistant(done.first, done.second)
                } else {
                    // ARC asked for this change: give it the real result so it confirms in its own words.
                    val results = b.calls.map { c ->
                        val content = when {
                            c.id == b.callId -> "Applied by the user. Result: ${done.first}"
                            else -> b.immediate[c.id] ?: "Not done."
                        }
                        toolMessage(c.id, c.name, content)
                    }
                    arcFollowUp(b.prior + results, b.context, b.appName, fallback = done.first, chips = done.second)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                chat.addAssistant("I couldn't apply that (${e.javaClass.simpleName}). Nothing was changed.", QuickReplies.DEFAULT)
            } finally {
                busy = false
            }
        }
    }

    fun cancel(messageId: String) {
        viewModelScope.launch {
            chat.setCardState(messageId, CardState.CANCELLED)
            toolBindings.remove(messageId)
            chat.addAssistant("Cancelled. Nothing was changed.", ARC_CHIPS)
        }
    }

    /** Puts the original request back into the input box to edit, and cancels the card. */
    fun edit(messageId: String) {
        viewModelScope.launch {
            val all = chat.messages.first()
            val idx = all.indexOfFirst { it.id == messageId }
            val m = all.getOrNull(idx) ?: return@launch
            val intent = ChatActionCodec.decode(m.cardPayload)
            if (intent is ChatIntent.ThemePrompt) {
                // "Tweak": hand the generated theme to Theme Studio.
                intent.specText?.let { ThemeCodec.decode(it) }?.let { ThemeHandoff.pending = it }
                chat.setCardState(messageId, CardState.CANCELLED)
                _nav.tryEmit(ChatNav.ThemeStudio)
                return@launch
            }
            val userText = all.take(idx).lastOrNull { it.fromUser }?.text ?: ""
            chat.setCardState(messageId, CardState.CANCELLED)
            draft = userText
        }
    }

    fun regenerate(messageId: String) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                val all = chat.messages.first()
                val idx = all.indexOfFirst { it.id == messageId }
                val m = all.getOrNull(idx) ?: return@launch
                val intent = ChatActionCodec.decode(m.cardPayload)
                chat.setCardState(messageId, CardState.CANCELLED)
                if (intent is ChatIntent.ThemePrompt) {
                    regenCount++
                    previewTheme(intent.prompt, regenCount)
                } else {
                    val userText = all.take(idx).lastOrNull { it.fromUser }?.text ?: return@launch
                    handle(ChatIntentParser.parse(userText), userText)
                }
            } finally {
                busy = false
            }
        }
    }

    // ------------------------------------------------------------------ performing actions (with undo)

    private fun pushUndo(label: String, run: suspend () -> Unit) {
        undo.addLast(UndoEntry(label, run))
        while (undo.size > 10) undo.removeFirst()
    }

    private suspend fun undoLast() {
        val e = undo.removeLastOrNull()
        if (e == null) {
            chat.addAssistant("There's nothing to undo in this session.", QuickReplies.DEFAULT)
            return
        }
        e.run()
        chat.addAssistant("Undone: ${e.label}.", QuickReplies.DEFAULT)
    }

    private suspend fun perform(i: ChatIntent): Pair<String, List<String>> = when (i) {
        is ChatIntent.CreateTimetable -> {
            val days = i.plan.blocks.map { it.day.value }.toSet()
            val old = planner.timetable.first().filter { if (i.replaceExisting) true else it.dayOfWeek in days }
            old.forEach { planner.deleteBlock(it.id) }
            val now = System.currentTimeMillis()
            val new = i.plan.blocks.map { TimetableBlockEntity(UUID.randomUUID().toString(), it.day.value, it.startMinutes, it.endMinutes, it.title, "Added by coach", now) }
            planner.saveBlocks(new)
            pushUndo("timetable") { new.forEach { planner.deleteBlock(it.id) }; planner.saveBlocks(old) }
            "Done! ${new.size} block(s) added to your timetable." to QuickReplies.AFTER_TIMETABLE
        }
        is ChatIntent.ChangeBlock -> {
            val matches = findBlocks(i.activity, i.days)
            val s = i.startMinutes ?: matches.first().startMinutes
            val updated = matches.map { b ->
                val e = (i.endMinutes ?: (s + (b.endMinutes - b.startMinutes))).coerceIn(s + 5, 1440)
                b.copy(startMinutes = s, endMinutes = e)
            }
            planner.saveBlocks(updated)
            pushUndo("time change") { planner.saveBlocks(matches) }
            "Updated ${updated.size} block(s)." to QuickReplies.AFTER_TIMETABLE
        }
        is ChatIntent.RemoveBlocks -> {
            val matches = findBlocks(i.activity, i.days)
            matches.forEach { planner.deleteBlock(it.id) }
            pushUndo("removed blocks") { planner.saveBlocks(matches) }
            "Removed ${matches.size} block(s)." to QuickReplies.AFTER_TIMETABLE
        }
        is ChatIntent.CancelDate -> {
            val d = i.date.toEpochDay()
            val old = planner.events(d, d).first()
            old.forEach { planner.deleteEvent(it.id) }
            val note = CalendarEventEntity(UUID.randomUUID().toString(), d, null, null, "Cancelled – day off", "Set by coach", false, System.currentTimeMillis())
            planner.saveEvent(note)
            pushUndo("cancelling ${i.date}") { planner.deleteEvent(note.id); old.forEach { planner.saveEvent(it) } }
            "${i.date} is marked as cancelled." to listOf("Show my timetable", "Undo last action")
        }
        is ChatIntent.AddMeal -> {
            val d = i.day.toEpochDay()
            tracking.addFood(d, i.meal, i.food.name, i.servings, NutritionCalculator.scale(i.food.per, i.servings))
            val added = tracking.foodForDay(d).first().maxByOrNull { it.createdAt }
            pushUndo("logged ${i.food.name}") { added?.let { tracking.deleteFood(it.id) } }
            "Logged ${i.food.name} for ${i.meal.label.lowercase()}." to listOf("Log water", "How am I doing today?", "Undo last action")
        }
        is ChatIntent.AddWater -> {
            val d = i.day.toEpochDay()
            tracking.addWater(d, i.ml)
            val added = tracking.waterForDay(d).first().maxByOrNull { it.createdAt }
            pushUndo("${i.ml} ml water") { added?.let { tracking.deleteWater(it.id) } }
            val total = tracking.waterTotal(d)
            "Logged ${i.ml} ml. Today: $total ml." to listOf("Log 250 ml water", "Water status", "Undo last action")
        }
        is ChatIntent.AddWorkout -> {
            val d = i.day.toEpochDay()
            val w = profileRepo.getProfile()?.currentWeightKg?.toDouble()
            val kcal = if (w != null && w > 0) WorkoutCalculator.estimateKcal(i.type, i.intensity, i.minutes, w) else 0
            tracking.addWorkout(d, i.type, i.type.label, i.minutes, i.intensity, kcal, "Logged by coach")
            val added = tracking.workoutsForDay(d).first().maxByOrNull { it.createdAt }
            pushUndo("${i.type.label} workout") { added?.let { tracking.deleteWorkout(it.id) } }
            "Logged ${i.minutes} min of ${i.type.label.lowercase()}." to listOf("Suggest a workout", "Show progress", "Undo last action")
        }
        is ChatIntent.AddReminder -> {
            val mask = (if (i.days.isEmpty()) DayOfWeek.entries else i.days.toList()).sumOf { DayMask.bit(it) }
            val r = ReminderEntity(UUID.randomUUID().toString(), i.title, "", ReminderKind.CUSTOM.name, i.timeMinutes, mask, null, 0, null, true, System.currentTimeMillis())
            planner.saveReminder(r)
            pushUndo("reminder \"${i.title}\"") { planner.deleteReminder(r.id) }
            "Reminder set for ${TimeParser.format(i.timeMinutes)}." + (if (!planner.canScheduleExact()) " Allow exact alarms in Reminders so it fires on time." else "") to listOf("Add another reminder", "Undo last action")
        }
        is ChatIntent.AddIntervalReminder -> {
            val mask = DayOfWeek.entries.sumOf { DayMask.bit(it) }
            val kind = if (i.title.contains("water", ignoreCase = true)) ReminderKind.WATER else ReminderKind.CUSTOM
            val r = ReminderEntity(UUID.randomUUID().toString(), i.title, "", kind.name, i.startMinutes, mask, null, i.everyMinutes, i.endMinutes, true, System.currentTimeMillis())
            planner.saveReminder(r)
            pushUndo("reminder \"${i.title}\"") { planner.deleteReminder(r.id) }
            "${i.title} every ${i.everyMinutes} min, ${TimeParser.format(i.startMinutes)}–${TimeParser.format(i.endMinutes)} daily." to listOf("Log 250 ml water", "Undo last action")
        }
        is ChatIntent.AddEvent -> {
            val e = CalendarEventEntity(UUID.randomUUID().toString(), i.date.toEpochDay(), i.startMinutes, null, i.title, "Added by coach", i.startMinutes != null, System.currentTimeMillis())
            planner.saveEvent(e)
            pushUndo("event \"${i.title}\"") { planner.deleteEvent(e.id) }
            "Added \"${i.title}\" on ${i.date}." to listOf("Cancel a date", "Undo last action")
        }
        is ChatIntent.AddHabit -> {
            planner.addChecklistItem(PlannerRepository.DEFAULT_LIST, i.title, daily = true)
            val added = planner.checklistItems.first().filter { it.title == i.title.trim() }.maxByOrNull { it.createdAt }
            pushUndo("habit \"${i.title}\"") { added?.let { planner.deleteChecklistItem(it.id) } }
            "Added the habit \"${i.title}\"." to listOf("Add another habit", "How am I doing today?", "Undo last action")
        }
        is ChatIntent.TextStyleChange -> {
            val before = appearance.current().text
            var after = i.preset?.let { p -> com.arclife.app.domain.TextPreset.entries.firstOrNull { it.name == p } }?.applyTo(before) ?: before
            if (i.fontId != null) after = if (i.forBody) after.copy(bodyFont = i.fontId) else after.copy(headingFont = i.fontId)
            if (i.scaleDelta != 0f) after = after.copy(scale = after.scale + i.scaleDelta)
            appearance.setText(after.normalized())
            pushUndo("text style") { appearance.setText(before) }
            "Text style applied across the app." to listOf("Bigger text", "Use elegant style", "Undo last action", "Open Text & fonts")
        }
        is ChatIntent.RenameApp -> {
            val before = appearance.current().branding.customName
            appearance.setBrandName(i.name)
            branding.refreshPinnedShortcut()
            pushUndo("app name") { appearance.setBrandName(before); branding.refreshPinnedShortcut() }
            "The app is now called \"${BrandingRules.displayName(i.name)}\"." to listOf("Use this image as my logo", "Change my theme", "Undo last action")
        }
        is ChatIntent.ThemePrompt -> {
            val spec = i.specText?.let { ThemeCodec.decode(it) } ?: throw IllegalStateException("No theme in card")
            val before = appearance.current()
            val id = themes.save(spec, spec.name)
            appearance.setTheme(spec, id)
            val delta = pendingTextDelta
            pendingTextDelta = 0f
            if (delta != 0f) appearance.setText(before.text.copy(scale = before.text.scale + delta).normalized())
            pushUndo("theme \"${spec.name}\"") { appearance.setTheme(before.theme, before.activeSavedId); appearance.setText(before.text) }
            "\"${spec.name}\" is applied and saved in Theme Studio." to QuickReplies.THEME + "Undo last action"
        }
        ChatIntent.ExportData -> {
            _nav.tryEmit(ChatNav.Export(com.arclife.app.domain.BackupRules.manualFileName(LocalDate.now())))
            "Choose where to save the file." to QuickReplies.DEFAULT
        }
        else -> throw IllegalStateException("Not an action")
    }

    /** Called by the screen after the user picked an export file. */
    fun exportTo(uri: Uri) {
        viewModelScope.launch {
            try {
                backup.writeBackup(uri, includeCycle = false)
                chat.addAssistant("Export saved.", QuickReplies.DEFAULT)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                chat.addAssistant("Export failed (${e.javaClass.simpleName}).", QuickReplies.DEFAULT)
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            chat.clear()
            undo.clear()
            pendingClarify = null
            greet()
        }
    }

    fun openAiSettings() {
        _nav.tryEmit(ChatNav.AiSettings)
    }

    // ------------------------------------------------------------------ helpers

    private suspend fun showTimetable() {
        val blocks = planner.timetable.first()
        if (blocks.isEmpty()) {
            chat.addAssistant("Your timetable is empty. Describe your week and I'll build it.", listOf("Make me a timetable"))
            return
        }
        val byDay = blocks.groupBy { it.dayOfWeek }.toSortedMap()
        val text = byDay.entries.joinToString("\n") { (d, list) ->
            "${DayMask.shortName(DayOfWeek.of(d))}: " + list.sortedBy { it.startMinutes }.joinToString("; ") { "${formatMinutes(it.startMinutes)} ${it.title}" }
        }
        chat.addAssistant(text, listOf("Change one day", "Cancel a date", "Open timetable"))
        _nav.tryEmit(ChatNav.Timetable)
    }

    private suspend fun buildContext(): AssistantContext? {
        val p = profileRepo.getProfile() ?: return null
        val today = LocalDate.now().toEpochDay()
        val age = p.ageYears(today)
        val food = tracking.foodForDay(today).first()
        val water = tracking.waterForDay(today).first().sumOf { it.amountMl }
        val workoutsToday = tracking.workoutsForDay(today).first().sumOf { it.durationMin }
        val workoutsWeek = tracking.workoutRange(today - 6, today).first().sumOf { it.durationMin }
        val lastSleep = tracking.recentSleep(1).first().firstOrNull()?.durationMin
        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        val dow = LocalDate.now().dayOfWeek.value
        val next = planner.timetable.first().filter { it.dayOfWeek == dow && it.startMinutes > nowMin }.minByOrNull { it.startMinutes }
        val dailyItems = planner.checklistItems.first().filter { it.daily }
        val doneIds = planner.checks(today, today).first().map { it.itemId }.toSet()
        return AssistantContext(
            name = p.name,
            ageYears = age,
            pregnantOrBreastfeeding = p.pregnantOrBreastfeeding,
            hasHealthCondition = p.hasHealthCondition,
            diet = DietPreference.from(p.dietPreference),
            experience = FitnessExperience.from(p.fitnessExperience),
            limitations = p.workoutLimitations,
            weightKg = p.currentWeightKg?.toDouble(),
            targetKg = p.targetWeightKg?.toDouble(),
            waterMl = water,
            waterTargetMl = p.waterTarget(),
            kcalEaten = food.sumOf { it.kcal },
            kcalGuide = p.guidance(today).calorieTarget,
            proteinG = food.sumOf { it.proteinG },
            proteinGuideG = p.currentWeightKg?.let { NutritionCalculator.proteinGuideG(it.toDouble(), age, p.pregnantOrBreastfeeding) },
            workoutMinToday = workoutsToday,
            workoutMinWeek = workoutsWeek,
            lastSleepMin = lastSleep,
            nextBlock = next?.let { "${it.title} at ${formatMinutes(it.startMinutes)}" },
            habitsDone = dailyItems.count { it.id in doneIds },
            habitsTotal = dailyItems.size
        )
    }

    private fun ChatMessageEntity.toUi() = ChatMessage(
        id = id, fromUser = fromUser, text = text, createdAt = createdAt,
        options = ChatRepository.optionsOf(this),
        cardTitle = cardTitle, cardBody = cardBody,
        cardState = cardState?.let { s -> CardState.entries.firstOrNull { it.name == s } },
        action = if (cardPayload != null) ChatActionCodec.decode(cardPayload) else null,
        online = online
    )

}

/** Suggestion chips on an empty chat. */
val ARC_START = listOf("Plan my day", "Log lunch", "Water reminder every 30 min", "Change theme")

/** Quick replies after an ARC answer. */
val ARC_CHIPS = listOf("Plan my day", "How am I doing today?", "Log 250 ml water", "Show progress")

const val SEE_PREMIUM = "See Premium"
private const val ARC_HISTORY = 10

/** Hands a generated theme from the chat to Theme Studio ("Tweak"). */
object ThemeHandoff {
    var pending: ThemeSpec? = null
}
