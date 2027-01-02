package com.rr.proeq.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class RrProEqAnnouncement(val title: String, val body: String)

object AnnouncementCenter {
    private val mutableCurrent = MutableStateFlow<RrProEqAnnouncement?>(null)
    val current: StateFlow<RrProEqAnnouncement?> = mutableCurrent

    fun publish(title: String, body: String) {
        if (title.isNotBlank() && body.isNotBlank()) {
            mutableCurrent.value = RrProEqAnnouncement(title, body)
        }
    }

    fun clear() {
        mutableCurrent.value = null
    }
}
