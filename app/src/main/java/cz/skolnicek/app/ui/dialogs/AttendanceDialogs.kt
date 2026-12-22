package cz.skolnicek.app.ui.dialogs

import cz.skolnicek.app.ui.slotLabelText
import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.ui.components.DateField
import cz.skolnicek.app.ui.components.DropdownField
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannedAbsenceDialog(
    state: AppState,
    defaultDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (LocalDate, LocalDate, String?, Int?, String) -> Unit,
) {
    var from by remember { mutableStateOf(defaultDate.toString()) }
    var to by remember { mutableStateOf(defaultDate.toString()) }
    var subjectId by remember { mutableStateOf<String?>(null) }
    var slot by remember { mutableStateOf<Int?>(null) }
    var note by remember { mutableStateOf("") }
    val fromDate = ScheduleEngine.parseDate(from)
    val toDate = ScheduleEngine.parseDate(to)
    val valid = fromDate != null && toDate != null && !toDate.isBefore(fromDate)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.naplanovat_absenci)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.zapis_dopredu_dny_kdy_nebudes_ve_skole_absence_s),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                DateField("Od", from, { from = it })
                DateField("Do", to, { to = it })
                DropdownField(
                    label = stringResource(R.string.predmet),
                    selected = subjectId,
                    options = listOf<Pair<String?, String>>(null to stringResource(R.string.vsechny_predmety)) +
                        state.subjects.map { it.id to it.name },
                    onSelect = { subjectId = it },
                )
                DropdownField(
                    label = "Hodina",
                    selected = slot,
                    options = listOf<Pair<Int?, String>>(null to stringResource(R.string.vsechny_hodiny)) + (0..9).map { it to slotLabelText(it) },
                    onSelect = { slot = it },
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.poznamka)) },
                    placeholder = { Text(stringResource(R.string.lekar_rodinna_dovolena_skolni_akce)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!valid) {
                    Text(
                        stringResource(R.string.datum_do_nesmi_byt_pred_datem_od),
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
                        fromDate ?: defaultDate,
                        toDate ?: defaultDate,
                        subjectId,
                        slot,
                        note.trim(),
                    )
                },
            ) { Text(stringResource(R.string.naplanovat)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttendanceRecordDialog(
    record: AttendanceRecord,
    subjectName: String,
    onDismiss: () -> Unit,
    onSave: (AttendanceRecord) -> Unit,
    onDelete: (AttendanceRecord) -> Unit,
) {
    var status by remember { mutableStateOf(record.status) }
    var planned by remember { mutableStateOf(record.planned) }
    var note by remember { mutableStateOf(record.note) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.zaznam_dochazky)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "$subjectName · ${ScheduleEngine.parseDate(record.date)?.let(ScheduleEngine::formattedDateShort) ?: record.date}",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text("Stav", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttendanceStatus.entries.forEach { option ->
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(stringResource(option.labelRes)) },
                        )
                    }
                }
                if (status != AttendanceStatus.PRESENT) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = planned, onCheckedChange = { planned = it })
                        Text(stringResource(R.string.planovana_absence), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.poznamka)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        record.copy(
                            status = status,
                            planned = planned && status != AttendanceStatus.PRESENT,
                            note = note.trim(),
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.ulozit))
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onDelete(record) }) {
                    Text("Smazat", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.zrusit)) }
            }
        },
    )
}
