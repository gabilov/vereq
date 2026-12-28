package az.velum

import android.media.AudioManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.DialogWindowProvider
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
private fun Level(label: String, value: Float, save: (Float) -> Unit) {
    var drag by remember { mutableStateOf<Float?>(null) }
    val current = drag ?: value
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text("${(current * 100).roundToInt()}%", color = MaterialTheme.colorScheme.primary)
    }
    Slider(current, { drag = it }, modifier = Modifier.semantics { contentDescription = label },
        onValueChangeFinished = { drag?.let(save); drag = null })
}

@Composable
fun MainActivity.FeedbackPanel(opt: Preferences, audio: Audio, touch: TouchFeedback) {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.volumeControlStream = AudioManager.STREAM_MUSIC }
    val paperOn = opt[rustle] != false
    val buzzOn = opt[haptic] != false
    val level = opt[paperLevel] ?: .8f
    val strength = (opt[buzzLevel] ?: 2).coerceIn(1, 3)
    var muted by remember { mutableStateOf(audio.mediaMuted()) }
    var problem by remember { mutableIntStateOf(touch.unavailable()) }
    LaunchedEffect(audio) {
        while (true) {
            muted = audio.mediaMuted()
            delay(750)
        }
    }
    Text(s(R.string.feedback), style = MaterialTheme.typography.titleLarge)
    Toggle(R.string.sound, paperOn) { set(rustle, it) }
    if (paperOn) {
        Level(s(R.string.page_volume), level) { set(paperLevel, it) }
        Button(onClick = { audio.apply(opt); audio.turn() },
            enabled = level > 0f, modifier = Modifier.fillMaxWidth()) {
            Text(s(R.string.try_sound))
        }
        val warning = when {
            muted -> R.string.media_muted
            level == 0f -> R.string.raise_volume
            audio.error == R.string.media_muted -> 0
            else -> audio.error
        }
        Text(s(if (warning == 0) R.string.media_hint else warning),
            Modifier.padding(vertical = 6.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = if (warning == 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error)
    }
    HorizontalDivider()
    Toggle(R.string.buzz, buzzOn) { set(haptic, it) }
    if (buzzOn) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(R.string.soft, R.string.normal, R.string.strong).forEachIndexed { i, label ->
                FilterChip(strength == i + 1, { set(buzzLevel, i + 1) }, { Text(s(label), fontSize = 12.sp) })
            }
        }
        OutlinedButton(onClick = { problem = touch.pulse(strength) }, modifier = Modifier.fillMaxWidth()) {
            Text(s(R.string.try_buzz))
        }
        if (problem != 0) Text(s(problem), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
    }
    HorizontalDivider()
    Toggle(R.string.ambient, opt[ambience] == true) { set(ambience, it) }
    if (opt[ambience] == true) {
        if ((opt[scene] ?: 0) in listOf(1, 5)) Text(s(R.string.silent_scene),
            style = MaterialTheme.typography.bodySmall)
        Level(s(R.string.ambient_volume), opt[volume] ?: .35f) { set(volume, it) }
    }
}
