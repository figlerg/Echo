package io.github.figlerg.echo.audio

import io.github.figlerg.echo.theory.Recorder
import kotlinx.coroutines.flow.StateFlow

/** What the screens use to make noise; respects the "Ton abspielen" setting. */
class Sound(private val player: TonePlayer, val enabled: Boolean, private val voice: Voice = Voice.PLUCK) {

    val playing: StateFlow<Boolean> get() = player.playing

    /**
     * Where a written note sounds on the instrument the voice stands for: the soprano recorder an
     * octave above the page, the guitar (and the plain tone with it) an octave below.
     */
    fun soundingOf(writtenMidi: Int): Int = writtenMidi + if (voice == Voice.FLUTE) Recorder.SOUNDING_OFFSET else -12

    fun play(midi: Int) {
        if (enabled) player.play(midi, voice)
    }

    /** Evenly spaced notes such as a scale; the last one rings a little longer. */
    fun playSequence(midis: List<Int>, secondsEach: Double = 0.4) {
        if (!enabled) return
        player.playNotes(midis.mapIndexed { i, midi -> PlayNote(midi, i * secondsEach, if (i == midis.lastIndex) 1.0 else secondsEach) }, voice)
    }

    /** Notes with their own lengths in seconds, played back to back (a melody). */
    fun playTimed(notes: List<Pair<Int, Double>>) {
        if (!enabled) return
        var start = 0.0
        player.playNotes(
            notes.map { (midi, seconds) ->
                PlayNote(midi, start, seconds).also { start += seconds }
            },
            voice,
        )
    }

    /** All notes ring together, started one after another like a strum from low to high. */
    fun strum(midis: List<Int>) {
        if (!enabled) return
        player.playNotes(midis.sorted().mapIndexed { i, midi -> PlayNote(midi, i * STRUM_SECONDS, CHORD_SECONDS - i * STRUM_SECONDS) }, voice)
    }

    /** A short high click for the metronome. */
    fun click() {
        if (enabled) player.playNotes(listOf(PlayNote(CLICK_MIDI, 0.0, 0.05)), Voice.TONE)
    }

    fun stop() = player.stop()

    private companion object {
        const val STRUM_SECONDS = 0.05
        const val CHORD_SECONDS = 1.8
        const val CLICK_MIDI = 96
    }
}
