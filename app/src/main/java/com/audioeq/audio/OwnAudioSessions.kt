package com.audioeq.audio

import java.util.concurrent.ConcurrentHashMap

/**
 * Audio sessions played by this app itself (hearing test tones, reference sweeps). The engine never
 * attaches its effects to them – the EQ must not process the app's own measurement sounds.
 */
object OwnAudioSessions {
    private val ids: MutableSet<Int> = ConcurrentHashMap.newKeySet()

    fun add(sessionId: Int) {
        if (sessionId > 0) ids += sessionId
    }

    fun remove(sessionId: Int) {
        ids -= sessionId
    }

    fun contains(sessionId: Int): Boolean = sessionId in ids
}
