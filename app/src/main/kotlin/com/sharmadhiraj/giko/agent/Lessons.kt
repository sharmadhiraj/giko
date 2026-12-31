package com.sharmadhiraj.giko.agent

import com.sharmadhiraj.giko.ai.ToolCall
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A task that was done before: the steps that worked, and what did not. */
class Lesson(val task: String, val steps: List<String>, val failures: List<String>, val uses: Int, val lastUse: Long)

/** Learns from finished tasks, so a similar one needs fewer steps. Kept in one file on the phone, never sent anywhere but to the chosen AI. */
class Lessons(private val file: File) {
    private var known = runCatching { parse(file.readText()) }.getOrDefault(emptyList())
    val size: Int get() = known.size

    /** The newest way that worked replaces an old one that failed or took longer. */
    @Synchronized
    fun learn(task: String, steps: List<String>, failures: List<String>, now: Long) {
        if (steps.isEmpty() || steps.size > MAX_STEPS) return
        val old = known.find { likeness(it.task, task) >= SAME }
        val isBetter = old == null || failures.isNotEmpty() || steps.size <= old.steps.size
        val lesson = Lesson(
            task, if (isBetter) steps else old.steps, if (isBetter) failures.takeLast(MAX_FAILURES) else old.failures, (old?.uses ?: 0) + 1, now,
        )
        save((known - setOfNotNull(old) + lesson).sortedByDescending { it.lastUse }.take(MAX_LESSONS))
    }

    /** What the AI should know before it starts, or nothing when the task is new. */
    @Synchronized
    fun hintFor(task: String): String {
        val similar = known.map { it to likeness(it.task, task) }.filter { it.second >= SIMILAR }.sortedByDescending { it.second }.take(MAX_HINTS)
        if (similar.isEmpty()) return ""
        return similar.joinToString("\n\n", prefix = HINT) { (lesson, _) ->
            val failures = lesson.failures.joinToString("") { "\nDid not work: $it" }
            "Earlier task: ${lesson.task}\n${lesson.steps.joinToString("\n")}$failures"
        }
    }

    /** The tasks this person asks for most. */
    fun favourites(count: Int): List<String> =
        known.sortedWith(compareByDescending<Lesson> { it.uses }.thenByDescending { it.lastUse }).map { it.task }.filter { it.length <= MAX_SHORT_TASK }.take(count)

    @Synchronized
    fun forget() = save(emptyList())

    private fun save(lessons: List<Lesson>) {
        known = lessons
        val list = lessons.map {
            JSONObject().put("task", it.task).put("steps", JSONArray(it.steps)).put("failures", JSONArray(it.failures))
                .put("uses", it.uses).put("lastUse", it.lastUse)
        }
        runCatching {
            val whole = File(file.path + ".new").apply { writeText(JSONArray(list).toString()) }
            whole.renameTo(file)
        }
    }

    private fun parse(text: String): List<Lesson> = JSONArray(text).let { list ->
        (0 until list.length()).map(list::getJSONObject).map {
            Lesson(it.getString("task"), it.getJSONArray("steps").texts(), it.getJSONArray("failures").texts(), it.getInt("uses"), it.getLong("lastUse"))
        }
    }

    private fun JSONArray.texts() = (0 until length()).map(::getString)

    private companion object {
        const val MAX_LESSONS = 100
        const val MAX_STEPS = 25
        const val MAX_FAILURES = 3
        const val MAX_HINTS = 2
        const val MAX_SHORT_TASK = 60
        const val SAME = 0.8
        const val SIMILAR = 0.4
        const val HINT = "\n\nNotes from earlier tasks on this phone. When one fits, send all its steps in one answer, " +
            "with the names, numbers and texts of the new task. The ids are 0 because numbers change: the label is enough.\n\n"
    }
}

/** How much two tasks have in common, from 0 to 1. Numbers count as equal: "15 x 17" and "23 x 19" are the same kind of task. */
fun likeness(first: String, second: String): Double {
    val a = first.words()
    val b = second.words()
    return if (a.isEmpty() || b.isEmpty()) 0.0 else a.intersect(b).size / a.union(b).size.toDouble()
}

private fun String.words() = lowercase().replace(NUMBER, "#").split(NOT_WORD).filter(String::isNotEmpty).toSet()

/** The step as the AI can use it again, or null for steps that only looked around. */
fun ToolCall.asLesson(): String? {
    val given = input ?: return null
    if (name in ONLY_LOOKING) return null
    val copy = JSONObject(given.toString())
    if (copy.has("id")) copy.put("id", 0)
    copy.optJSONArray("elements")?.let { list -> (0 until list.length()).forEach { list.optJSONObject(it)?.put("id", 0) } }
    return "$name $copy"
}

private val ONLY_LOOKING = setOf("look", "wait", "ask_user", "hand_over", "finish")
private val NUMBER = Regex("[\\p{N}][\\p{N}.,:]*")
private val NOT_WORD = Regex("[^\\p{L}\\p{M}#]+")
