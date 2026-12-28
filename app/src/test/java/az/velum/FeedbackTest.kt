package az.velum

import androidx.datastore.preferences.core.*
import org.junit.Assert.*
import org.junit.Test

class FeedbackTest {
    @Test fun defaultsAreAudibleAndAmbienceIsOff() {
        assertEquals(FeedbackOptions(.8f, 0f, 2, 0), feedbackOptions(emptyPreferences()))
    }

    @Test fun oldRoomVolumeNoLongerMutesPaper() {
        val old = preferencesOf(volume to 0f, ambience to true)
        assertEquals(.8f, feedbackOptions(old).paper, 0f)
        assertEquals(0f, feedbackOptions(old).ambient, 0f)
    }

    @Test fun togglesAreIndependent() {
        val p = mutablePreferencesOf(paperLevel to .68f, volume to .17f, ambience to true, buzzLevel to 3)
        assertEquals(FeedbackOptions(.68f, .17f, 3, 0), feedbackOptions(p))
        p[rustle] = false
        assertEquals(FeedbackOptions(0f, .17f, 3, 0), feedbackOptions(p))
        p[haptic] = false
        p[rustle] = true
        assertEquals(FeedbackOptions(.68f, .17f, 0, 0), feedbackOptions(p))
    }

    @Test fun levelsStayWithinDeviceRange() {
        val p = preferencesOf(paperLevel to 2f, volume to -.1f, ambience to true, buzzLevel to 4)
        assertEquals(FeedbackOptions(1f, 0f, 3, 0), feedbackOptions(p))
    }
}
