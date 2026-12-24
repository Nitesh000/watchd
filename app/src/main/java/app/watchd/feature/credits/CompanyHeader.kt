package app.watchd.feature.credits

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.credits.CompanyProfile
import app.watchd.core.designsystem.component.SkeletonBox
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.feature.title.openUrl
import java.text.NumberFormat
import java.util.Locale

private val LOGO_WIDTH = 120.dp
private val LOGO_HEIGHT = 72.dp
private const val DESCRIPTION_LINES = 4

/** The top of a company's page: logo, what and where it is, what it's part of, and links. */
@Composable
internal fun CompanyHeader(
    profile: CompanyProfile?,
    kind: CompanyKind,
    onOpenCompany: (Company) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (profile == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                SkeletonBox(Modifier.size(LOGO_WIDTH, LOGO_HEIGHT), MaterialTheme.shapes.large)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkeletonBox(Modifier.size(160.dp, 24.dp))
                    SkeletonBox(Modifier.size(120.dp, 16.dp))
                }
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            CompanyLogo(profile.logoUrl, companyIcon(kind), Modifier.size(LOGO_WIDTH, LOGO_HEIGHT))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(profile.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle(profile, kind),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        profile.description?.let { Description(it) }
        profile.parent?.let { ParentChip(it, onOpenCompany) }
        Links(profile, kind)
    }
}

@Composable
private fun subtitle(profile: CompanyProfile, kind: CompanyKind): String {
    val locale = currentLocale()
    val what = stringResource(
        when {
            kind == CompanyKind.TmdbNetwork -> R.string.credits_kind_network
            kind == CompanyKind.TmdbCompany -> R.string.credits_kind_company
            profile.animationStudio -> R.string.credits_kind_animation_studio
            else -> R.string.credits_studio
        },
    )
    val where = profile.headquarters
        ?: profile.country?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(locale) }
    val favourites = profile.favourites?.takeIf { it > 0 }?.let {
        pluralStringResource(R.plurals.credits_favourites, it, NumberFormat.getIntegerInstance(locale).format(it))
    }
    return listOfNotNull(what, where?.takeIf { it.isNotBlank() }, favourites).joinToString(" · ")
}

@Composable
private fun Description(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var overflows by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.animateContentSize().clickable(enabled = overflows || expanded) { expanded = !expanded }) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = if (expanded) Int.MAX_VALUE else DESCRIPTION_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
        )
        if (overflows || expanded) {
            Text(
                stringResource(if (expanded) R.string.credits_show_less else R.string.credits_show_more),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun ParentChip(parent: Company, onOpen: (Company) -> Unit) {
    Surface(onClick = { onOpen(parent) }, shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        ) {
            CompanyLogo(
                parent.logoUrl,
                companyIcon(parent.kind),
                Modifier.size(if (parent.logoUrl != null) 56.dp else 32.dp, 32.dp),
            )
            Text(stringResource(R.string.credits_part_of, parent.name), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Links(profile: CompanyProfile, kind: CompanyKind) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        profile.homepage?.let { url ->
            OutlinedButton(onClick = { openUrl(context, url) }, shapes = ButtonDefaults.shapes()) {
                Icon(Symbols.Language, null, Modifier.size(ButtonDefaults.IconSize))
                Text(stringResource(R.string.credits_website), Modifier.padding(start = 8.dp))
            }
        }
        WrongInfoButton(
            ReportSubject(
                profile.name,
                if (kind == CompanyKind.AniListStudio) R.string.report_source_anilist else R.string.report_source_tmdb,
                profile.sourceUrl,
            ),
        )
    }
}
