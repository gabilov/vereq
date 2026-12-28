package az.velum

import androidx.datastore.preferences.core.preferencesOf
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.Test

class PlaybackTest {
    @Test fun coldStartPreviewAndMute() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        ActivityScenario.launch(MainActivity::class.java).use {
            lateinit var audio: Audio
            instrumentation.runOnMainSync { audio = Audio(instrumentation.targetContext) }
            try {
                assumeFalse("Device media volume is zero", audio.mediaMuted())
                instrumentation.runOnMainSync {
                    audio.apply(preferencesOf(paperLevel to .57f))
                    audio.turn()
                }
                Thread.sleep(2200)
                var played = -1
                var error = -1
                instrumentation.runOnMainSync {
                    played = audio.played
                    error = audio.error
                }
                assertEquals("SoundPool did not start the page sample. Error $error", 1, played)
                instrumentation.runOnMainSync {
                    audio.apply(preferencesOf(rustle to false))
                    audio.turn()
                    played = audio.played
                }
                assertEquals(1, played)
            } finally {
                instrumentation.runOnMainSync { audio.close() }
            }
        }
    }
}
