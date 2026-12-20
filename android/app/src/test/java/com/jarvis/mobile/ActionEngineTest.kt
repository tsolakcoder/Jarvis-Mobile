package com.jarvis.mobile

import com.jarvis.mobile.core.actions.ActionEngine
import com.jarvis.mobile.core.actions.HandlerOutput
import com.jarvis.mobile.core.actions.PermissionCheckResult
import com.jarvis.mobile.core.model.ActionLifecycleStatus
import com.jarvis.mobile.core.model.ActionRequest
import com.jarvis.mobile.core.model.RiskLevel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionEngineTest {

    @Test
    fun lowRiskActionFollowsFullLifecycle() = runTest {
        val engine = ActionEngine(
            checkPermissions = { PermissionCheckResult(true) },
            requestConfirmation = { true }
        )
        engine.registerHandler("ping") { HandlerOutput("pong") }

        val result = engine.execute(
            ActionRequest(
                id = "1",
                actionId = "a1",
                integrationId = "sys",
                toolName = "ping",
                input = emptyMap(),
                riskLevel = RiskLevel.LOW,
                confirmationRequired = false,
                summary = "Ping test"
            )
        )

        assertEquals(ActionLifecycleStatus.COMPLETED, result.status)
        assertEquals("pong", result.message)
        assertTrue(result.verified)
        assertEquals(
            listOf(
                ActionLifecycleStatus.PENDING,
                ActionLifecycleStatus.VALIDATING,
                ActionLifecycleStatus.CHECKING_PERMISSIONS,
                ActionLifecycleStatus.EXECUTING,
                ActionLifecycleStatus.COMPLETED
            ),
            result.lifecycleTrail
        )
    }

    @Test
    fun highRiskActionCancelledWhenUserDeclines() = runTest {
        val engine = ActionEngine(
            checkPermissions = { PermissionCheckResult(true) },
            requestConfirmation = { false }
        )
        engine.registerHandler("send_email") { HandlerOutput("sent") }

        val result = engine.execute(
            ActionRequest(
                id = "2",
                actionId = "a2",
                integrationId = "gmail",
                toolName = "send_email",
                input = mapOf("body" to "hello"),
                riskLevel = RiskLevel.HIGH,
                confirmationRequired = true,
                summary = "Send email"
            )
        )

        assertEquals(ActionLifecycleStatus.CANCELLED, result.status)
        assertEquals("USER_CANCELLED", result.error)
        assertTrue(ActionLifecycleStatus.WAITING_FOR_CONFIRMATION in result.lifecycleTrail)
    }

    @Test
    fun missingPermissionBlocksExecution() = runTest {
        val engine = ActionEngine(
            checkPermissions = { PermissionCheckResult(false, listOf("RECORD_AUDIO")) },
            requestConfirmation = { true }
        )
        engine.registerHandler("listen") { HandlerOutput("listening") }

        val result = engine.execute(
            ActionRequest(
                id = "3",
                actionId = "a3",
                integrationId = "voice",
                toolName = "listen",
                input = emptyMap(),
                riskLevel = RiskLevel.LOW,
                confirmationRequired = false,
                requiredPermissions = listOf("RECORD_AUDIO"),
                summary = "Voice capture"
            )
        )

        assertEquals(ActionLifecycleStatus.FAILED, result.status)
        assertTrue(result.error?.startsWith("PERMISSION_DENIED") == true)
    }

    @Test
    fun urlAllowlistBlocksUnsafeSchemes() {
        assertTrue(ActionEngine.isSafeLaunchUrl("https://open.spotify.com"))
        assertTrue(ActionEngine.isSafeLaunchUrl("spotify:search:synthwave"))
        assertTrue(ActionEngine.isSafeLaunchUrl("mailto:test@example.com"))
        assertFalse(ActionEngine.isSafeLaunchUrl("javascript:alert(1)"))
        assertFalse(ActionEngine.isSafeLaunchUrl("file:///etc/passwd"))
    }
}
