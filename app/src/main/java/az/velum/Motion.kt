package az.velum

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel


enum class Phase { Idle, Drag, Forward, Return }

class Turn {
    var phase by mutableStateOf(Phase.Idle)
    var dir = 1
    var fromTop = false
    var ready by mutableStateOf(false)
    var distance = 0f
    var tilt = 0f
    var speed = 0f
    var visualX = 0f
    var visualY = 0f
    private val changes = Channel<Unit>(Channel.CONFLATED)
    var first = CompletableDeferred<Unit>()
    var last = CompletableDeferred<Unit>()

    fun move(x: Float, y: Float) {
        distance = x
        tilt = y
        changes.trySend(Unit)
    }
    fun reset() {
        phase = Phase.Idle
        fromTop = false
        distance = 0f
        tilt = 0f
        speed = 0f
        visualX = 0f
        visualY = 0f
        ready = false
        first = CompletableDeferred()
        last = CompletableDeferred()
        changes.tryReceive()
    }

    // All high-frequency fields are plain floats owned by the main thread.
    // Only changes between interaction phases invalidate the reader layout.
    suspend fun drag(draw: (Float, Float, Boolean) -> Unit) {
        // Send the latest touch immediately when the destination becomes available.
        visualX = distance
        visualY = tilt
        draw(visualX, visualY, false)
        var previous = 0L
        while (true) {
            changes.receive()
            do {
                val time = withFrameNanos { it }
                val dt = if (previous == 0L) 1f/60 else (time - previous)*1e-9f
                previous = time
                visualX = follow(visualX, distance, dt)
                visualY = follow(visualY, tilt, dt)
                draw(visualX, visualY, false)
                changes.tryReceive()
            } while (visualX != distance || visualY != tilt)
        }
    }

    suspend fun settle(commit: Boolean, draw: (Float, Float, Boolean) -> Unit) {
        if (!ready) {
            visualX = distance
            visualY = tilt
            draw(visualX, visualY, false)
            first.await()
        }
        val motion = Settle(visualX, if (commit) 2f else 0f, speed)
        val initialY = visualY
        var elapsed = 0f
        var before = System.nanoTime() // same time base as Android Choreographer
        while (elapsed < motion.seconds) {
            val now = withFrameNanos { it }
            elapsed += ((now - before)*1e-9f).coerceIn(0f, .064f)
            before = now
            val t = (elapsed / motion.seconds).coerceIn(0f, 1f)
            visualX = motion.at(t)
            visualY = settleTilt(initialY,t)
            draw(visualX, visualY, t >= 1f)
        }
        // Keep the flat bitmap underneath until TextureView has latched the end.
        withTimeoutOrNull(100) { last.await() }
    }
}
