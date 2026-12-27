package app.watchd.feature.credits

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.data.anime.PRODUCER_ROLE
import app.watchd.core.designsystem.component.SeeAllButton
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.Person
import coil3.compose.AsyncImage

private val PHOTO = 64.dp
private val CARD_WIDTH = 96.dp
private val LOGO_WIDTH = 72.dp
private val LOGO_HEIGHT = 40.dp

/**
 * Who made it: the key crew (tap for their page) and the studios, companies and networks behind
 * it (tap for everything else they made).
 */
@Composable
fun MadeBy(
    people: List<Person>,
    companies: List<Company>,
    onOpenPerson: (Person) -> Unit,
    onOpenCompany: (Company) -> Unit,
    modifier: Modifier = Modifier,
    /** Where to fix these credits, for "Wrong info?". */
    report: ReportSubject? = null,
    /** Open the people, or the studios, in full: an arrow beside each, when set. */
    onSeeAllPeople: (() -> Unit)? = null,
    onSeeAllCompanies: (() -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp),
        ) {
            Text(
                stringResource(R.string.credits_made_by),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f).padding(top = 8.dp),
            )
            if (report != null) WrongInfoButton(report)
            if (onSeeAllPeople != null) {
                SeeAllButton(
                    stringResource(R.string.credits_made_by),
                    onSeeAllPeople,
                    Modifier.padding(end = 8.dp, top = 8.dp),
                )
            }
        }
        if (people.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp)) {
                items(people, key = { it.id }) { person -> CrewCard(person, onOpenPerson) }
            }
        }
        if (companies.isNotEmpty()) {
            val label = stringResource(
                if (companies.any { it.kind == CompanyKind.TmdbNetwork }) {
                    R.string.credits_studios_networks
                } else {
                    R.string.credits_studios
                },
            )
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (onSeeAllCompanies != null) SeeAllButton(label, onSeeAllCompanies)
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(companies, key = { "${it.kind}-${it.id}" }) { company -> CompanyChip(company, onOpenCompany) }
            }
        }
    }
}

@Composable
private fun CrewCard(person: Person, onOpen: (Person) -> Unit) {
    Column(
        Modifier
            .width(CARD_WIDTH)
            .clip(MaterialTheme.shapes.medium)
            .clickable { onOpen(person) }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(PHOTO),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Symbols.Person, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                AsyncImage(
                    model = person.profileUrl,
                    contentDescription = person.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(PHOTO),
                )
            }
        }
        Text(
            person.name,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            person.role.orEmpty(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompanyChip(company: Company, onOpen: (Company) -> Unit) {
    Surface(
        onClick = { onOpen(company) },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        ) {
            CompanyLogo(
                company.logoUrl,
                companyIcon(company.kind, company.role),
                Modifier.size(if (company.logoUrl != null) LOGO_WIDTH else LOGO_HEIGHT, LOGO_HEIGHT),
            )
            Column {
                Text(company.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(company.roleLabel()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * A company's logo on a white tile (logos are mostly dark marks on transparent, so they stay
 * readable in dark mode), or [fallback] when it has none.
 */
@Composable
internal fun CompanyLogo(logoUrl: String?, fallback: ImageVector, modifier: Modifier = Modifier) {
    var failed by remember(logoUrl) { mutableStateOf(false) }
    val logo = logoUrl.takeUnless { failed }
    Box(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(if (logo != null) Color.White else MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (logo != null) {
            AsyncImage(
                model = logo,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            )
        } else {
            Icon(fallback, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
    }
}

internal fun companyIcon(kind: CompanyKind, role: String? = null): ImageVector = when (kind) {
    CompanyKind.TmdbNetwork -> TagSymbols.LiveTv
    CompanyKind.TmdbCompany -> TagSymbols.CorporateFare
    CompanyKind.AniListStudio -> if (role == PRODUCER_ROLE) TagSymbols.CorporateFare else TagSymbols.Animation
}

internal fun Company.roleLabel(): Int = when (kind) {
    CompanyKind.TmdbNetwork -> R.string.credits_network
    CompanyKind.TmdbCompany -> R.string.credits_production
    CompanyKind.AniListStudio -> if (role == PRODUCER_ROLE) R.string.credits_producer else R.string.credits_studio
}
