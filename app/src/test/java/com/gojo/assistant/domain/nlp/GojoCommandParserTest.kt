package com.gojo.assistant.domain.nlp

import com.gojo.assistant.domain.model.AssistantIntent
import com.gojo.assistant.domain.model.GojoLanguage
import com.gojo.assistant.domain.model.ResourceProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GojoCommandParserTest {

    @Test
    fun `detects wake phrases accurately`() {
        assertTrue(GojoCommandParser.containsWakePhrase("Hey Gojo"))
        assertTrue(GojoCommandParser.containsWakePhrase("Hey Gojo, Hollow Purple"))
        assertTrue(GojoCommandParser.containsWakePhrase("Gojo, Hollow Purple"))
        assertFalse(GojoCommandParser.containsWakePhrase("Open YouTube"))
    }

    @Test
    fun `parses Hollow Purple activation and exit commands`() {
        assertTrue(GojoCommandParser.parse("Gojo, Hollow Purple") is AssistantIntent.ActivateHollowPurple)
        assertTrue(GojoCommandParser.parse("Hey Gojo, Hollow Purple") is AssistantIntent.ActivateHollowPurple)
        assertTrue(GojoCommandParser.parse("Gojo, exit Hollow Purple") is AssistantIntent.ExitHollowPurple)
        assertTrue(GojoCommandParser.parse("hollow purple band karo") is AssistantIntent.ExitHollowPurple)
    }

    @Test
    fun `parses resource profile switching commands`() {
        val normal = GojoCommandParser.parse("Gojo, normal mode") as AssistantIntent.SwitchProfile
        assertEquals(ResourceProfile.BALANCED, normal.profile)

        val gaming = GojoCommandParser.parse("Gojo, gaming mode") as AssistantIntent.SwitchProfile
        assertEquals(ResourceProfile.GAMING, gaming.profile)

        val heavy = GojoCommandParser.parse("Gojo, heavy task mode") as AssistantIntent.SwitchProfile
        assertEquals(ResourceProfile.HEAVY_TASK, heavy.profile)

        val eco = GojoCommandParser.parse("eco mode") as AssistantIntent.SwitchProfile
        assertEquals(ResourceProfile.ECO, eco.profile)
    }

    @Test
    fun `parses English, Hindi, and Hinglish intents`() {
        assertTrue(GojoCommandParser.parse("phone kitna garam hai") is AssistantIntent.CheckDeviceStatus)
        assertTrue(GojoCommandParser.parse("बैटरी कितनी है") is AssistantIntent.CheckDeviceStatus)

        val openEng = GojoCommandParser.parse("Hey Gojo open YouTube") as AssistantIntent.OpenApp
        assertEquals("YouTube", openEng.appQuery)

        val openHinglish = GojoCommandParser.parse("Spotify kholo") as AssistantIntent.OpenApp
        assertEquals("Spotify", openHinglish.appQuery)

        val reminder = GojoCommandParser.parse("Remind me in 20 minutes to stretch") as AssistantIntent.CreateReminder
        assertEquals(20L, reminder.delayMinutes)
        assertEquals("stretch", reminder.title)

        val memory = GojoCommandParser.parse("Yaad rakhna ki exam Friday ko hai") as AssistantIntent.SaveMemory
        assertEquals("exam Friday ko hai", memory.fact)

        val generalHindi = GojoCommandParser.parse("फोटोशॉप क्या है") as AssistantIntent.GeneralQuery
        assertEquals(GojoLanguage.HINDI, generalHindi.detectedLanguage)

        val generalHinglish = GojoCommandParser.parse("bhai kaise ho") as AssistantIntent.GeneralQuery
        assertEquals(GojoLanguage.HINGLISH, generalHinglish.detectedLanguage)
    }
}
