package com.deep.dive.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Snapshot of visible accessible UI state at a single point in time.
 */
data class ScreenObservation(
    val packageName: String,
    val elements: List<ObservedNode>,
    val timestampMs: Long = System.currentTimeMillis()
) {
    fun toPromptSummary(maxItems: Int = 40): String = buildString {
        appendLine("Active app package: $packageName")
        if (elements.isEmpty()) {
            appendLine("Visible controls: (none exposed by this screen)")
            return@buildString
        }
        elements.take(maxItems).forEachIndexed { idx, node ->
            val tags = buildList {
                if (node.clickable) add("clickable")
                if (node.editable) add("editable")
                if (node.focused) add("focused")
                if (node.scrollable) add("scrollable")
            }.joinToString(",")
            val label = node.text.ifBlank { node.contentDescription }
            val idPart = node.viewId?.let { " id=$it" }.orEmpty()
            appendLine("${idx + 1}. [$tags] \"$label\"$idPart")
        }
    }

    fun fingerprint(): String = "$packageName|" + elements.take(15).joinToString("|") {
        "${it.text}:${it.contentDescription}:${it.focused}"
    }

    fun toSpokenSummary(maxItems: Int = 10): String {
        val texts = elements
            .map { it.text.ifBlank { it.contentDescription }.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxItems)
        return if (texts.isEmpty()) {
            "No readable text is exposed on the current screen."
        } else {
            "On screen I see: ${texts.joinToString(", ")}."
        }
    }
}

data class ObservedNode(
    val text: String,
    val contentDescription: String,
    val viewId: String?,
    val clickable: Boolean,
    val editable: Boolean,
    val focused: Boolean,
    val scrollable: Boolean
)

/**
 * Real Android AccessibilityService for DEEP-DIVE V1.
 *
 * Always queries fresh [rootInActiveWindow] nodes on each observation/action to avoid
 * stale [AccessibilityNodeInfo] references.
 */
class DeepDiveAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeInstance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg.isNotEmpty() && pkg != packageName) {
            _lastForegroundPackage.value = pkg
        }
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (activeInstance === this) activeInstance = null
        _isConnected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        _isConnected.value = false
        super.onDestroy()
    }

    fun captureScreenObservation(): ScreenObservation? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        val collected = mutableListOf<ObservedNode>()
        collectNodes(root, collected, depth = 0)
        return ScreenObservation(packageName = pkg, elements = collected)
    }

    private fun collectNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<ObservedNode>,
        depth: Int
    ) {
        if (node == null || depth > 24 || out.size >= 80) return

        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val viewId = node.viewIdResourceName?.takeIf { it.isNotBlank() }

        if (text.isNotEmpty() || desc.isNotEmpty() || node.isEditable || node.isScrollable) {
            out += ObservedNode(
                text = text,
                contentDescription = desc,
                viewId = viewId,
                clickable = node.isClickable,
                editable = node.isEditable,
                focused = node.isFocused,
                scrollable = node.isScrollable
            )
        }

        for (i in 0 until node.childCount) {
            collectNodes(node.getChild(i), out, depth + 1)
        }
    }

    fun clickByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = query.trim().lowercase()
        if (target.isEmpty()) return false

        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        flatten(root, allNodes, depth = 0)

        // Prioritize exact text/description matches, then contains matches
        val exact = allNodes.firstOrNull { node ->
            node.text?.toString()?.trim()?.lowercase() == target ||
                node.contentDescription?.toString()?.trim()?.lowercase() == target
        }
        val match = exact ?: allNodes.firstOrNull { node ->
            val t = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val d = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            t.contains(target) || d.contains(target)
        }

        return match?.let { performClickWithParentFallback(it) } ?: false
    }

    fun clickByViewId(viewId: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByViewId(viewId)
        val first = matches?.firstOrNull() ?: return false
        return performClickWithParentFallback(first)
    }

    fun typeText(text: String, targetHint: String? = null): Boolean {
        val root = rootInActiveWindow ?: return false
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        flatten(root, allNodes, depth = 0)

        val editableNodes = allNodes.filter { it.isEditable }
        if (editableNodes.isEmpty()) return false

        val targetNode = when {
            editableNodes.any { it.isFocused } -> editableNodes.first { it.isFocused }
            !targetHint.isNullOrBlank() -> {
                val hintLower = targetHint.trim().lowercase()
                editableNodes.firstOrNull { node ->
                    node.text?.toString()?.lowercase()?.contains(hintLower) == true ||
                        node.contentDescription?.toString()?.lowercase()?.contains(hintLower) == true ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            node.hintText?.toString()?.lowercase()?.contains(hintLower) == true)
                } ?: editableNodes.firstOrNull()
            }
            editableNodes.size == 1 -> editableNodes.first()
            else -> editableNodes.firstOrNull { it.isVisibleToUser }
        } ?: return false

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun pressEnter(): Boolean {
        val root = rootInActiveWindow ?: return false
        val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            focused.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        } else {
            false
        }
    }

    fun scroll(direction: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val allNodes = mutableListOf<AccessibilityNodeInfo>()
        flatten(root, allNodes, depth = 0)
        val scrollable = allNodes.firstOrNull { it.isScrollable } ?: return false
        val action = if (direction.equals("UP", ignoreCase = true)) {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }
        return scrollable.performAction(action)
    }

    suspend fun swipe(direction: String): Boolean {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat()
        val h = metrics.heightPixels.toFloat()
        val cx = w / 2f
        val cy = h / 2f

        val (startX, startY, endX, endY) = when (direction.uppercase()) {
            "LEFT" -> listOf(w * 0.8f, cy, w * 0.2f, cy)
            "RIGHT" -> listOf(w * 0.2f, cy, w * 0.8f, cy)
            "UP" -> listOf(cx, h * 0.72f, cx, h * 0.28f)
            else -> listOf(cx, h * 0.28f, cx, h * 0.72f)
        }

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
            .build()

        return suspendCancellableCoroutine { cont ->
            val dispatched = dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        if (cont.isActive) cont.resume(false)
                    }
                },
                null
            )
            if (!dispatched && cont.isActive) cont.resume(false)
        }
    }

    fun performBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    fun performHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)

    private fun performClickWithParentFallback(node: AccessibilityNodeInfo): Boolean {
        var current: AccessibilityNodeInfo? = node
        var hops = 0
        while (current != null && hops < 5) {
            if (current.isClickable && current.isEnabled) {
                return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            current = current.parent
            hops += 1
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    private fun flatten(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > 24 || out.size >= 160) return
        out += node
        for (i in 0 until node.childCount) {
            flatten(node.getChild(i), out, depth + 1)
        }
    }

    companion object {
        @Volatile
        var activeInstance: DeepDiveAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _lastForegroundPackage = MutableStateFlow("")
        val lastForegroundPackage: StateFlow<String> = _lastForegroundPackage.asStateFlow()

        /**
         * Accurately checks Android's secure Accessibility settings so the app never
         * pretends the service is enabled when it is not.
         */
        fun isEnabledInSettings(context: Context): Boolean {
            val expectedComponent = ComponentName(context, DeepDiveAccessibilityService::class.java)
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val splitter = TextUtils.SimpleStringSplitter(':').apply {
                setString(enabledServices)
            }
            while (splitter.hasNext()) {
                val componentName = ComponentName.unflattenFromString(splitter.next())
                if (componentName == expectedComponent) return true
            }
            return false
        }
    }
}
