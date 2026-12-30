package com.gojo.assistant.domain.provider

import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.ResourceProfile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainSecurityAndProviderTest {

    @Test
    fun `action policy validator enforces safe packages and sanitizes untrusted text`() {
        assertTrue(ActionPolicyValidator.isSafeAppPackageName("com.google.android.youtube"))
        assertFalse(ActionPolicyValidator.isSafeAppPackageName("com.bad; rm -rf /"))
        assertFalse(ActionPolicyValidator.isSafeAppPackageName("invalid"))

        val dirty = "Hello\u0000\u0007World"
        assertEquals("HelloWorld", ActionPolicyValidator.sanitizeUntrustedText(dirty))
        assertTrue(ActionPolicyValidator.requiresUserConfirmation(ConfirmationActionType.CLEAR_ALL_DATA))
    }

    @Test
    fun `local engine responds in requested language without fabricating cloud state`() = runTest {
        val engine = LocalGojoEngine()
        val hinglishCtx = AssistantContext(
            profile = ResourceProfile.BALANCED,
            language = GojoLanguage.HINGLISH,
            deviceSnapshot = null,
            confirmedMemories = listOf("User prefers concise answers"),
            conciseVoice = true,
        )
        val reply = engine.generateReply("hello", emptyList(), hinglishCtx).getOrThrow()
        assertTrue(reply.text.contains("GOJO"))
        assertFalse(reply.usedFallback)

        val hindiCtx = hinglishCtx.copy(language = GojoLanguage.HINDI)
        val hindiReply = engine.generateReply("नमस्ते", emptyList(), hindiCtx).getOrThrow()
        assertTrue(hindiReply.text.contains("GOJO"))
    }

    @Test
    fun `resource profiles configure expected internal flags`() {
        assertTrue(ResourceProfile.BALANCED.allowsBackgroundSync)
        assertFalse(ResourceProfile.HOLLOW_PURPLE.allowsBackgroundSync)
        assertTrue(ResourceProfile.HOLLOW_PURPLE.deferNonUrgentNotifications)
        assertTrue(ResourceProfile.ECO.reduceAnimations)
        assertFalse(ResourceProfile.ECO.allowsModelPreload)
    }
}
