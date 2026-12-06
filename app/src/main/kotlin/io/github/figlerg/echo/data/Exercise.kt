package io.github.figlerg.echo.data

/** The four areas on the home screen. */
enum class Category(val title: String, val hint: String) {
    HEAR("Hören", "Intervalle und Akkorde am Klang erkennen"),
    NOTES("Noten", "Vom Blatt lesen"),
    // Still FRETBOARD inside: the name is part of the saved screen state.
    FRETBOARD("Instrumente", "Gitarre, Klavier, Blockflöte"),
    THEORY("Theorie", "Rechnen und bauen"),
}

enum class Exercise(val category: Category, val title: String, val hint: String) {
    FRETBOARD(Category.FRETBOARD, "Griffbrett-Töne", "Ton nennen oder Stelle finden"),
    CHORDS(Category.FRETBOARD, "Akkorde", "Dreiklänge aus Tönen oder als Griff"),
    PIANO(Category.FRETBOARD, "Klaviertasten", "Taste benennen oder finden"),
    RECORDER(Category.FRETBOARD, "Flötengriffe", "Griff lesen oder Ton greifen"),
    SHEET(Category.NOTES, "Notenlesen", "Noten im Violinschlüssel benennen"),
    SHEET_SPEED(Category.NOTES, "Notenlesen auf Zeit", "So viele Noten wie möglich, Tempo zählt"),
    SHEET_RHYTHM(Category.NOTES, "Im Takt lesen", "Mit Notenwerten und Metronom, Timing wird bewertet"),
    INTERVALS(Category.THEORY, "Intervalle", "Halbtöne auf- und abwärts rechnen"),
    SCALE(Category.THEORY, "Tonleitern", "Dur und Moll Ton für Ton bauen"),
    EAR_INTERVAL(Category.HEAR, "Intervalle hören", "Zwei Töne: welcher Abstand?"),
    EAR_QUALITY(Category.HEAR, "Dur oder Moll", "Dreiklang hören und einordnen"),
    EAR_CHORD(Category.HEAR, "Akkordtyp hören", "Dur, Moll, vermindert, übermäßig"),
    EAR_PITCH(Category.HEAR, "Ton erraten", "Einen einzelnen Ton benennen"),
    ;

    companion object {
        fun of(category: Category): List<Exercise> = entries.filter { it.category == category }
    }
}
