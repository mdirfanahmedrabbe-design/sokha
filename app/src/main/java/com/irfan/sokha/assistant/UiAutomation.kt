package com.irfan.sokha.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.irfan.sokha.permissions.AppPermissionGate
import com.irfan.sokha.service.SokhaAccessibilityService

/** Small view of one accessibility node, with an id that is valid only for the last snapshot. */
data class UiNode(
    val id: Int,
    val text: String,
    val desc: String,
    val className: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
)

data class ScreenSnapshot(val packageName: String, val nodes: List<UiNode>)

/** Constants mirroring AccessibilityService global actions so callers do not need the service. */
object AccessibilityGlobal {
    const val BACK = AccessibilityService.GLOBAL_ACTION_BACK
    const val HOME = AccessibilityService.GLOBAL_ACTION_HOME
    const val RECENTS = AccessibilityService.GLOBAL_ACTION_RECENTS
    const val NOTIFICATIONS = AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
    const val QUICK_SETTINGS = AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
}

/**
 * Reads and controls the screen through the accessibility service, on demand only.
 * Nothing is cached or scanned in the background, which keeps memory and battery use low.
 */
object UiAutomation {
    private const val MAX_NODES = 90
    private const val MAX_TEXT = 4000

    @Volatile
    private var last: ScreenSnapshot = ScreenSnapshot("", emptyList())

    private fun service(): AccessibilityService? = SokhaAccessibilityService.instance

    fun isEnabled(): Boolean = service() != null

    /** Drops the last snapshot and recycles nodes. Called on low memory, trim and session end. */
    fun release() {
        last = ScreenSnapshot("", emptyList())
    }

    @Suppress("DEPRECATION")
    private fun recycleNodes(nodes: List<AccessibilityNodeInfo>) {
        for (n in nodes) {
            try { n.recycle() } catch (e: Exception) { }
        }
    }

    private fun collect(root: AccessibilityNodeInfo, out: MutableList<AccessibilityNodeInfo>, depth: Int) {
        if (out.size >= MAX_NODES || depth > 40) return
        out.add(root)
        val count = root.childCount
        for (i in 0 until count) {
            if (out.size >= MAX_NODES) break
            val child = try { root.getChild(i) } catch (e: Exception) { null } ?: continue
            collect(child, out, depth + 1)
        }
    }

    private fun nodeText(n: AccessibilityNodeInfo): String {
        val t = n.text?.toString()?.trim().orEmpty()
        if (t.isNotEmpty()) return t
        return n.contentDescription?.toString()?.trim().orEmpty()
    }

    /** Takes a fresh snapshot of the active window and stores it for later id-based actions. */
    fun snapshot(): ScreenSnapshot? {
        val svc = service() ?: return null
        val root = try { svc.rootInActiveWindow } catch (e: Exception) { null } ?: return null
        val pkg = root.packageName?.toString().orEmpty()
        val gate = AppPermissionGate.isAllowed
        if (gate != null && pkg.isNotBlank() && !gate(pkg)) return null
        val all = ArrayList<AccessibilityNodeInfo>(MAX_NODES)
        try { collect(root, all, 0) } catch (e: Exception) { /* partial ok */ }
        val nodes = ArrayList<UiNode>(all.size)
        for ((index, n) in all.withIndex()) {
            val text = n.text?.toString()?.trim().orEmpty()
            val desc = n.contentDescription?.toString()?.trim().orEmpty()
            val cls = n.className?.toString().orEmpty()
            val editable = try { n.isEditable } catch (e: Exception) { false } || cls.contains("EditText", true)
            val clickable = try { n.isClickable } catch (e: Exception) { false }
            val scrollable = try { n.isScrollable } catch (e: Exception) { false }
            if (text.isEmpty() && desc.isEmpty() && !clickable && !editable && !scrollable) continue
            nodes.add(UiNode(index, text.take(160), desc.take(120), cls.substringAfterLast('.'), clickable || editable, editable, scrollable))
        }
        val snap = ScreenSnapshot(root.packageName?.toString().orEmpty(), nodes)
        last = snap
        // The tree is only needed for this snapshot; release the platform node objects now.
        recycleNodes(all)
        return snap
    }

    /** Text summary for the AI, e.g. [12] "Send" (button, tap). */
    fun screenContext(): String {
        val snap = snapshot() ?: return ""
        if (snap.nodes.isEmpty()) return ""
        val sb = StringBuilder()
        sb.append("Package: ").append(snap.packageName).append('\n')
        for (n in snap.nodes) {
            val label = when {
                n.text.isNotEmpty() && n.desc.isNotEmpty() && n.desc != n.text -> "${n.text} / ${n.desc}"
                n.text.isNotEmpty() -> n.text
                n.desc.isNotEmpty() -> n.desc
                else -> "(no label)"
            }
            val kind = when {
                n.editable -> "text field"
                n.scrollable -> "scrollable"
                n.clickable -> "tap"
                else -> "item"
            }
            val line = "[${n.id}] \"$label\" ($kind)\n"
            if (sb.length + line.length > MAX_TEXT) break
            sb.append(line)
        }
        return sb.toString().trim()
    }

    /** Readable screen text for the offline "read the screen" command. */
    fun readableScreenText(): String {
        val snap = snapshot() ?: return ""
        val seen = LinkedHashSet<String>()
        for (n in snap.nodes) {
            if (n.editable) continue
            val t = n.text.ifBlank { n.desc }
            if (t.isNotBlank() && t.length > 1) seen.add(t)
        }
        return seen.joinToString(". ").take(2500)
    }

    fun lastTextForId(id: Int): String {
        val n = last.nodes.firstOrNull { it.id == id } ?: return ""
        return n.text.ifBlank { n.desc }
    }

    private fun allNodes(): List<AccessibilityNodeInfo> {
        val svc = service() ?: return emptyList()
        val root = try { svc.rootInActiveWindow } catch (e: Exception) { null } ?: return emptyList()
        val pkg = root.packageName?.toString().orEmpty()
        val gate = AppPermissionGate.isAllowed
        if (gate != null && pkg.isNotBlank() && !gate(pkg)) return emptyList()
        val out = ArrayList<AccessibilityNodeInfo>(MAX_NODES)
        try { collect(root, out, 0) } catch (e: Exception) { }
        return out
    }

    private fun clickSelfOrParent(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        var depth = 0
        while (n != null && depth < 6) {
            val clickable = try { n.isClickable } catch (e: Exception) { false }
            if (clickable) {
                val ok = try { n.performAction(AccessibilityNodeInfo.ACTION_CLICK) } catch (e: Exception) { false }
                if (ok) return true
            }
            n = try { n.parent } catch (e: Exception) { null }
            depth++
        }
        return false
    }

    private fun gestureTap(node: AccessibilityNodeInfo): Boolean {
        val svc = service() ?: return false
        val r = Rect()
        try { node.getBoundsInScreen(r) } catch (e: Exception) { return false }
        if (r.width() <= 0 || r.height() <= 0) return false
        val path = Path().apply { moveTo(r.centerX().toFloat(), r.centerY().toFloat()) }
        val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 60)).build()
        return try { svc.dispatchGesture(gesture, null, null) } catch (e: Exception) { false }
    }

    @Suppress("DEPRECATION")
    fun tapNodeById(id: Int): Boolean {
        val all = allNodes()
        val n = all.getOrNull(id)
        val ok = if (n != null) clickSelfOrParent(n) || gestureTap(n) else false
        recycleNodes(all)
        return ok
    }

    private fun normalize(s: String): String = OfflineCommandParser.normalize(s)

    /** Finds the best matching node for [text] and taps it. */
    fun tapText(text: String): Boolean {
        val wanted = normalize(text)
        if (wanted.isEmpty()) return false
        val all = allNodes()
        if (all.isEmpty()) return false
        var best: AccessibilityNodeInfo? = null
        var bestScore = 0
        for (n in all) {
            val t = normalize(nodeText(n))
            if (t.isEmpty()) continue
            var score = 0
            if (t == wanted) score = 6
            else if (t.startsWith(wanted) || t.endsWith(wanted)) score = 4
            else if (t.contains(wanted)) score = 3
            else if (wanted.contains(t) && t.length >= 2) score = 2
            if (score == 0) continue
            val clickable = try { n.isClickable } catch (e: Exception) { false }
            if (clickable) score += 2
            val editable = try { n.isEditable } catch (e: Exception) { false }
            if (editable) score -= 3
            if (score > bestScore) { bestScore = score; best = n }
        }
        val target = best
        val ok = if (target != null) clickSelfOrParent(target) || gestureTap(target) else false
        recycleNodes(all)
        return ok
    }

    @Suppress("DEPRECATION")
    fun setTextById(id: Int, text: String): Boolean {
        val all = allNodes()
        val n = all.getOrNull(id)
        val ok = if (n != null) setText(n, text) else false
        recycleNodes(all)
        return ok
    }

    private fun setText(node: AccessibilityNodeInfo, text: String): Boolean {
        // Never type into password fields: Sokha does not touch passwords or logins.
        val isPassword = try { node.isPassword } catch (e: Exception) { false }
        if (isPassword) return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val ok = try { node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) } catch (e: Exception) { false }
        if (ok) return true
        // fallback: focus then paste
        return try {
            node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        } catch (e: Exception) { false }
    }

    @Suppress("DEPRECATION")
    fun typeIntoFocused(text: String): Boolean {
        val svc = service() ?: return false
        val focused = try { svc.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) } catch (e: Exception) { null }
        if (focused != null) {
            val editable = try { focused.isEditable } catch (e: Exception) { false }
            if (editable) {
                val existing = focused.text?.toString().orEmpty()
                val ok = setText(focused, existing + text)
                try { focused.recycle() } catch (e: Exception) { }
                return ok
            }
            try { focused.recycle() } catch (e: Exception) { }
        }
        // fallback: first editable node on screen
        val all = allNodes()
        val editable = all.firstOrNull { try { it.isEditable } catch (e: Exception) { false } }
        val ok = if (editable != null) {
            val existing = editable.text?.toString().orEmpty()
            setText(editable, existing + text)
        } else false
        recycleNodes(all)
        return ok
    }

    @Suppress("DEPRECATION")
    fun scroll(direction: String): Boolean {
        val svc = service() ?: return false
        val down = direction != "up"
        val action = if (down) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val all = allNodes()
        val scrollable = all.firstOrNull { try { it.isScrollable } catch (e: Exception) { false } }
        if (scrollable != null) {
            val ok = try { scrollable.performAction(action) } catch (e: Exception) { false }
            if (ok) {
                recycleNodes(all)
                return true
            }
        }
        recycleNodes(all)
        // gesture fallback: swipe
        val dm = svc.resources.displayMetrics
        val w = dm.widthPixels.toFloat()
        val h = dm.heightPixels.toFloat()
        val path = Path()
        if (down) {
            path.moveTo(w * 0.5f, h * 0.72f)
            path.lineTo(w * 0.5f, h * 0.28f)
        } else {
            path.moveTo(w * 0.5f, h * 0.28f)
            path.lineTo(w * 0.5f, h * 0.72f)
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 280))
            .build()
        return try { svc.dispatchGesture(gesture, null, null) } catch (e: Exception) { false }
    }

    fun isCaptchaScreen(): Boolean {
        val snap = last
        val text = (snap.nodes.map { it.text + " " + it.desc }).joinToString(" ").lowercase()
        return text.contains("captcha") || text.contains("i'm not a robot") || text.contains("i am not a robot") || text.contains("verify you are human") || text.contains("ক্যাপচা")
    }

    fun global(action: Int): Boolean {
        val svc = service() ?: return false
        return try { svc.performGlobalAction(action) } catch (e: Exception) { false }
    }
}