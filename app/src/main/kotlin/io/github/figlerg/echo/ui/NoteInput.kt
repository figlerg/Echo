package io.github.figlerg.echo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.figlerg.echo.data.InputMode
import io.github.figlerg.echo.theory.EnteredNote
import io.github.figlerg.echo.theory.Guitar
import io.github.figlerg.echo.theory.Notation
import io.github.figlerg.echo.theory.NoteNames
import io.github.figlerg.echo.theory.PitchClass
import io.github.figlerg.echo.theory.Spelling

enum class InputState {
    /** Waiting for an answer (also after a wrong one: trying again is just answering again). */
    ACCEPTING,

    /** Answer given, the screen moves on by itself. */
    LOCKED,

    /** Solution shown, the user moves on with "Weiter". */
    CONTINUE,
}

/**
 * Free text, piano keys, a fretboard in first position or recorder fingerings. [mode] is the
 * saved setting, so a switch here sticks across questions, screens and restarts. Where the
 * fretboard would give the answer away ([allowGuitar] = false) the keys stand in for it, and
 * where the keys would ([allowKeys] = false) the text field. The
 * recorder only fingers a few notes, so screens opt in with [allowRecorder] where every
 * question is playable on it.
 */
@Composable
fun NoteInput(
    notation: Notation,
    mode: InputMode,
    onModeChange: (InputMode) -> Unit,
    state: InputState,
    onNote: (EnteredNote) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    allowGuitar: Boolean = true,
    allowKeys: Boolean = true,
    allowRecorder: Boolean = false,
    guitarMarks: List<FretMark> = emptyList(),
    onUnreadable: () -> Unit = {},
    hideKeyLabels: Boolean = false,
    showStringNames: Boolean = true,
) {
    val fallback = if (allowKeys) InputMode.KEYS else InputMode.TEXT
    val effective = when {
        mode == InputMode.KEYS && !allowKeys -> InputMode.TEXT
        mode == InputMode.GUITAR && !allowGuitar -> fallback
        mode == InputMode.RECORDER && !allowRecorder -> fallback
        else -> mode
    }
    Column(modifier.fillMaxWidth()) {
        ModeSwitch(effective, allowGuitar, allowKeys, allowRecorder, onModeChange)
        when (effective) {
            InputMode.TEXT -> TextNoteInput(notation, state, onNote, onContinue, onUnreadable)
            InputMode.KEYS -> ContinueOr(state, onContinue, KEY_HEIGHT * 2 + KEY_GAP) {
                PianoKeys(notation, enabled = state == InputState.ACCEPTING, hideLabels = hideKeyLabels) { onNote(EnteredNote(it)) }
            }
            InputMode.GUITAR -> ContinueOr(state, onContinue, GUITAR_KEYS_HEIGHT) {
                GuitarKeys(
                    notation = notation,
                    enabled = state == InputState.ACCEPTING,
                    marks = guitarMarks,
                    showStringNames = showStringNames,
                    onTap = { onNote(EnteredNote(Guitar.pitchAt(it), position = it)) },
                )
            }
            InputMode.RECORDER -> ContinueOr(state, onContinue, RECORDER_INPUT_HEIGHT) {
                RecorderInput(
                    enabled = state == InputState.ACCEPTING,
                    // No spelling: like the keys, a fingering knows the pitch, not its name.
                    onNote = { onNote(EnteredNote(it.pitchClass, writtenMidi = it.writtenMidi)) },
                    onUnknown = onUnreadable,
                )
            }
        }
    }
}

@Composable
private fun ModeSwitch(
    current: InputMode,
    allowGuitar: Boolean,
    allowKeys: Boolean,
    allowRecorder: Boolean,
    onModeChange: (InputMode) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        for (mode in InputMode.entries) {
            if (mode == InputMode.KEYS && !allowKeys) continue
            if (mode == InputMode.GUITAR && !allowGuitar) continue
            if (mode == InputMode.RECORDER && !allowRecorder) continue
            val selected = mode == current
            TextButton(
                onClick = { onModeChange(mode) },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(
                    when (mode) {
                        InputMode.TEXT -> "Text"
                        InputMode.KEYS -> "Tasten"
                        InputMode.GUITAR -> "Gitarre"
                        InputMode.RECORDER -> "Flöte"
                    },
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** Keeps the input's height and puts a big "Weiter" where the thumb already is. */
@Composable
private fun ContinueOr(state: InputState, onContinue: () -> Unit, height: Dp, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height)) {
        if (state == InputState.CONTINUE) {
            Button(onClick = onContinue, modifier = Modifier.fillMaxSize()) {
                Text("Weiter", style = MaterialTheme.typography.titleLarge)
            }
        } else {
            content()
        }
    }
}

@Composable
private fun ColumnScope.TextNoteInput(
    notation: Notation,
    state: InputState,
    onNote: (EnteredNote) -> Unit,
    onContinue: () -> Unit,
    onUnreadable: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var unreadable by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun submit() {
        when (state) {
            InputState.LOCKED -> return
            InputState.CONTINUE -> onContinue()
            InputState.ACCEPTING -> {
                val note = EnteredNote.fromText(text, notation)
                if (note == null) {
                    if (text.isNotBlank()) {
                        unreadable = true
                        onUnreadable()
                    }
                } else {
                    text = ""
                    onNote(note)
                }
            }
        }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        // The field stays enabled between questions so the soft keyboard does not close.
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                unreadable = false
            },
            modifier = Modifier.weight(1f).focusRequester(focus),
            singleLine = true,
            isError = unreadable,
            placeholder = { Text("Ton") },
            supportingText = { if (unreadable) Text("Unbekannter Ton") },
            textStyle = MaterialTheme.typography.headlineSmall,
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = ::submit,
            enabled = state != InputState.LOCKED,
            modifier = Modifier.height(56.dp),
        ) {
            Text(if (state == InputState.CONTINUE) "Weiter" else "OK")
        }
    }
}

private val KEY_HEIGHT = 56.dp
private val KEY_GAP = 6.dp

/**
 * Two rows laid out like a piano: black keys sit between the white keys they belong to.
 * Weights are in units of one white key (7 in total per row).
 */
@Composable
private fun PianoKeys(notation: Notation, enabled: Boolean, hideLabels: Boolean, onNote: (PitchClass) -> Unit) {
    val whites = listOf(0, 2, 4, 5, 7, 9, 11).map(PitchClass::of)
    Column(Modifier.alpha(if (enabled) 1f else 0.5f), verticalArrangement = Arrangement.spacedBy(KEY_GAP)) {
        Row(Modifier.fillMaxWidth().height(KEY_HEIGHT)) {
            Gap(0.55f)
            BlackKey(1, notation, enabled, hideLabels, onNote)
            Gap(0.1f)
            BlackKey(3, notation, enabled, hideLabels, onNote)
            Gap(1.1f)
            BlackKey(6, notation, enabled, hideLabels, onNote)
            Gap(0.1f)
            BlackKey(8, notation, enabled, hideLabels, onNote)
            Gap(0.1f)
            BlackKey(10, notation, enabled, hideLabels, onNote)
            Gap(0.55f)
        }
        Row(Modifier.fillMaxWidth().height(KEY_HEIGHT), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            whites.forEach { pitch ->
                Key(
                    onClick = { onNote(pitch) },
                    enabled = enabled,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                ) {
                    if (!hideLabels) {
                        Text(
                            NoteNames.name(pitch, notation, Spelling.SHARP),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Gap(weight: Float) = Spacer(Modifier.weight(weight))

@Composable
private fun RowScope.BlackKey(semitone: Int, notation: Notation, enabled: Boolean, hideLabels: Boolean, onNote: (PitchClass) -> Unit) {
    val pitch = PitchClass.of(semitone)
    Key(
        onClick = { onNote(pitch) },
        enabled = enabled,
        color = Color(0xFF1C1B1F),
        contentColor = Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.weight(0.9f),
    ) {
        if (!hideLabels) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(NoteNames.name(pitch, notation, Spelling.SHARP), style = MaterialTheme.typography.titleSmall)
                Text(NoteNames.name(pitch, notation, Spelling.FLAT), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun Key(
    onClick: () -> Unit,
    enabled: Boolean,
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = color,
        contentColor = contentColor,
        border = border,
        modifier = modifier.fillMaxHeight(),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}
