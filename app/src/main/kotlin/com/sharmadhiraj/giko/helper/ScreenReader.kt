package com.sharmadhiraj.giko.helper

import android.annotation.SuppressLint
import android.app.UiAutomation
import android.graphics.Rect
import android.os.Build
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.sharmadhiraj.giko.BuildConfig
import org.json.JSONObject

/** The helper runs from the same package as the app. */
val OWN_PACKAGE: String = BuildConfig.APPLICATION_ID

fun AccessibilityNodeInfo.bounds() = Rect().also(::getBoundsInScreen)

class Element(val id: Int, val line: String, val label: String, val target: Target)

/** What a touch lands on: a view of an app, or an element of a web page. */
sealed interface Target {
    val isPassword: Boolean
}

class ViewTarget(val node: AccessibilityNodeInfo) : Target {
    override val isPassword get() = node.isPassword
}

class WebTarget(val reader: WebReader, val page: String, val id: Int, override val isPassword: Boolean) : Target

/** Turns one display into short text lines, each with an id that stays the same while the element exists. */
@SuppressLint("PrivateApi", "BlockedPrivateApi")
class ScreenReader(private val displayId: Int, private val bridge: Bridge?) {
    private val events = HandlerThread("events").apply { start() }
    private val automation: UiAutomation
    private val knownIds = HashMap<Any, Int>()
    private val webReaders = HashMap<String, WebReader?>()
    private var elements = LinkedHashMap<Int, Element>()

    /** There, notifications and this app's own button are none of the AI's business. */
    private val isPersonsScreen = displayId == Display.DEFAULT_DISPLAY
    private var hasMoreBelow = false
    private var webPageArea: Rect? = null
    private var pageIsUnreadable = false
    private var linkOpenedAt = 0L

    @Volatile
    private var lastChange = 0L

    init {
        val connectionClass = Class.forName("android.app.IUiAutomationConnection")
        val connection = Class.forName("android.app.UiAutomationConnection").getDeclaredConstructor().newInstance()
        automation = UiAutomation::class.java.getDeclaredConstructor(Looper::class.java, connectionClass)
            .apply { isAccessible = true }.newInstance(events.looper, connection)
        UiAutomation::class.java.getDeclaredMethod("connect", Int::class.java).apply { isAccessible = true }
            .invoke(automation, UiAutomation.FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES)
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        }
        automation.setOnAccessibilityEventListener { event -> if (event.isOnThisDisplay()) lastChange = SystemClock.uptimeMillis() }
    }

    /** The helper is not an app process, so Android does not limit this call there. */
    @SuppressLint("SoonBlockedPrivateApi")
    fun disconnect() {
        runCatching {
            UiAutomation::class.java.getDeclaredMethod("disconnect").apply { isAccessible = true }.invoke(automation)
        }
        webReaders.values.forEach { it?.close() }
        events.quitSafely()
    }

    /** Waits until nothing on this display has changed for a moment. */
    fun waitUntilStill() {
        val start = SystemClock.uptimeMillis()
        SystemClock.sleep(FIRST_WAIT_MILLIS)
        while (true) {
            val now = SystemClock.uptimeMillis()
            if (now - lastChange >= STILL_MILLIS || now - start >= MAX_WAIT_MILLIS) return
            SystemClock.sleep(50)
        }
    }

    fun keyboardArea(): Rect? = automation.windowsOnAllDisplays.get(displayId).orEmpty()
        .firstOrNull { it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD }?.let { Rect().also(it::getBoundsInScreen) }

    fun find(id: Int, label: String): Element = element(pickElement(elements.mapValues { it.value.label }, id, label))

    /** Looks like a search field, but only opens the page that has one. */
    fun opensSearch(element: Element) = (element.target as? ViewTarget)?.node?.let { !it.isEditable && it.isClickable } == true && SEARCH_LABEL.containsMatchIn(element.label)

    fun element(id: Int): Element =
        requireNotNull(elements[id]) { "Element $id is not on the screen any more. Use the ids from the latest screen." }

    /** The smallest thing at this spot of the display. */
    fun elementAt(x: Int, y: Int): Element? {
        val view = elements.values.mapNotNull { element -> (element.target as? ViewTarget)?.let { element to it.node.bounds() } }
            .filter { (_, area) -> area.contains(x, y) }.minByOrNull { (_, area) -> area.width() * area.height() }?.first
        val page = webPageArea?.takeIf { it.contains(x, y) } ?: return view
        val onPage = elements.values.firstNotNullOfOrNull { it.target as? WebTarget } ?: return view
        val id = onPage.reader.idAt(onPage.page, (x - page.left) / page.width().toDouble(), (y - page.top) / page.height().toDouble())
        return elements.values.find { (it.target as? WebTarget)?.id == id } ?: view
    }

    /** Android keeps a copy of what it read, and misses changes in some apps, mostly those made with Compose. */
    private fun forgetOldScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) automation.clearCache() else runCatching {
            val connection = UiAutomation::class.java.getMethod("getConnectionId").invoke(automation)
            val client = Class.forName("android.view.accessibility.AccessibilityInteractionClient")
            client.getMethod("clearCache", Int::class.java).invoke(client.getMethod("getInstance").invoke(null), connection)
        }
    }

    fun expectAnyPage() {
        linkOpenedAt = 0L
    }

    fun expectNewPage() {
        linkOpenedAt = System.currentTimeMillis()
    }

    fun focusedField(): AccessibilityNodeInfo? = automation.windowsOnAllDisplays.get(displayId).orEmpty()
        .firstNotNullOfOrNull { it.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }?.takeIf { it.isEditable }

    /** The whole text of the open web page, also what is below the screen. */
    fun pageText(find: String): String {
        val page = requireNotNull(elements.values.firstNotNullOfOrNull { it.target as? WebTarget }) { "This is not a web page. Use scroll." }
        return pickLines(page.reader.wholeText(), find)
    }

    /** After opening something: waits until there is a screen worth reading. The [oldApp] may still be visible for a moment. */
    fun readOnceLoaded(oldApp: String? = null): String {
        val start = SystemClock.uptimeMillis()
        while (true) {
            val screen = read()
            if (elements.isNotEmpty() && shownApp != oldApp || SystemClock.uptimeMillis() - start > LOAD_MILLIS) return screen
            SystemClock.sleep(200)
        }
    }

    var lastText = ""
        private set
    private var shownApp = ""
    val hasElements get() = elements.isNotEmpty()

    fun read(): String = readScreen().also { lastText = it }

    private fun readScreen(): String {
        forgetOldScreen()
        val windows = automation.windowsOnAllDisplays.get(displayId).orEmpty()
            .filter { if (isPersonsScreen) it.type == AccessibilityWindowInfo.TYPE_APPLICATION else it.type != AccessibilityWindowInfo.TYPE_INPUT_METHOD }
            .sortedByDescending { it.layer }
        val found = LinkedHashMap<Int, Element>()
        var app = ""
        hasMoreBelow = false
        webPageArea = null
        pageIsUnreadable = false
        for (window in windows) {
            val root = window.root?.takeUnless { it.packageName == OWN_PACKAGE } ?: continue
            if (app.isEmpty()) app = root.packageName?.toString().orEmpty()
            collect(root, found)
        }
        elements = found
        shownApp = app
        if (app.isEmpty()) return "The screen is empty or still loading."
        val lines = found.values.take(MAX_LINES).joinToString("\n") { it.line }.ifEmpty { "(nothing to read here)" }
        val more = if (found.size > MAX_LINES) "\n(${found.size - MAX_LINES} more not shown, scroll to see them)" else if (hasMoreBelow) "\n(the page continues below)" else ""
        val unreadable = if (pageIsUnreadable) "\n(the web page itself cannot be read as text, look at the picture)" else ""
        return "App: $app\n$lines$more$unreadable"
    }

    /** [frameLabel] names a field that has no name itself, from the labelled frame around it. */
    private fun collect(node: AccessibilityNodeInfo, found: LinkedHashMap<Int, Element>, frameLabel: String = "") {
        if (!node.isVisibleToUser) return
        if (node.isWebPage() && collectWebPage(node, found)) return
        val isFrame = node.isFieldFrame()
        val usable = !isFrame && node.isUsable()
        val label = (if (usable) node.fullLabel() else node.ownLabel()).ifEmpty { if (node.isEditable) frameLabel else "" }
        val worthShowing = !isFrame && (label.isNotEmpty() || node.isProgress() || usable && !node.isPlainHolder())
        if (worthShowing && node.hasSize()) {
            val id = knownIds.getOrPut(node) { knownIds.size + 1 }
            found[id] = Element(id, "[$id] ${node.describe(label)}", label, ViewTarget(node))
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val alreadyInLabel = usable && !node.isScrollable && !child.hasUsablePart()
            if (!alreadyInLabel) collect(child, found, if (isFrame) label else frameLabel)
        }
    }

    private fun collectWebPage(node: AccessibilityNodeInfo, found: LinkedHashMap<Int, Element>): Boolean {
        val browser = node.packageName?.toString().orEmpty()
        val reader = webReaders.getOrPut(browser) { bridge?.let { WebReader.forApp(browser, it) } }
        val snapshot = reader?.readWhenStill(linkOpenedAt)
        linkOpenedAt = 0L
        if (snapshot == null) {
            pageIsUnreadable = true
            return false
        }
        for (part in snapshot.elements) {
            val key = "${snapshot.page}:${part.getInt("id")}"
            val id = knownIds.getOrPut(key) { knownIds.size + 1 }
            val label = part.getString("label")
            found[id] = Element(
                id, "[$id] ${part.describe()}", label, WebTarget(reader, snapshot.page, part.getInt("id"), part.getBoolean("password")),
            )
        }
        hasMoreBelow = snapshot.hasMore
        webPageArea = node.bounds()
        return true
    }

    private fun JSONObject.describe(): String = buildString {
        append(getString("role"))
        if (getString("label").isNotEmpty()) append(" \"").append(getString("label")).append('"')
        val value = getString("value")
        when {
            getBoolean("password") -> append(if (getBoolean("filled")) " (password, filled)" else " (password, empty)")
            value.isNotEmpty() -> append(" = \"").append(value).append('"')
            getString("role").endsWith("field") -> append(" (empty)")
        }
        if (!isNull("checked")) append(if (getBoolean("checked")) " (on)" else " (off)")
        if (getBoolean("disabled")) append(" (disabled)")
    }

    private fun AccessibilityNodeInfo.describe(label: String): String = buildString {
        append(role())
        if (label.isNotEmpty()) append(" \"").append(label.take(MAX_LABEL)).append('"')
        if (isEditable) {
            val value = if (isShowingHintText) "" else text?.toString().orEmpty()
            when {
                isPassword -> append(if (value.isEmpty()) " (password, empty)" else " (password, filled)")
                value.isEmpty() -> append(" (empty)")
                else -> append(" = \"").append(value.take(MAX_LABEL)).append('"')
            }
        }
        if (isCheckable) append(if (isChecked) " (on)" else " (off)")
        if (isSelected) append(" (selected)")
        if (!isEnabled) append(" (disabled)")
        if (isScrollable) append(" (scrolls)")
    }

    private fun AccessibilityNodeInfo.role(): String {
        val type = className?.toString()?.substringAfterLast('.').orEmpty()
        return when {
            isEditable -> if (SEARCH_ID.containsMatchIn(viewIdResourceName?.substringAfter('/').orEmpty())) "search field" else "field"
            isProgress() -> "loading"
            type.contains("Switch") || type.contains("Toggle") -> "switch"
            type.contains("CheckBox") -> "checkbox"
            type.contains("Radio") -> "radio"
            type.contains("Spinner") -> "dropdown"
            type.contains("Button") && !type.contains("Image") -> "button"
            type.contains("Image") -> if (isClickable) "icon button" else "image"
            isScrollable -> "list"
            isClickable || isLongClickable -> "item"
            isHeading -> "heading"
            else -> "text"
        }
    }

    private fun AccessibilityNodeInfo.fullLabel(): String {
        val own = ownLabel()
        if (own.isNotEmpty() || isEditable || isScrollable) return own
        val parts = LinkedHashSet<String>()
        gatherText(this, parts)
        return parts.joinToString(", ")
    }

    private fun gatherText(node: AccessibilityNodeInfo, parts: MutableSet<String>) {
        for (index in 0 until node.childCount) {
            if (parts.size >= MAX_LABEL_PARTS) return
            val child = node.getChild(index) ?: continue
            if (!child.isVisibleToUser || child.isUsable()) continue
            val label = child.ownLabel()
            if (label.isNotEmpty()) parts += label else gatherText(child, parts)
        }
    }

    private fun AccessibilityNodeInfo.ownLabel(): String {
        val description = contentDescription?.toString().orEmpty()
        val value = if (isEditable) hintText?.toString().orEmpty() else text?.toString().orEmpty()
        return (if (isEditable) description.ifBlank { value } else value.ifBlank { description })
            .replace(WHITESPACE, " ").trim()
    }

    private fun AccessibilityNodeInfo.hasUsablePart(): Boolean =
        isUsable() || (0 until childCount).any { getChild(it)?.hasUsablePart() == true }

    /** Flutter apps often wrap a field in a labelled one that takes no text itself. */
    private fun AccessibilityNodeInfo.isFieldFrame() = isEditable && !isPassword && hasFieldInside()

    private fun AccessibilityNodeInfo.hasFieldInside(): Boolean =
        (0 until childCount).any { index -> getChild(index)?.let { it.isEditable || it.hasFieldInside() } == true }

    private fun AccessibilityNodeInfo.isPlainHolder() =
        !isEditable && !isCheckable && !isScrollable && (0 until childCount).any { getChild(it)?.hasUsablePart() == true }

    private fun AccessibilityNodeInfo.isUsable() =
        isClickable || isLongClickable || isEditable || isCheckable || isScrollable

    private fun AccessibilityNodeInfo.isWebPage() = isChromePage() || className?.endsWith("WebView") == true && childCount == 0

    /** Chrome shows its page as an empty, named frame inside this holder. */
    private fun AccessibilityNodeInfo.isChromePage() =
        childCount == 0 && !contentDescription.isNullOrEmpty() && parent?.viewIdResourceName?.endsWith("compositor_view_holder") == true

    private fun AccessibilityNodeInfo.isProgress() = className?.endsWith("ProgressBar") == true

    private fun AccessibilityNodeInfo.hasSize() = bounds().let { it.width() > 1 && it.height() > 1 }

    /** The clock and this app's own button change all the time and say nothing about the app in use. */
    private fun AccessibilityEvent.isOnThisDisplay() =
        displayId == this@ScreenReader.displayId && !(isPersonsScreen && (packageName == OWN_PACKAGE || packageName == "com.android.systemui"))

    private companion object {
        val SEARCH_LABEL = Regex("^(search|find|खोज|buscar|pesquisar|rechercher|suche|cerca|ara\\b|поиск|搜索|検索|검색)", RegexOption.IGNORE_CASE)
        val SEARCH_ID = Regex("search|query|find|url|address_bar", RegexOption.IGNORE_CASE)
        const val MAX_LINES = 140
        const val MAX_LABEL = 160
        const val MAX_LABEL_PARTS = 6
        const val LOAD_MILLIS = 8_000L
        const val FIRST_WAIT_MILLIS = 150L
        const val STILL_MILLIS = 250L
        const val MAX_WAIT_MILLIS = 1_500L
        val WHITESPACE = Regex("\\s+")
    }
}
