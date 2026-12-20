package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier

/** The app-wide [SharedTransitionScope], provided by the root around the NavHost. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The current destination's [AnimatedVisibilityScope], provided by each NavHost entry. */
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Stable key so a poster on any list morphs into the poster on the title page. */
fun posterKey(type: String, id: Long): String = "poster-$type-$id"

fun animeCoverKey(aniListId: Long): String = "anime-cover-$aniListId"

/** A banner on a discover tab grows into the header of the page it opens. */
fun headerKey(type: String, id: Long): String = "header-$type-$id"

/**
 * Modifier for an element that morphs between screens (poster to title page). Falls back to a
 * no-op when there is no shared transition in scope, for example in previews and widgets.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun sharedElementModifier(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return Modifier
    val animated = LocalNavAnimatedScope.current ?: return Modifier
    return with(shared) {
        Modifier.sharedElement(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
        )
    }
}

/**
 * Remembers which poster was just tapped, so the page it opens morphs out of that exact poster.
 *
 * The same title often sits in several rails on one screen (Trending and Top 10, say), and a shared
 * element needs one key per screen. So each poster adds its rail to the key ([tap]), and the page
 * that opens [claim]s it: the tapped poster's key when it matches, or the plain key otherwise. Only
 * the UI thread touches it.
 */
object SharedOrigin {
    private var pending: Pair<String, String>? = null

    /** Called by a poster just before it opens its page. */
    fun tap(base: String, unique: String) {
        pending = base to unique
    }

    /** Called by the opened page for each of its shared keys; the next [tap] replaces the origin. */
    fun claim(base: String): String = pending?.takeIf { it.first == base }?.second ?: base
}

/** A poster that morphs into its page: the image [modifier] and a [click] that records the origin. */
class SharedPoster(val modifier: Modifier, val click: (() -> Unit) -> Unit)

/**
 * The shared element for a poster in rail [origin]. Use [SharedPoster.modifier] on the image and
 * wrap its click in [SharedPoster.click]. With [bounds] the whole container grows into its target
 * (a banner into a page header) and the contents cross-fade, instead of one image flying across.
 */
@Composable
fun sharedPoster(base: String, origin: String, bounds: Boolean = false): SharedPoster {
    val unique = if (origin.isEmpty()) base else "$base@$origin"
    val modifier = if (bounds) sharedBoundsModifier(unique) else sharedElementModifier(unique)
    return SharedPoster(modifier) { open ->
        SharedOrigin.tap(base, unique)
        open()
    }
}

/** The key a title or anime page uses for its poster, claimed once and kept across recompositions. */
@Composable
fun claimedSharedKey(base: String): String = rememberSaveable(base) {
    SharedOrigin.claim(base)
}

/** Like [sharedElementModifier], but the bounds morph and the two contents cross-fade. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun sharedBoundsModifier(key: String): Modifier {
    val shared = LocalSharedTransitionScope.current ?: return Modifier
    val animated = LocalNavAnimatedScope.current ?: return Modifier
    return with(shared) {
        Modifier.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = animated,
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        )
    }
}
