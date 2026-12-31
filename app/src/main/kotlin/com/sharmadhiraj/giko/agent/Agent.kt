package com.sharmadhiraj.giko.agent

import android.graphics.Point
import android.net.Uri
import android.util.Log
import com.sharmadhiraj.giko.BuildConfig
import com.sharmadhiraj.giko.ai.AiException
import com.sharmadhiraj.giko.ai.AiSettings
import com.sharmadhiraj.giko.ai.Chat
import com.sharmadhiraj.giko.ai.ToolCall
import com.sharmadhiraj.giko.ai.ToolResult
import com.sharmadhiraj.giko.ready.FloatingButton
import com.sharmadhiraj.giko.setup.HelperClient
import com.sharmadhiraj.giko.setup.HelperRefused
import com.sharmadhiraj.giko.setup.Phone
import com.sharmadhiraj.giko.setup.PhoneState
import java.io.IOException
import java.time.LocalDate
import kotlin.concurrent.thread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

enum class QuestionKind { YES_OR_NO, TEXT, HAND_OVER }

/** [options] are likely answers to pick from. Any other answer is still possible. */
class Question(val kind: QuestionKind, val text: String, val options: List<String> = emptyList()) {
    val spoken get() = if (options.isEmpty()) text else "$text ${options.dropLast(1).joinToString(", ")} or ${options.last()}?"
}

class Outcome(val isDone: Boolean, val text: String)

private class NoAnswer : Exception()

data class TaskState(
    val task: String = "",
    /** On the person's own screen instead of the hidden one. */
    val isOnScreen: Boolean = false,
    /** Given by voice, so the answers are spoken too. */
    val isSpoken: Boolean = false,
    val activity: String = "",
    /** The last step worth saying aloud. */
    val news: String = "",
    /** On the person's screen the agent waits while this app covers its work. */
    val isPaused: Boolean = false,
    val question: Question? = null,
    val outcome: Outcome? = null,
) {
    val isRunning: Boolean get() = task.isNotEmpty() && outcome == null
    val status: String get() = if (isPaused) "Paused while this is open" else activity
}

/** Runs one task: asks the AI for the next step, does it on the hidden screen, and tells the AI what happened. */
class Agent(private val phone: Phone, private val apps: InstalledApps, private val lessons: () -> Lessons?, private val isAppOpen: StateFlow<Boolean>) {
    private val current = MutableStateFlow(TaskState())
    val state: StateFlow<TaskState> get() = current

    private var answer = CompletableDeferred<String>()
    private var chat: Chat? = null
    private var screenText = ScreenText()
    private var note = ""
    private var lastField = JSONObject()
    private var hasOpenedApp = false
    private var lastTaps = emptyList<String>()
    private var screenSize = Point()
    private val nextTouches = MutableSharedFlow<Point>(extraBufferCapacity = 1)

    /** Where the agent is about to touch the person's screen, so the floating button can step aside. */
    val touches: SharedFlow<Point> get() = nextTouches

    fun prepare(task: String, isOnScreen: Boolean, isSpoken: Boolean) {
        current.value = TaskState(task, isOnScreen, isSpoken)
    }

    fun answer(text: String) {
        answer.complete(text)
    }

    /** Breaks off a request that is still waiting for the AI. */
    fun stopWaiting() {
        thread { chat?.cancel() }
    }

    /** Puts the app the task ended in on the person's own screen. */
    suspend fun showApp() {
        runCatching { helper { text("show") } }
    }

    suspend fun clear() {
        current.value = TaskState()
        runCatching { helper { text("close") } }
    }

    suspend fun picture(): ByteArray? =
        if (current.value.isOnScreen || current.value.question?.kind == QuestionKind.HAND_OVER) null
        else runCatching { runInterruptible(Dispatchers.IO) { phone.helper.picture(PREVIEW_HEIGHT) } }.getOrNull()

    suspend fun run(settings: AiSettings) {
        val outcome = try {
            work(settings)
        } catch (error: CancellationException) {
            finishWith(Outcome(false, "Stopped."))
            throw error
        } catch (error: AiException) {
            Outcome(false, error.message.orEmpty())
        } catch (_: NoAnswer) {
            Outcome(false, "I waited for your answer and then stopped. Start the task again when you are ready.")
        } catch (error: IOException) {
            Outcome(false, "The connection to the phone was lost. Start the task again.")
        } catch (error: HelperRefused) {
            Outcome(false, error.message.orEmpty())
        } catch (error: Exception) {
            Log.w("Giko", "Task failed", error)
            Outcome(false, "Something went wrong: ${error.message ?: error.javaClass.simpleName}")
        } finally {
            withContext(NonCancellable) { withTimeoutOrNull(REST_MILLIS) { runCatching { helper { text("rest") } } } }
        }
        finishWith(outcome)
    }

    private fun finishWith(outcome: Outcome) = current.update { it.copy(isPaused = false, question = null, outcome = Outcome(outcome.isDone, outcome.text.asSentence())) }

    private suspend fun work(settings: AiSettings): Outcome {
        val task = current.value
        showActivity("Getting the phone ready")
        if (task.isSpoken) current.update { it.copy(news = "On it.") }
        if (!phone.connect()) return Outcome(
            false, if (phone.state.value == PhoneState.RESTRICTED) "Your phone needs one more switch. Open Giko to see which." else if (phone.hasWifi) "Android did not let me connect. Open Wireless debugging once, allow it on this Wi-Fi, and try again." else "Connect to Wi-Fi once, then try again.",
        )
        val size = helper { text("open", "bridge" to phone.browserPort, "onScreen" to task.isOnScreen) }.split("x").map(String::toInt)
        screenSize = Point(size[0], size[1])
        hasOpenedApp = false
        screenText = ScreenText()
        lastField = JSONObject()
        val conversation = Chat.start(settings, instructions(task.isOnScreen, task.isSpoken), TOOLS).also { chat = it }
        conversation.onTrouble(::showActivity)
        val learned = lessons()
        val worked = mutableListOf<String>()
        val failures = mutableListOf<String>()
        var emptyAnswers = 0
        fun done(outcome: Outcome) = outcome.also { if (it.isDone) learned?.learn(task.task, worked, failures, System.currentTimeMillis()) }
        conversation.addRequest("Today is ${LocalDate.now()}. Task: ${task.task}${learned?.hintFor(task.task).orEmpty()}")
        repeat(MAX_TURNS) {
            showActivity("Waiting for ${settings.name}")
            val reply = runInterruptible(Dispatchers.IO) { conversation.send() }
            if (reply.calls.isEmpty()) {
                if (reply.text.isNotEmpty()) return done(Outcome(true, reply.text))
                if (++emptyAnswers > MAX_EMPTY_ANSWERS) return Outcome(false, "The AI stopped without an answer. Try again, or choose another model.")
                conversation.addRequest("Your answer was empty. Go on with the task, or call finish.")
                return@repeat
            }
            val results = mutableListOf<ToolResult>()
            for ((index, call) in reply.calls.withIndex()) {
                val input = call.input
                val isBroken = results.any { it.failed || it.text == SAID_NO }
                if (call.name == "finish" && input != null && !isBroken) return done(Outcome(input.optBoolean("done", true), input.optString("answer")))
                results += if (isBroken) ToolResult(call.id, "Skipped, because the step before it was not done.", failed = true)
                else result(call, isLast = index == reply.calls.lastIndex).also {
                    if (BuildConfig.DEBUG) Log.d("GikoTest", "BACK ${it.text.replace('\n', ' ')}")
                    val step = call.asLesson() ?: return@also
                    if (it.failed) failures += "$step: ${it.text.take(MAX_REASON)}" else if (it.text != SAID_NO) worked += step
                }
            }
            conversation.addResults(results)
        }
        return Outcome(false, "This took too many steps, so I stopped.")
    }

    private suspend fun result(call: ToolCall, isLast: Boolean): ToolResult = try {
        if (BuildConfig.DEBUG) Log.d("GikoTest", "CALL ${call.name} ${call.input}")
        val input = requireNotNull(call.input) { "The input was not valid JSON" }
        if (current.value.isOnScreen && call.name !in WITHOUT_APP) {
            require(hasOpenedApp) { "Open an app first" }
            waitUntilUncovered()
        }
        if (call.name == "look") {
            showActivity("Looking at the screen")
            ToolResult(call.id, "The screen as a picture.", runInterruptible(Dispatchers.IO) { phone.helper.picture(PICTURE_HEIGHT) })
        } else {
            note = ""
            val answer = perform(call.name, input)
            val done = if (call.name == "tap") "Tapped ${lastTaps.joinToString(", ")}." else "Done."
            val screen = if (isLast) "\n" + screenText.next(answer) else ""
            ToolResult(call.id, if (call.name !in SCREEN_TOOLS || answer == SAID_NO) answer else done + note + screen)
        }
    } catch (error: HelperRefused) {
        ToolResult(call.id, error.message.orEmpty(), failed = true)
    } catch (error: IllegalArgumentException) {
        ToolResult(call.id, error.message.orEmpty(), failed = true)
    } catch (error: JSONException) {
        ToolResult(call.id, "Wrong input: ${error.message}", failed = true)
    }

    private suspend fun perform(name: String, input: JSONObject): String = when (name) {
        "open_app" -> openApp(input.getString("name"))
        "open_link" -> {
            val url = input.getString("url")
            openScreen(apps.nameFor(Uri.parse(url))) { text("link", "uri" to url) }
        }
        "tap" -> tap(input.getJSONArray("elements"), input.optBoolean("final"), input.optBoolean("long"))
        "press_keys" -> pressKeys(input.getString("keys"))
        "type" -> type(describe(input), input.getString("text"), input.optBoolean("enter"), input.optBoolean("final"))
        "scroll" -> {
            showActivity("Scrolling ${input.getString("direction")}")
            helper { text("scroll", "direction" to input.getString("direction"), "id" to input.optInt("id")) }
        }
        "read_page" -> {
            tell("Reading the page")
            helper { text("page", "find" to input.optString("find")) }
        }
        "press" -> press(input.getString("key"), input.optBoolean("final"))
        "tap_at" -> tapAt(input)
        "wait" -> {
            showActivity("Waiting")
            delay(input.getInt("seconds").coerceIn(1, 20) * 1_000L)
            helper { text("read") }
        }
        "ask_user" -> "The person answered: ${ask(QuestionKind.TEXT, input.getString("question"), optionsOf(input.optJSONArray("options")))}"
        "hand_over" -> handOver(input.getString("what"))
        else -> throw IllegalArgumentException("There is no tool called $name")
    }

    private suspend fun openApp(name: String): String {
        val app = withContext(Dispatchers.IO) { apps.all() }.named(name)
        return openScreen(app.name) { text("launch", "component" to app.component) }
    }

    private suspend fun openScreen(name: String, action: HelperClient.() -> String): String {
        if (hasOpenedApp) waitUntilUncovered()
        tell("Opening $name")
        return helper(action).also { hasOpenedApp = true }
    }

    /** On the person's screen this app may lie over the one the agent works in. */
    private suspend fun waitUntilUncovered() {
        if (!current.value.isOnScreen || !isAppOpen.value) return
        current.update { it.copy(isPaused = true) }
        isAppOpen.first { !it }
        delay(UNCOVER_MILLIS)
        current.update { it.copy(isPaused = false) }
    }

    private suspend fun tap(elements: JSONArray, isFinal: Boolean, isLong: Boolean): String {
        require(elements.length() > 0) { "No element given" }
        val keys = (0 until elements.length()).count { elements.getJSONObject(it).optString("label").trim().length == 1 }
        require(keys < 2) {
            "Use press_keys for keys like these. Your list may have mistakes, so take the input from the task again: ${current.value.task}"
        }
        lastTaps = emptyList()
        return (0 until elements.length()).map { tap(describe(elements.getJSONObject(it)), isFinal, isLong).also { answer -> if (answer == SAID_NO) return answer } }.last()
    }

    private suspend fun tap(element: JSONObject, isFinal: Boolean, isLong: Boolean): String {
        val label = element.getString("label")
        if (Guard.needsYes(element.getString("line"), label, isFinal)) {
            if (!isAllowed("Tap \"${label.ifEmpty { "this button" }}\"?")) return SAID_NO
            makeSureItIsStillThere(element)
        }
        showActivity(if (label.isEmpty()) "Tapping" else "Tapping \"${label.take(40)}\"")
        lastTaps += "\"${label.take(40)}\""
        return touch(element.getInt("x"), element.getInt("y")) { text("tap", "id" to element.getInt("id"), "long" to isLong) }
    }

    /** AIs write a number as text without mistakes, but mix up the order when they list its keys one by one. */
    private suspend fun pressKeys(keys: String): String {
        val elements = keys.filterNot(Char::isWhitespace).map { key ->
            val names = listOfNotNull(key.toString(), KEY_NAMES[key.lowercaseChar()])
            names.firstNotNullOfOrNull { name ->
                try {
                    describe(JSONObject().put("id", 0).put("label", name))
                } catch (_: HelperRefused) {
                    null
                }
            } ?: throw IllegalArgumentException("There is no single key \"$key\" on the screen. Use tap or type.")
        }
        require(elements.isNotEmpty()) { "No keys given" }
        showActivity("Pressing $keys")
        elements.forEach { key -> touch(key.getInt("x"), key.getInt("y")) { text("tap", "id" to key.getInt("id"), "quick" to true) } }
        return helper { text("read") }
    }

    /** The person may take a while to say yes, and the screen may have moved on. */
    private suspend fun makeSureItIsStillThere(element: JSONObject) {
        helper { text("read") }
        describe(element)
    }

    private suspend fun tapAt(input: JSONObject): String {
        val spot = arrayOf("x" to input.getInt("x"), "y" to input.getInt("y"))
        val there = JSONObject(helper { text("spot", *spot) })
        val label = there.optString("label")
        val what = label.ifEmpty { input.getString("what") }
        val needsYes = Guard.needsYes(there.optString("line"), label, input.optBoolean("final")) || Guard.needsYes("", input.getString("what"), false)
        if (needsYes && !isAllowed("Tap \"$what\"?")) return SAID_NO
        showActivity("Tapping ${what.take(40)}")
        return touch(input.getInt("x") * screenSize.x / 1000, input.getInt("y") * screenSize.y / 1000) { text("tapAt", *spot) }
    }

    private suspend fun type(field: JSONObject, text: String, thenEnter: Boolean, isFinal: Boolean): String {
        lastField = field
        showActivity("Typing \"${text.take(40)}\"")
        val typed = touch(field.getInt("x"), field.getInt("y")) { text("type", "id" to field.getInt("id"), "text" to text) }
        if (!thenEnter) return typed
        if (!isFinal && enterMaySend()) {
            note = NO_ENTER
            return typed
        }
        return press("enter", isFinal, "Send \"${text.take(200)}\"?")
    }

    private fun enterMaySend() = Guard.enterMaySend(lastField.optString("line"), lastField.optString("label"))

    private suspend fun press(key: String, isFinal: Boolean, question: String = "Press enter to send this?"): String {
        val needsYes = isFinal || key == "enter" && enterMaySend()
        if (needsYes && !isAllowed(question)) return SAID_NO
        showActivity(if (key == "back") "Going back" else "Pressing enter")
        waitUntilUncovered()
        return helper { text("press", "key" to key) }
    }

    private suspend fun handOver(what: String): String {
        helper { text("show") }
        ask(QuestionKind.HAND_OVER, what)
        waitUntilUncovered()
        return helper { text("hide") }
    }

    private suspend fun isAllowed(question: String) = ask(QuestionKind.YES_OR_NO, question) == YES

    private fun optionsOf(list: JSONArray?): List<String> =
        (0 until (list?.length() ?: 0)).map { list!!.optString(it).asSentence() }.filter(String::isNotBlank).distinct().take(MAX_OPTIONS).takeIf { it.size > 1 }.orEmpty()

    private suspend fun ask(kind: QuestionKind, text: String, options: List<String> = emptyList()): String {
        answer = CompletableDeferred()
        current.update { it.copy(question = Question(kind, text.asSentence(), options)) }
        val given = withTimeoutOrNull(ANSWER_MILLIS) { answer.await() } ?: throw NoAnswer()
        current.update { it.copy(question = null) }
        return given
    }

    /** Turns the number and label from the AI into the element that is meant. */
    private suspend fun describe(wanted: JSONObject) =
        JSONObject(helper { text("element", "id" to wanted.getInt("id"), "label" to wanted.optString("label")) })

    private suspend fun touch(x: Int, y: Int, action: HelperClient.() -> String): String {
        if (current.value.isOnScreen) {
            waitUntilUncovered()
            nextTouches.emit(Point(x, y))
            delay(STEP_ASIDE_MILLIS)
        }
        return helper(action)
    }

    private suspend fun helper(action: HelperClient.() -> String): String =
        runInterruptible(Dispatchers.IO) { phone.helper.action() }

    private fun tell(text: String) = current.update { it.copy(activity = text, news = text) }

    private fun showActivity(text: String) = current.update { it.copy(activity = text) }

    companion object {
        const val YES = "yes"
        const val NO = "no"
        private const val MAX_TURNS = 60
        private const val MAX_OPTIONS = 6
        private const val MAX_EMPTY_ANSWERS = 2

        /** Shorter than the helper keeps an unused screen open. */
        private const val ANSWER_MILLIS = 15 * 60_000L
        private const val REST_MILLIS = 1_000L
        private const val NO_ENTER = " Enter was not pressed, because it may send this text. Often the result already shows. To send it, press enter with final true."
        private val SCREEN_TOOLS = setOf("open_app", "open_link", "tap", "press_keys", "type", "scroll", "press", "tap_at", "wait", "hand_over")
        private val WITHOUT_APP = setOf("open_app", "open_link", "ask_user", "finish")
        private val KEY_NAMES = mapOf('*' to "×", 'x' to "×", '/' to "÷", '-' to "−", '−' to "-")
        private const val MAX_REASON = 120
        private const val UNCOVER_MILLIS = 400L
        private const val STEP_ASIDE_MILLIS = FloatingButton.SLIDE_MILLIS + 40
        private const val PICTURE_HEIGHT = 1_200
        private const val PREVIEW_HEIGHT = 640
        private const val SAID_NO = "The person said no. Do not do this step. Ask them what they want instead, or finish."
    }
}
