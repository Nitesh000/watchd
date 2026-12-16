package app.watchd.feature.continuewatching

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.watchd.R
import app.watchd.core.designsystem.component.MessageState

@Composable
fun ContinueWatchingScreen(modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        topBar = { LargeFlexibleTopAppBar(title = { Text(stringResource(R.string.continue_title)) }) }
    ) { padding ->
        MessageState(
            title = stringResource(R.string.continue_sign_in_title),
            body = stringResource(R.string.continue_sign_in_body),
            icon = Icons.Rounded.PlayCircle,
            actionLabel = stringResource(R.string.continue_sign_in_action),
            onAction = { /* Trakt sign-in arrives in the next milestone. */ },
            modifier = Modifier.fillMaxSize().padding(padding)
        )
    }
}
