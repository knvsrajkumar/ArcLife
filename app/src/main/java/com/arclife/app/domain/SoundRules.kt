package com.arclife.app.domain

/** Original tones bundled in res/raw (generated, no third-party audio). */
enum class BuiltInTone(val id: String, val label: String) {
    CHIME("arc_chime", "Chime"),
    BEEP("arc_beep", "Classic beep"),
    RISING("arc_rising", "Rising"),
    DIGITAL("arc_digital", "Digital watch"),
    SOFT_BELL("arc_soft_bell", "Soft bell");

    companion object {
        fun from(id: String?): BuiltInTone? = entries.firstOrNull { it.id == id }
    }
}

/** What plays for reminders and alarms. */
sealed interface SoundChoice {
    data object PhoneDefault : SoundChoice
    data object Silent : SoundChoice
    data class BuiltIn(val tone: BuiltInTone) : SoundChoice
    /** A sound from the phone (ringtone, alarm or notification), as a content:// uri. */
    data class Phone(val uri: String, val title: String) : SoundChoice
}

object SoundRules {
    const val CHANNEL_PREFIX = "reminders"
    val DEFAULT: SoundChoice = SoundChoice.BuiltIn(BuiltInTone.CHIME)

    fun encode(c: SoundChoice): String = when (c) {
        SoundChoice.PhoneDefault -> "default"
        SoundChoice.Silent -> "silent"
        is SoundChoice.BuiltIn -> "builtin:" + c.tone.id
        is SoundChoice.Phone -> "phone:" + c.title.replace('|', '/') + "|" + c.uri
    }

    fun decode(s: String?): SoundChoice = when {
        s == null -> DEFAULT
        s == "default" -> SoundChoice.PhoneDefault
        s == "silent" -> SoundChoice.Silent
        s.startsWith("builtin:") -> BuiltInTone.from(s.removePrefix("builtin:"))?.let { SoundChoice.BuiltIn(it) } ?: DEFAULT
        s.startsWith("phone:") -> {
            val body = s.removePrefix("phone:")
            val bar = body.indexOf('|')
            val uri = if (bar >= 0) body.substring(bar + 1) else ""
            if (uri.startsWith("content://") || uri.startsWith("android.resource://")) SoundChoice.Phone(uri, body.substring(0, maxOf(bar, 0)).ifBlank { "Phone sound" })
            else DEFAULT
        }
        else -> DEFAULT
    }

    fun label(c: SoundChoice): String = when (c) {
        SoundChoice.PhoneDefault -> "Phone's default notification sound"
        SoundChoice.Silent -> "Silent"
        is SoundChoice.BuiltIn -> c.tone.label + " (built-in)"
        is SoundChoice.Phone -> c.title
    }

    /**
     * Android fixes a channel's sound when it is created, so each sound/vibration combination gets
     * its own channel id; the old channel is deleted when the choice changes.
     */
    fun channelId(c: SoundChoice, vibrate: Boolean): String =
        CHANNEL_PREFIX + "_" + Integer.toHexString((encode(c) + "|" + vibrate).hashCode())
}
