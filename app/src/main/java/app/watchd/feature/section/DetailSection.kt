package app.watchd.feature.section

/**
 * The rows of a title, anime or manga page that open on their own page from the arrow next to
 * their title. [arrowFrom] is how many items a row needs before the arrow shows: below it, the
 * row already fits (or nearly fits) on screen.
 */
enum class DetailSection(val arrowFrom: Int) {
    Videos(2),
    Cast(5),
    Crew(4),
    Studios(3),
    Seasons(4),
    Similar(4),
    Characters(4),
    Relations(4),
    Recommendations(4),
    ;

    fun worthOpening(count: Int): Boolean = count >= arrowFrom
}
