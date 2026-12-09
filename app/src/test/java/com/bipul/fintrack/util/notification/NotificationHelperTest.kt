package com.bipul.fintrack.util.notification

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationHelperTest {

    @Test
    fun channelConstants_areCorrectlyConfigured() {
        assertEquals("budget_alerts_channel", NotificationHelper.CHANNEL_ID)
        assertEquals("Budget Alerts", NotificationHelper.CHANNEL_NAME)
        assertEquals("High priority notification channel for category budget limit warnings and alerts", NotificationHelper.CHANNEL_DESCRIPTION)
    }
}
