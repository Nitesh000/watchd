package app.watchd.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.watchd.R
import app.watchd.core.backup.AutoBackup
import app.watchd.core.data.settings.BackupFrequency
import app.watchd.core.data.settings.BackupRetention
import app.watchd.core.designsystem.component.ChoiceChip
import app.watchd.core.designsystem.component.FilterSection
import app.watchd.core.designsystem.component.currentLocale
import app.watchd.core.designsystem.icon.Symbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** How often to back up, where to, when it last ran, and a button to run it now. */
@Composable
internal fun AutoBackupCard(
    ui: AutoBackupUi,
    onFrequency: (BackupFrequency) -> Unit,
    onRetention: (BackupRetention) -> Unit,
    onChooseFolder: () -> Unit,
    onBackupNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                stringResource(R.string.backup_auto_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilterSection(stringResource(R.string.backup_how_often)) {
                BackupFrequency.entries.forEach { frequency ->
                    ChoiceChip(stringResource(frequency.label()), ui.frequency == frequency, {
                        // Turning backups on without a folder asks for one first.
                        if (frequency != BackupFrequency.Off && ui.folder == null) onChooseFolder()
                        onFrequency(frequency)
                    })
                }
            }
            FilterSection(stringResource(R.string.backup_keep)) {
                BackupRetention.entries.forEach { retention ->
                    ChoiceChip(stringResource(retention.label()), ui.retention == retention, { onRetention(retention) })
                }
            }
            Text(
                stringResource(
                    if (ui.retention ==
                        BackupRetention.Forever
                    ) {
                        R.string.backup_keep_forever_summary
                    } else {
                        R.string.backup_keep_summary
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.backup_folder), style = MaterialTheme.typography.labelLarge)
                    Text(
                        ui.folder?.let(AutoBackup::folderLabel) ?: stringResource(R.string.backup_folder_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(shapes = ButtonDefaults.shapes(), onClick = onChooseFolder) {
                    Text(stringResource(if (ui.folder == null) R.string.backup_choose else R.string.backup_change))
                }
            }
            if (ui.folder != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        ui.lastBackupAt?.let { stringResource(R.string.backup_last, formatTime(it)) }
                            ?: stringResource(R.string.backup_never),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(shapes = ButtonDefaults.shapes(), onClick = onBackupNow) {
                        Icon(Symbols.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.backup_now))
                    }
                }
            }
        }
    }
}

@Composable
private fun formatTime(millis: Long): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        .withLocale(currentLocale())
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@StringRes
private fun BackupFrequency.label(): Int = when (this) {
    BackupFrequency.Off -> R.string.backup_off
    BackupFrequency.TwiceDaily -> R.string.backup_twice_daily
    BackupFrequency.Daily -> R.string.backup_daily
    BackupFrequency.Weekly -> R.string.backup_weekly
}

@StringRes
private fun BackupRetention.label(): Int = when (this) {
    BackupRetention.LastFive -> R.string.backup_keep_last_five
    BackupRetention.Week -> R.string.backup_keep_week
    BackupRetention.Month -> R.string.backup_keep_month
    BackupRetention.ThreeMonths -> R.string.backup_keep_three_months
    BackupRetention.Forever -> R.string.backup_keep_forever
}
