package com.gojo.assistant.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.gojo.assistant.ui.assist.AssistActivity

class GojoVoiceInteractionService : VoiceInteractionService()

class GojoVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession {
        return GojoVoiceInteractionSession(this)
    }
}

class GojoVoiceInteractionSession(context: Context) : VoiceInteractionSession(context) {
    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        val assistIntent = Intent(context, AssistActivity::class.java).apply {
            action = AssistActivity.ACTION_SUMMON
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(assistIntent)
        hide()
    }
}
