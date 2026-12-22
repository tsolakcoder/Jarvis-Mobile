package com.jarvis.mobile.core.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.jarvis.mobile.core.security.SecureCredentialStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional, OFF-by-default Android Accessibility Service for user-requested multi-step UI tasks.
 *
 * Security & privacy guardrails:
 * - Never logs or persists screen contents in the background.
 * - Blocks password fields and sensitive finance / password-manager apps.
 * - Exposes an instant kill switch ([automationPaused]).
 * - Only acts when explicitly invoked by a user command through the Action Engine.
 */
class JarvisAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no background logging or scraping.
        // We only inspect the active window on demand when the user issues a command.
    }

    override fun onInterrupt() {
        // No continuous feedback to interrupt.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
            _connected.value = false
        }
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            _connected.value = false
        }
        super.onDestroy()
    }

    private fun activeRootGuarded(): Result<AccessibilityNodeInfo> {
        if (automationPaused) {
            return Result.failure(
                IllegalStateException("Device control is paused (Emergency Stop active). Resume it in Settings.")
            )
        }
        val root = runCatching { rootInActiveWindow }.getOrNull()
            ?: return Result.failure(
                IllegalStateException("Could not read the active screen right now. Make sure the target app is open.")
            )
        val pkg = root.packageName?.toString().orEmpty().lowercase()
        if (SENSITIVE_PACKAGE_TOKENS.any { pkg.contains(it) }) {
            return Result.failure(
                IllegalStateException("Blocked for safety: JARVIS does not automate sensitive banking, wallet, or password-manager apps ($pkg).")
            )
        }
        return Result.success(root)
    }

    private fun collectNodes(root: AccessibilityNodeInfo, maxNodes: Int = 400): List<AccessibilityNodeInfo> {
        val result = ArrayList<AccessibilityNodeInfo>(64)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && result.size < maxNodes) {
            val node = queue.removeFirst()
            result.add(node)
            val count = node.childCount
            for (i in 0 until count) {
                val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                queue.add(child)
            }
        }
        return result
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var cur = node
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable && cur.isEnabled) return cur
            cur = runCatching { cur.parent }.getOrNull()
            depth++
        }
        return null
    }

    private fun nodeMatchesLabel(node: AccessibilityNodeInfo, needle: String): Boolean {
        val text = node.text?.toString().orEmpty().lowercase()
        val desc = node.contentDescription?.toString().orEmpty().lowercase()
        return (text.isNotEmpty() && text.contains(needle)) ||
            (desc.isNotEmpty() && desc.contains(needle))
    }

    private fun tapByTextInternal(rawTarget: String): Result<String> {
        val target = rawTarget.trim()
        if (target.isEmpty()) return Result.failure(IllegalArgumentException("Missing text to tap."))
        val root = activeRootGuarded().getOrElse { return Result.failure(it) }
        val needle = target.lowercase()
        val nodes = collectNodes(root)

        val candidates = nodes.filter { !it.isPassword && nodeMatchesLabel(it, needle) }
        val exact = candidates.firstOrNull {
            it.text?.toString()?.trim()?.equals(target, ignoreCase = true) == true ||
                it.contentDescription?.toString()?.trim()?.equals(target, ignoreCase = true) == true
        }
        val best = exact ?: candidates.firstOrNull()
            ?: return Result.failure(IllegalStateException("Could not find \"$target\" on the current screen."))

        val labelLower = (best.text?.toString().orEmpty() + " " + best.contentDescription?.toString().orEmpty()).lowercase()
        if (BLOCKED_TAP_KEYWORDS.any { labelLower.contains(it) }) {
            return Result.failure(
                IllegalStateException("Blocked for safety: please tap \"$target\" manually to confirm sensitive payments or security changes.")
            )
        }

        val clickable = findClickableAncestor(best)
            ?: return Result.failure(IllegalStateException("Found \"$target\" on screen, but it is not clickable."))

        val ok = runCatching { clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK) }.getOrDefault(false)
        return if (ok) {
            Result.success("Tapped \"$target\".")
        } else {
            Result.failure(IllegalStateException("Android declined the tap action on \"$target\"."))
        }
    }

    private fun typeIntoInputInternal(text: String, targetHint: String? = null): Result<String> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Missing text to type."))
        val root = activeRootGuarded().getOrElse { return Result.failure(it) }
        val nodes = collectNodes(root)

        val editableNodes = nodes.filter { it.isEditable && it.isEnabled }
        val hintLower = targetHint?.trim()?.lowercase().orEmpty()

        val target = when {
            hintLower.isNotEmpty() -> editableNodes.firstOrNull { node ->
                val combined = listOfNotNull(
                    node.hintText?.toString(),
                    node.contentDescription?.toString(),
                    node.text?.toString()
                ).joinToString(" ").lowercase()
                combined.contains(hintLower)
            }
            else -> editableNodes.firstOrNull { it.isFocused || it.isAccessibilityFocused }
                ?: editableNodes.firstOrNull()
        } ?: return Result.failure(
            IllegalStateException("No editable text field found on screen. Open a search box or input field first.")
        )

        if (target.isPassword) {
            return Result.failure(
                IllegalStateException("Blocked for safety: JARVIS never types into password fields.")
            )
        }

        runCatching { target.performAction(AccessibilityNodeInfo.ACTION_FOCUS) }
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, clean)
        }
        val ok = runCatching { target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) }.getOrDefault(false)
        return if (ok) {
            Result.success("Typed \"$clean\".")
        } else {
            Result.failure(IllegalStateException("Could not enter text into the active input field."))
        }
    }

    private fun scrollInternal(direction: String): Result<String> {
        val root = activeRootGuarded().getOrElse { return Result.failure(it) }
        val scrollable = collectNodes(root).firstOrNull { it.isScrollable && it.isEnabled }
            ?: return Result.failure(IllegalStateException("No scrollable view found on the current screen."))

        val forward = !direction.lowercase().let { it.contains("up") || it.contains("back") || it.contains("πάνω") || it.contains("πανω") }
        val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        val ok = runCatching { scrollable.performAction(action) }.getOrDefault(false)
        return if (ok) {
            Result.success(if (forward) "Scrolled down." else "Scrolled up.")
        } else {
            Result.failure(IllegalStateException("Could not scroll further ${if (forward) "down" else "up"}."))
        }
    }

    private fun performGlobalInternal(actionName: String): Result<String> {
        if (automationPaused) {
            return Result.failure(
                IllegalStateException("Device control is paused (Emergency Stop active). Resume it in Settings.")
            )
        }
        val normalized = actionName.trim().lowercase()
        val actionId = when {
            normalized.contains("home") || normalized.contains("αρχικ") -> GLOBAL_ACTION_HOME
            normalized.contains("back") || normalized.contains("πίσω") || normalized.contains("πισω") -> GLOBAL_ACTION_BACK
            normalized.contains("recent") || normalized.contains("overview") || normalized.contains("πρόσφατ") -> GLOBAL_ACTION_RECENTS
            normalized.contains("quick") || normalized.contains("γρήγορες") -> GLOBAL_ACTION_QUICK_SETTINGS
            normalized.contains("notif") || normalized.contains("ειδοποι") -> GLOBAL_ACTION_NOTIFICATIONS
            normalized.contains("screenshot") || normalized.contains("στιγμιότυπ") -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_TAKE_SCREENSHOT
                else return Result.failure(IllegalStateException("Screenshots require Android 9 or newer."))
            }
            else -> return Result.failure(IllegalArgumentException("Unsupported navigation action: $actionName"))
        }
        val ok = runCatching { performGlobalAction(actionId) }.getOrDefault(false)
        return if (ok) Result.success("Performed global action: $normalized.")
        else Result.failure(IllegalStateException("Android declined the action: $normalized."))
    }

    private fun readScreenInternal(maxItems: Int = 20): Result<String> {
        val root = activeRootGuarded().getOrElse { return Result.failure(it) }
        val labels = collectNodes(root)
            .filter { !it.isPassword }
            .mapNotNull { node ->
                val raw = node.text?.toString()?.trim().takeIf { !it.isNullOrEmpty() }
                    ?: node.contentDescription?.toString()?.trim().takeIf { !it.isNullOrEmpty() }
                raw?.takeIf { it.length in 2..120 }
            }
            .distinct()
            .take(maxItems)

        if (labels.isEmpty()) {
            return Result.success("No readable text labels found on the current screen.")
        }
        val safeSummary = SecureCredentialStore.redactSecrets(labels.joinToString(" · "))
        return Result.success("On screen: $safeSummary")
    }

    companion object {
        @Volatile
        private var instance: JarvisAccessibilityService? = null

        @Volatile
        var automationPaused: Boolean = false

        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        private val SENSITIVE_PACKAGE_TOKENS = listOf(
            "bank", "paypal", "revolut", "wallet", "1password", "bitwarden",
            "keepass", "lastpass", "dashlane", "authenticator", "venmo", "stripe"
        )

        private val BLOCKED_TAP_KEYWORDS = listOf(
            "buy now", "pay now", "confirm payment", "place order", "transfer",
            "send money", "delete account", "factory reset"
        )

        fun isEnabled(): Boolean = instance != null

        private fun requireService(): Result<JarvisAccessibilityService> {
            val svc = instance
            return if (svc != null) {
                Result.success(svc)
            } else {
                Result.failure(
                    IllegalStateException(
                        "Device Control (Accessibility) is turned off. Enable JARVIS Mobile in Settings -> Device Control (Accessibility) first."
                    )
                )
            }
        }

        fun tapByText(target: String): Result<String> =
            requireService().fold(onSuccess = { it.tapByTextInternal(target) }, onFailure = { Result.failure(it) })

        fun typeIntoInput(text: String, targetHint: String? = null): Result<String> =
            requireService().fold(onSuccess = { it.typeIntoInputInternal(text, targetHint) }, onFailure = { Result.failure(it) })

        fun scroll(direction: String): Result<String> =
            requireService().fold(onSuccess = { it.scrollInternal(direction) }, onFailure = { Result.failure(it) })

        fun performGlobal(actionName: String): Result<String> =
            requireService().fold(onSuccess = { it.performGlobalInternal(actionName) }, onFailure = { Result.failure(it) })

        fun readVisibleSummary(maxItems: Int = 20): Result<String> =
            requireService().fold(onSuccess = { it.readScreenInternal(maxItems) }, onFailure = { Result.failure(it) })
    }
}
