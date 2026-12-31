package com.sharmadhiraj.giko.helper

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Point
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.concurrent.thread
import org.json.JSONObject

/** Everything the helper can do to the phone. Commands run one at a time. */
class PhoneControl {
    private class Session(bridge: Bridge?, isOnScreen: Boolean) {
        val screen = if (isOnScreen) MainScreen() else HiddenScreen()
        val reader = runCatching { ScreenReader(screen.id, bridge) }.onFailure { screen.release() }.getOrThrow()
        val touch = Touch(screen.id)
    }

    @Volatile
    private var session: Session? = null

    @Volatile
    private var lastUse = 0L

    @Synchronized
    fun open(bridge: Bridge?, isOnScreen: Boolean): String {
        close()
        val opened = Session(bridge, isOnScreen).also { session = it }
        closeWhenForgotten(opened)
        return "${opened.screen.width}x${opened.screen.height}"
    }

    @Synchronized
    fun rest() {
        session?.screen?.rest()
    }

    @Synchronized
    fun close() {
        session?.run {
            reader.disconnect()
            screen.release()
        }
        session = null
    }

    @Synchronized
    fun launch(component: String): String = withSession {
        reader.expectAnyPage()
        val name = requireNotNull(ComponentName.unflattenFromString(component)) { "Bad app name $component" }
        start(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(name), name.packageName)
    }

    @Synchronized
    fun openLink(uri: String): String = withSession {
        val link = Uri.parse(uri)
        require(link.scheme?.lowercase() in SAFE_SCHEMES) { "Links of type ${link.scheme} are not allowed" }
        reader.expectNewPage()
        start(Intent(Intent.ACTION_VIEW, link))
    }

    @Synchronized
    fun readPage(find: String): String = withSession { reader.pageText(find) }

    @Synchronized
    fun read(): String = withSession { stillScreen() }

    @Synchronized
    fun describe(id: Int, label: String): String = withSession {
        val element = reader.find(id, label)
        val middle = (element.target as? ViewTarget)?.fresh()?.bounds() ?: Rect()
        JSONObject().put("id", element.id).put("label", element.label).put("line", element.line).put("x", middle.centerX()).put("y", middle.centerY()).toString()
    }

    /** A quick tap does not wait for the screen, for keys pressed one after another. */
    @Synchronized
    fun tap(id: Int, long: Boolean, quick: Boolean): String = withSession {
        when (val target = reader.element(id).target) {
            is WebTarget -> target.reader.tap(target.page, target.id, long)
            is ViewTarget -> tapMiddle(target.fresh(), if (long) LONG_PRESS_MILLIS else TAP_MILLIS)
        }
        if (quick) "" else reaction()
    }

    /** What a tap at this spot would hit, as far as it can be read. */
    @Synchronized
    fun describeSpot(x: Int, y: Int): String = withSession {
        val spot = spotAt(x, y)
        reader.read()
        val element = reader.elementAt(spot.x, spot.y)
        JSONObject().put("label", element?.label.orEmpty()).put("line", element?.line.orEmpty()).toString()
    }

    /** For screens that only make sense as a picture. The position is in thousandths of the screen. */
    @Synchronized
    fun tapAt(x: Int, y: Int): String = withSession {
        val spot = spotAt(x, y)
        tapSpot(spot.x.toFloat(), spot.y.toFloat())
        reaction()
    }

    @Synchronized
    fun type(id: Int, text: String): String = withSession {
        val element = reader.element(id)
        val target = if (reader.opensSearch(element)) openSearch(element) else element.target
        require(!target.isPassword) { PASSWORD }
        val safeText = text.trimEnd('\n', '\r')
        when (target) {
            is WebTarget -> target.reader.type(target.page, target.id, safeText)
            is ViewTarget -> typeInView(target.fresh(), safeText)
        }
        stillScreen()
    }

    @Synchronized
    fun scroll(direction: String, id: Int): String = withSession {
        if (reader.keyboardArea() != null) hideKeyboard()
        val target = if (id > 0) reader.element(id).target as? ViewTarget else null
        val area = target?.fresh()?.bounds() ?: Rect(0, 0, screen.width, screen.height)
        val near = area.top + area.height() * 0.25f
        val far = area.top + area.height() * 0.75f
        when (direction) {
            "down" -> touch.swipe(area.exactCenterX(), far, near)
            "up" -> touch.swipe(area.exactCenterX(), near, far)
            else -> throw IllegalArgumentException("Direction must be up or down")
        }
        stillScreen()
    }

    @Synchronized
    fun press(key: String): String = withSession {
        when (key) {
            "back" -> touch.key(KeyEvent.KEYCODE_BACK)
            "enter" -> touch.key(KeyEvent.KEYCODE_ENTER)
            else -> throw IllegalArgumentException("Key must be back or enter")
        }
        reaction()
    }

    fun picture(height: Int): ByteArray {
        lastUse = SystemClock.uptimeMillis()
        return checkNotNull(session) { NO_SCREEN }.screen.picture(height)
    }

    @Synchronized
    fun showToPerson() = withSession { screen.show() }

    @Synchronized
    fun hideAgain(): String = withSession {
        screen.hide()
        stillScreen()
    }

    /** Lets the app turn Wireless debugging on again after a restart, and show its floating button. */
    fun allowSettingsAccess(packageName: String) {
        require(packageName.matches(Regex("[A-Za-z0-9._]+"))) { "Bad package name" }
        ProcessBuilder("pm", "grant", packageName, "android.permission.WRITE_SECURE_SETTINGS").start().waitFor()
        ProcessBuilder("appops", "set", packageName, "SYSTEM_ALERT_WINDOW", "allow").start().waitFor()
    }

    /** Some brands let a shell in, but not touch anything until one more switch is on. */
    fun mayTouch() = ShellProcess.context.checkPermission("android.permission.INJECT_EVENTS", Process.myPid(), Process.myUid()) == PackageManager.PERMISSION_GRANTED

    private fun <T> withSession(work: Session.() -> T): T {
        lastUse = SystemClock.uptimeMillis()
        val current = checkNotNull(session) { NO_SCREEN }
        current.screen.prepare(current.touch)
        current.screen.waitForAnimations()
        return current.work().also { lastUse = SystemClock.uptimeMillis() }
    }

    private fun Session.start(intent: Intent, packageName: String? = null): String {
        val before = screen.topTask()
        val start = SystemClock.uptimeMillis()
        screen.start(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        while (true) {
            val top = screen.topTask()
            val limit = if (top == null) APP_START_MILLIS else APP_CHANGE_MILLIS
            if (top != null && (top.id != before?.id || top.packageName == packageName) || SystemClock.uptimeMillis() - start > limit) break
            SystemClock.sleep(100)
        }
        reader.waitUntilStill()
        val oldApp = before?.packageName?.takeIf { it != screen.topTask()?.packageName }
        return reader.readOnceLoaded(oldApp).also { noteTask() }
    }

    /** Some apps react late. The AI only hears that nothing changed after giving them a little longer. */
    private fun Session.reaction(): String {
        val before = reader.lastText
        val start = SystemClock.uptimeMillis()
        while (true) {
            val now = stillScreen()
            if (!reader.hasElements) return reader.readOnceLoaded().also { noteTask() }
            if (now != before || SystemClock.uptimeMillis() - start > REACTION_MILLIS) return now
        }
    }

    private fun Session.stillScreen(): String {
        reader.waitUntilStill()
        return reader.read().also { noteTask() }
    }

    private fun Session.noteTask() {
        (screen as? MainScreen)?.noteTask()
    }

    private fun Session.tapMiddle(view: AccessibilityNodeInfo, holdMillis: Long = TAP_MILLIS) {
        val middle = view.bounds()
        if (reader.keyboardArea()?.contains(middle.centerX(), middle.centerY()) == true) {
            hideKeyboard()
            check(view.refresh()) { "This element is gone. Read the screen again." }
        }
        view.bounds().let { touch.tap(it.exactCenterX(), it.exactCenterY(), holdMillis) }
    }

    private fun Session.tapSpot(x: Float, y: Float) {
        if (reader.keyboardArea()?.contains(x.toInt(), y.toInt()) == true) hideKeyboard()
        touch.tap(x, y)
    }

    private fun Session.spotAt(x: Int, y: Int): Point {
        require(x in 0..1000 && y in 0..1000) { "Positions go from 0 to 1000" }
        return Point(screen.width * x / 1000, screen.height * y / 1000)
    }

    private fun Session.hideKeyboard() {
        touch.key(KeyEvent.KEYCODE_BACK)
        reader.waitUntilStill()
    }

    private fun Session.openSearch(element: Element): Target {
        tapMiddle((element.target as ViewTarget).fresh())
        reader.waitUntilStill()
        reader.read()
        return ViewTarget(checkNotNull(reader.focusedField()) { "This opened a page without a ready field. Look for the field on the new screen." })
    }

    /** A search box may only open a page with the real field, which then has the focus. */
    private fun Session.typeInView(field: AccessibilityNodeInfo, text: String) {
        require(field.isEditable) { "Text cannot be typed here. Pick a field." }
        if (!field.isFocused) {
            tapMiddle(field)
            reader.waitUntilStill()
        }
        val target = if (field.refresh() && field.isFocused) field else reader.focusedField() ?: field
        require(!target.isPassword) { PASSWORD }
        val before = target.value()
        val takesOneCharacter = target.maxTextLength == 1
        if (!takesOneCharacter && setText(target, text) && target.hasChanged(before, text)) return
        if (!takesOneCharacter) target.selectAll()
        check(touch.keys(text.replace('\n', ' '))) { "This field did not take the text" }
    }

    /** Apps take the text a moment later, and some ignore it: those get it as key presses. */
    private fun AccessibilityNodeInfo.hasChanged(before: String, wanted: String): Boolean {
        repeat(TEXT_CHECKS) {
            if (!refresh() || value() != before || before == wanted) return true
            SystemClock.sleep(TEXT_CHECK_MILLIS)
        }
        return false
    }

    private fun AccessibilityNodeInfo.value() = if (isShowingHintText) "" else text?.toString().orEmpty()

    private fun AccessibilityNodeInfo.selectAll() = performAction(
        AccessibilityNodeInfo.ACTION_SET_SELECTION,
        Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, 0)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, value().length)
        },
    )

    private fun ViewTarget.fresh(): AccessibilityNodeInfo {
        check(node.refresh() && node.isVisibleToUser) { "This element is gone. Read the screen again." }
        return node
    }

    private fun setText(field: AccessibilityNodeInfo, text: String): Boolean {
        val value = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        return field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, value)
    }

    /** The app may crash or be closed in the middle of a task: do not leave a hidden screen running. */
    private fun closeWhenForgotten(opened: Session) = thread(isDaemon = true) {
        lastUse = SystemClock.uptimeMillis()
        while (session === opened) {
            Thread.sleep(FORGOTTEN_CHECK_MILLIS)
            if (session === opened && SystemClock.uptimeMillis() - lastUse > FORGOTTEN_MILLIS) close()
        }
    }

    private companion object {
        const val NO_SCREEN = "No task is open"
        const val PASSWORD = "This is a password field. Only the person may fill it."
        const val TEXT_CHECKS = 8
        const val TEXT_CHECK_MILLIS = 60L
        const val TAP_MILLIS = 60L
        const val LONG_PRESS_MILLIS = 700L
        const val APP_START_MILLIS = 5_000L
        const val APP_CHANGE_MILLIS = 1_500L
        const val REACTION_MILLIS = 1_500L
        const val FORGOTTEN_CHECK_MILLIS = 30_000L
        const val FORGOTTEN_MILLIS = 20 * 60_000L
        val SAFE_SCHEMES = setOf("http", "https", "geo", "tel", "mailto", "sms", "smsto", "market", "whatsapp")
    }
}
