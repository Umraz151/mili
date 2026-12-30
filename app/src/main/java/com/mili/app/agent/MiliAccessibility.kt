package com.mili.app.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.RequiresApi
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

data class UiElement(
    val index: Int,
    val label: String,
    val kind: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val bounds: Rect
)

object MiliAccessibility {

    @Volatile
    private var service: MiliAccessibilityService? = null

    fun attach(s: MiliAccessibilityService) {
        service = s
    }

    fun detach(s: MiliAccessibilityService) {
        if (service === s) service = null
    }

    val connected: Boolean get() = service != null

    fun currentPackage(): String? = service?.rootInActiveWindow?.packageName?.toString()

    fun collect(): List<UiElement> {
        val root = service?.rootInActiveWindow ?: return emptyList()
        val out = ArrayList<UiElement>(64)
        walk(root, out, 0)
        return out.mapIndexed { i, e -> e.copy(index = i) }
    }

    private fun walk(node: AccessibilityNodeInfo?, out: MutableList<UiElement>, depth: Int) {
        if (node == null || depth > 24 || out.size >= 160) return
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = if (text.isNotEmpty()) text else desc
        val clickable = node.isClickable
        val editable = node.isEditable
        val scrollable = node.isScrollable
        if (label.isNotEmpty() || editable) {
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() > 0 && rect.height() > 0) {
                out.add(
                    UiElement(
                        index = out.size,
                        label = label.take(160),
                        kind = kindOf(node),
                        clickable = clickable,
                        editable = editable,
                        scrollable = scrollable,
                        bounds = rect
                    )
                )
            }
        }
        for (i in 0 until node.childCount) {
            walk(node.getChild(i), out, depth + 1)
        }
    }

    private fun kindOf(node: AccessibilityNodeInfo): String {
        val cls = node.className?.toString().orEmpty()
        return when {
            node.isEditable -> "text field"
            cls.contains("Button") -> "button"
            cls.contains("Image") -> "image"
            cls.contains("CheckBox") || cls.contains("Switch") -> "toggle"
            cls.contains("EditText") -> "text field"
            node.isClickable -> "tap target"
            else -> "text"
        }
    }

    /** A compact, numbered description of what is on screen right now. */
    fun describe(): String {
        val svc = service ?: return "ACCESSIBILITY_OFF"
        val pkg = svc.rootInActiveWindow?.packageName?.toString().orEmpty()
        val elements = collect()
        if (elements.isEmpty()) return "package=$pkg\n(no readable elements on this screen)"
        val sb = StringBuilder()
        sb.append("package=").append(pkg).append('\n')
        for (e in elements) {
            sb.append('[').append(e.index).append("] ")
            sb.append('"').append(e.label).append('"')
            sb.append(" (").append(e.kind)
            if (e.clickable) sb.append(", tappable")
            if (e.scrollable) sb.append(", scrollable")
            sb.append(")\n")
        }
        return sb.toString()
    }

    fun tapPoint(x: Float, y: Float): Boolean {
        val svc = service ?: return false
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 70L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return svc.dispatchGesture(gesture, null, null)
    }

    fun tapElement(element: UiElement): Boolean {
        val svc = service ?: return false
        // Prefer the node's own click action, it is more reliable than coordinates.
        val root = svc.rootInActiveWindow
        val target = findNode(root, element) { it.isClickable }
        if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        val rect = element.bounds
        return tapPoint(rect.exactCenterX(), rect.exactCenterY())
    }

    fun typeInto(element: UiElement, text: String): Boolean {
        val svc = service ?: return false
        val root = svc.rootInActiveWindow ?: return false
        val node = findNode(root, element) { it.isEditable }
            ?: findNode(root, element) { true }
            ?: return false
        node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) return true
        // Some fields only accept text once they are tapped.
        val rect = element.bounds
        tapPoint(rect.exactCenterX(), rect.exactCenterY())
        Thread.sleep(250)
        val again = findNode(svc.rootInActiveWindow, element) { it.isEditable } ?: return false
        return again.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findNode(
        node: AccessibilityNodeInfo?,
        target: UiElement,
        extra: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        if (node == null) return null
        val rect = Rect()
        node.getBoundsInScreen(rect)
        val text = node.text?.toString()?.trim().orEmpty()
        val desc = node.contentDescription?.toString()?.trim().orEmpty()
        val label = if (text.isNotEmpty()) text else desc
        if (rect == target.bounds && label == target.label && extra(node)) return node
        for (i in 0 until node.childCount) {
            val found = findNode(node.getChild(i), target, extra)
            if (found != null) return found
        }
        return null
    }

    fun scroll(forward: Boolean): Boolean {
        val svc = service ?: return false
        val root = svc.rootInActiveWindow ?: return false
        val scrollable = findScrollable(root)
        if (scrollable != null) {
            val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            if (scrollable.performAction(action)) return true
        }
        // Fall back to a swipe in the middle of the screen.
        val dm = svc.resources.displayMetrics
        val x = dm.widthPixels / 2f
        val fromY = if (forward) dm.heightPixels * 0.72f else dm.heightPixels * 0.30f
        val toY = if (forward) dm.heightPixels * 0.30f else dm.heightPixels * 0.72f
        val path = Path().apply {
            moveTo(x, fromY)
            lineTo(x, toY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 260L)
        return svc.dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    private fun findScrollable(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val found = findScrollable(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    fun back(): Boolean = service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false

    fun home(): Boolean = service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false

    fun recents(): Boolean = service?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) ?: false

    /** JPEG of what is on screen right now, for the model's eyes. */
    suspend fun screenshot(maxDim: Int = 900, quality: Int = 60): ByteArray? {
        val svc = service ?: return null
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return takeShot(svc, maxDim, quality)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun takeShot(svc: MiliAccessibilityService, maxDim: Int, quality: Int): ByteArray? =
        suspendCancellableCoroutine { cont ->
            svc.takeScreenshot(
                Display.DEFAULT_DISPLAY,
                svc.mainExecutor,
                object : AccessibilityService.TakeScreenshotCallback {
                    override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                        try {
                            val buffer = result.hardwareBuffer
                            val bitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                            val copy = bitmap?.copy(Bitmap.Config.ARGB_8888, false)
                            buffer.close()
                            if (copy == null) {
                                cont.resume(null)
                                return
                            }
                            val scale = maxDim.toFloat() / maxOf(copy.width, copy.height)
                            val scaled = if (scale < 1f) {
                                Bitmap.createScaledBitmap(
                                    copy,
                                    (copy.width * scale).toInt().coerceAtLeast(1),
                                    (copy.height * scale).toInt().coerceAtLeast(1),
                                    true
                                )
                            } else copy
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                            cont.resume(out.toByteArray())
                        } catch (t: Throwable) {
                            cont.resume(null)
                        }
                    }

                    override fun onFailure(errorCode: Int) {
                        cont.resume(null)
                    }
                }
            )
        }
}
