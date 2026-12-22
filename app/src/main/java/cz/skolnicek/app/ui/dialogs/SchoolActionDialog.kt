package cz.skolnicek.app.ui.dialogs

import cz.skolnicek.app.R
import cz.skolnicek.app.ui.slotLabelText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolAction
import cz.skolnicek.app.ui.components.DateField
import cz.skolnicek.app.ui.components.DropdownField
import java.time.LocalDate

private enum class ActionScope { DAYS, SLOTS }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SchoolActionDialog(
    action: SchoolAction?,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (SchoolAction) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(action?.name.orEmpty()) }
    var note by remember { mutableStateOf(action?.note.orEmpty()) }
    var scope by remember {
        mutableStateOf(if (action == null || action.allDay) ActionScope.DAYS else ActionScope.SLOTS)
    }
    var from by remember { mutableStateOf(action?.from ?: defaultDate.toString()) }
    var to by remember { mutableStateOf(action?.to ?: defaultDate.toString()) }
    var fromSlot by remember { mutableStateOf(action?.fromSlot ?: 1) }
    var toSlot by remember { mutableStateOf(action?.toSlot ?: 1) }

    val fromDate = ScheduleEngine.parseDate(from)
    val toDate = ScheduleEngine.parseDate(to)
    val rangeValid = fromDate != null && toDate != null && !toDate.isBefore(fromDate)
    val slotsValid = fromSlot in 0..9 && toSlot in 0..9 && fromSlot <= toSlot
    val valid = name.isNotBlank() && rangeValid && (scope == ActionScope.DAYS || slotsValid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (action == null) R.string.skolni_akce_nova else R.string.skolni_akce_upravit,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.skolni_akce_skolni_rok),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text(stringResource(R.string.skolni_akce_nazev)) },
                    singleLine = true,
                    isError = name.isBlank(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.skolni_akce_rozsah), style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scope == ActionScope.DAYS,
                        onClick = { scope = ActionScope.DAYS },
                        label = { Text(stringResource(R.string.skolni_akce_cely_den)) },
                    )
                    FilterChip(
                        selected = scope == ActionScope.SLOTS,
                        onClick = { scope = ActionScope.SLOTS },
                        label = { Text(stringResource(R.string.skolni_akce_hodiny)) },
                    )
                }
                if (scope == ActionScope.DAYS) {
                    DateField(stringResource(R.string.skolni_akce_od), from, { from = it })
                    DateField(stringResource(R.string.skolni_akce_do), to, { to = it })
                } else {
                    DateField(stringResource(R.string.skolni_akce_od), from, { from = it; to = it })
                    DropdownField(
                        label = stringResource(R.string.skolni_akce_od_hodiny),
                        selected = fromSlot,
                        options = (0..9).map { it to slotLabelText(it) },
                        onSelect = {
                            fromSlot = it
                            if (toSlot < it) toSlot = it
                        },
                    )
                    DropdownField(
                        label = stringResource(R.string.skolni_akce_do_hodiny),
                        selected = toSlot,
                        options = (fromSlot..9).map { it to slotLabelText(it) },
                        onSelect = { toSlot = it },
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.skolni_akce_poznamka)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!rangeValid) {
                    Text(
                        stringResource(R.string.skolni_akce_spatny_rozsah),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        SchoolAction(
                            id = action?.id ?: java.util.UUID.randomUUID().toString(),
                            name = name.trim(),
                            from = from,
                            to = if (scope == ActionScope.SLOTS) from else to,
                            fromSlot = if (scope == ActionScope.SLOTS) fromSlot else null,
                            toSlot = if (scope == ActionScope.SLOTS) toSlot else null,
                            note = note.trim(),
                            schoolYear = action?.schoolYear.orEmpty(),
                        ),
                    )
                },
            ) { Text(stringResource(R.string.ulozit)) }
        },
        dismissButton = {
            androidx.compose.foundation.layout.Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(stringResource(R.string.smazat), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) }
            }
        },
    )
}
