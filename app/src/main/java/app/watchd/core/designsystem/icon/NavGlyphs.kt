package app.watchd.core.designsystem.icon

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.PathParser

/**
 * The bottom bar's filled tab icons, split into the parts their selection animation moves. Each
 * is a disc with the glyph cut out of it ([holes]); [refill] is drawn back in over a hole (the
 * TV's screen, the profile's head). Coordinates are the 960 viewport of the icons themselves.
 */
enum class NavGlyph { Play, Television, Tomoe, Person }

class NavGlyphParts(val disc: Path, val holes: Path, val refill: Path?)

private fun subpaths(data: String): List<String> = data.split(Regex("(?=M)")).filter { it.isNotBlank() }

private fun path(vararg parts: String): Path = PathParser().parsePathString(parts.joinToString("")).toPath().apply {
    fillType = PathFillType.EvenOdd
}

private const val PLAY_CIRCLE_FILLED =
    "M426,630L621,505Q635,496 635,480Q635,464 621,455L426,330Q411,320 395.5,328.5Q380,337 380,355L380" +
        ",605Q380,623 395.5,631.5Q411,640 426,630ZM480,880Q397,880 324,848.5Q251,817 197,763Q143,709 111." +
        "5,636Q80,563 80,480Q80,397 111.5,324Q143,251 197,197Q251,143 324,111.5Q397,80 480,80Q563,80 636," +
        "111.5Q709,143 763,197Q817,251 848.5,324Q880,397 880,480Q880,563 848.5,636Q817,709 763,763Q709,81" +
        "7 636,848.5Q563,880 480,880Z"

private const val ACCOUNT_CIRCLE_FILLED =
    "M234,684Q285,645 348,622.5Q411,600 480,600Q549,600 612,622.5Q675,645 726,684Q761,643 780.5,591Q8" +
        "00,539 800,480Q800,347 706.5,253.5Q613,160 480,160Q347,160 253.5,253.5Q160,347 160,480Q160,539 1" +
        "79.5,591Q199,643 234,684ZM480,520Q421,520 380.5,479.5Q340,439 340,380Q340,321 380.5,280.5Q421,24" +
        "0 480,240Q539,240 579.5,280.5Q620,321 620,380Q620,439 579.5,479.5Q539,520 480,520ZM480,880Q397,8" +
        "80 324,848.5Q251,817 197,763Q143,709 111.5,636Q80,563 80,480Q80,397 111.5,324Q143,251 197,197Q25" +
        "1,143 324,111.5Q397,80 480,80Q563,80 636,111.5Q709,143 763,197Q817,251 848.5,324Q880,397 880,480" +
        "Q880,563 848.5,636Q817,709 763,763Q709,817 636,848.5Q563,880 480,880Z"

fun NavGlyph.parts(): NavGlyphParts = when (this) {
    NavGlyph.Play -> subpaths(PLAY_CIRCLE_FILLED).let {
        NavGlyphParts(disc = path(it[1]), holes = path(it[0]), refill = null)
    }
    NavGlyph.Television -> subpaths(WatchdSymbols.TELEVISION_FILLED).let {
        NavGlyphParts(disc = path(it[0]), holes = path(it[1]), refill = path(it[2]))
    }
    NavGlyph.Tomoe -> subpaths(WatchdSymbols.TOMOE_FILLED).let {
        NavGlyphParts(disc = path(it[0]), holes = path(*it.drop(1).toTypedArray()), refill = null)
    }
    NavGlyph.Person -> subpaths(ACCOUNT_CIRCLE_FILLED).let {
        NavGlyphParts(disc = path(it[2]), holes = path(it[0]), refill = path(it[1]))
    }
}
