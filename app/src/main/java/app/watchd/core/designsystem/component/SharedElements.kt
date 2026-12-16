package app.watchd.core.designsystem.component

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/** The app-wide [SharedTransitionScope], provided by the root around the NavHost. */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The current destination's [AnimatedVisibilityScope], provided by each NavHost entry. */
val LocalNavAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/** Stable key so a poster on any list morphs into the poster on the title page. */
fun posterKey(type: String, id: Long): String = "poster-$type-$id"

fun animeCoverKey(aniListId: Long): String = "anime-cover-$aniListId"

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
