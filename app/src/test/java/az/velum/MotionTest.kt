package az.velum

import org.junit.Assert.*
import org.junit.Test

class MotionTest {
    @Test fun settleDoesNotOvershootEitherEdge() {
        for (i in 0..100) for (end in listOf(0f, 2f)) for (speed in listOf(-30f, -1f, 0f, 3f, 30f)) {
            val start = i / 50f
            val motion = Settle(start, end, speed)
            assertEquals(start, motion.at(0f), .00001f)
            var previous = start
            for (n in 1..120) {
                val x = motion.at(n / 120f)
                assertTrue(x in -.00001f..2.00001f)
                assertTrue((x-previous)*(end-start) >= -.00001f)
                previous = x
            }
            assertEquals(end, previous, .00001f)
        }
    }

    @Test fun flickCarriesItsSpeedAndLandsSoftly() {
        val slow = Settle(.55f, 2f, 0f)
        val fast = Settle(.55f, 2f, 4f)
        assertTrue(fast.seconds < slow.seconds)
        assertTrue(fast.at(.05f) > slow.at(.05f))
        assertEquals(4f, (fast.at(.001f)-.55f)/(.001f*fast.seconds), .02f)
        assertEquals(2f, fast.at(.999f), .00001f)
    }

    @Test fun followIsTimeBasedAndComesToRest() {
        val sixty = follow(0f, 1f, 1/60f)
        val oneTwenty = follow(follow(0f, 1f, 1/120f), 1f, 1/120f)
        assertEquals(sixty, oneTwenty, .00001f)
        var x = 0f
        repeat(16) { x = follow(x, 1f, 1/120f) }
        assertEquals(1f, x, 0f)
        assertTrue(follow(x, .2f, .01f) in .2f.. .99f)
    }
}
