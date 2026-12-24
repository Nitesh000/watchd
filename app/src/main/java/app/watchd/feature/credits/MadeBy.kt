package app.watchd.feature.credits

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import app.watchd.core.designsystem.icon.Symbols
import app.watchd.core.designsystem.icon.TagSymbols
import app.watchd.core.model.Company
import app.watchd.core.model.CompanyKind
import app.watchd.core.model.Person
import coil3.compose.AsyncImage

private val PHOTO = 64.dp
private val CARD_WIDTH = 96.dp
private val LOGO = 28.dp

/**
 * Who made it: the key crew (tap for their page) and the studios, companies and networks behind
 * it (tap for everything else they made).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MadeBy(
    people: List<Person>,
    companies: List<Company>,
    onOpenPerson: (Person) -> Unit,
    onOpenCompany: (Company) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.credits_made_by),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp),
        )
        if (people.isNotEmpty()) {
            LazyRow(contentPadding = PaddingValues(horizontal = 10.dp)) {
                items(people, key = { it.id }) { person -> CrewCard(person, onOpenPerson) }
            }
        }
        if (companies.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                companies.forEach { company -> CompanyChip(company, onOpenCompany) }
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
            // Logos are mostly dark marks on transparent: a light tile keeps them readable.
            Box(
                Modifier.size(LOGO + 8.dp).clip(CircleShape).background(
                    if (company.logoUrl != null) Color.White else MaterialTheme.colorScheme.primaryContainer,
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (company.logoUrl != null) {
                    AsyncImage(company.logoUrl, null, contentScale = ContentScale.Fit, modifier = Modifier.size(LOGO))
                } else {
                    Icon(
                        company.icon(),
                        null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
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

private fun Company.icon(): ImageVector = when (kind) {
    CompanyKind.TmdbNetwork -> TagSymbols.LiveTv
    CompanyKind.TmdbCompany -> TagSymbols.CorporateFare
    CompanyKind.AniListStudio -> if (role == PRODUCER_ROLE) TagSymbols.CorporateFare else TagSymbols.Animation
}

private fun Company.roleLabel(): Int = when (kind) {
    CompanyKind.TmdbNetwork -> R.string.credits_network
    CompanyKind.TmdbCompany -> R.string.credits_production
    CompanyKind.AniListStudio -> if (role == PRODUCER_ROLE) R.string.credits_producer else R.string.credits_studio
}
