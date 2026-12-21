@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package cz.skolnicek.app.ui.screens

import cz.skolnicek.app.ui.pluralLessons
import cz.skolnicek.app.ui.pluralGrades
import cz.skolnicek.app.ui.timeAgoText
import androidx.annotation.StringRes
import cz.skolnicek.app.R

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import cz.skolnicek.app.BuildConfig
import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceScope
import cz.skolnicek.app.data.model.CzechCalendar
import cz.skolnicek.app.data.model.HolidayCatalog
import cz.skolnicek.app.data.model.Language
import cz.skolnicek.app.data.model.Grades
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolPeriods
import cz.skolnicek.app.data.prefs.AccentChoice
import cz.skolnicek.app.data.prefs.ThemeMode
import cz.skolnicek.app.data.sync.SyncState
import cz.skolnicek.app.pdf.SchedulePdfExporter
import cz.skolnicek.app.ui.MainViewModel
import cz.skolnicek.app.ui.UiState
import cz.skolnicek.app.ui.components.CardTitle
import cz.skolnicek.app.ui.components.AttendanceSummaryBlock
import cz.skolnicek.app.ui.components.ConfirmDialog
import cz.skolnicek.app.ui.components.PageHeader
import cz.skolnicek.app.ui.components.SectionCard
import cz.skolnicek.app.ui.components.expressiveShape
import cz.skolnicek.app.ui.components.Tag
import cz.skolnicek.app.ui.components.tabular
import cz.skolnicek.app.ui.dialogs.DefaultScheduleDialog
import cz.skolnicek.app.ui.dialogs.HolidayDialog
import cz.skolnicek.app.ui.dialogs.NewSchoolYearDialog
import cz.skolnicek.app.ui.dialogs.PlannedAbsenceDialog
import cz.skolnicek.app.ui.dialogs.SchoolSettingsDialog
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
private fun languageLabel(language: Language): String = when (language) {
    Language.SYSTEM -> stringResource(R.string.jazyk_system)
    Language.CS -> stringResource(R.string.jazyk_cs)
    Language.EN -> stringResource(R.string.jazyk_en)
}

private enum class SettingsPage(@StringRes val titleRes: Int, @StringRes val subtitleRes: Int) {
    OVERVIEW(R.string.nastaveni, R.string.vse_dulezite_na_jednom_miste),
    APPEARANCE(R.string.vzhled_a_zvoneni, R.string.motiv_akcent_zvuk_zvoneni_a_vychozi_rozvrh),
    ATTENDANCE(R.string.dochazka_a_prazdniny, R.string.sledovani_absence_kraj_a_turnus_jarnich_prazdnin),
    SYNC(R.string.synchronizace_a_zaloha, R.string.syncup_parovani_a_obnova_dat),
    SCHOOL(R.string.skolni_rok_a_aplikace, R.string.pololeti_novy_rok_a_pruvodce),
}

@Composable
fun SettingsScreen(ui: UiState, viewModel: MainViewModel) {
    val state = ui.state
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notifications = state.settings.notifications
    var pageName by rememberSaveable { mutableStateOf(SettingsPage.OVERVIEW.name) }
    val page = SettingsPage.entries.firstOrNull { it.name == pageName } ?: SettingsPage.OVERVIEW
    BackHandler(enabled = page != SettingsPage.OVERVIEW) { pageName = SettingsPage.OVERVIEW.name }

    var holidayOpen by remember { mutableStateOf(false) }
    var schoolOpen by remember { mutableStateOf(false) }
    var defaultScheduleOpen by remember { mutableStateOf(false) }
    var clearDemoOpen by remember { mutableStateOf(false) }
    var resetAllOpen by remember { mutableStateOf(false) }
    var detachOpen by remember { mutableStateOf(false) }
    var holidayToDelete by remember { mutableStateOf<Holiday?>(null) }
    var pairingCode by remember { mutableStateOf<String?>(null) }
    var pendingPairCode by remember { mutableStateOf<String?>(null) }
    var pendingReceiveCode by remember { mutableStateOf<String?>(null) }
    var receiveOpen by remember { mutableStateOf(false) }
    var receiveCode by remember { mutableStateOf("") }
    var semesterSwitchTarget by remember { mutableStateOf<Int?>(null) }
    var newYearOpen by remember { mutableStateOf(false) }
    val attendance = state.settings.attendance
    var attendanceEnabled by remember(attendance) { mutableStateOf(attendance.enabled) }
    var attendanceScope by remember(attendance) { mutableStateOf(attendance.scope) }
    var attendanceThreshold by remember(attendance) { mutableStateOf(attendance.thresholdPercent.toString()) }
    var plannedAbsenceOpen by remember { mutableStateOf(false) }

    var notificationsEnabled by remember(notifications) { mutableStateOf(notifications.enabled) }
    var lead by remember(notifications) { mutableStateOf(notifications.lessonLead.toString()) }
    var reminderHour by remember(notifications) { mutableStateOf(notifications.testReminderHour.toString()) }

    val openSyncFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.attachSyncDocument(it) }
    }
    val openSyncFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { viewModel.attachSyncFolder(it) }
    }
    val createSyncFile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        uri?.let { viewModel.attachSyncDocument(it) }
    }
    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }
    val createSchedulePdf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf"),
    ) { uri ->
        uri?.let { viewModel.exportSchedulePdf(it, ui.weekStart) }
    }
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importBackup(it) }
    }
    val openScheduleImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importSchedule(it) }
    }
    val createPairing = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val code = pendingPairCode
        if (uri != null && code != null) {
            viewModel.exportPairing(uri, code)
            pairingCode = code
        }
        pendingPairCode = null
    }
    val openPairing = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val code = pendingReceiveCode
        if (uri != null && code != null) viewModel.importPairing(uri, code)
        pendingReceiveCode = null
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 840.dp).fillMaxWidth().fillMaxHeight().testTag("settings-list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            if (page == SettingsPage.OVERVIEW) {
                PageHeader(
                    title = stringResource(page.titleRes),
                    eyebrow = stringResource(R.string.podle_tebe),
                    subtitle = stringResource(R.string.tva_data_zustavaji_na_tomto_zarizeni),
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { pageName = SettingsPage.OVERVIEW.name }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.zpet_do_nastaveni),
                        )
                    }
                    Column(Modifier.padding(start = 4.dp)) {
                        Text(
                            stringResource(page.titleRes),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(page.subtitleRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (page == SettingsPage.OVERVIEW) {
            item {
                SettingsOverview(
                    state = state,
                    themeLabel = ui.settings.themeMode.label,
                    syncLabel = ui.syncStatus.state.label,
                    notificationsEnabled = notifications.enabled,
                    attendanceEnabled = attendance.enabled,
                    onOpen = { pageName = it.name },
                    onToggleNotifications = {
                        viewModel.setNotifications(
                            it,
                            notifications.lessonLead,
                            notifications.testReminderHour,
                        )
                    },
                    onToggleAttendance = {
                        viewModel.saveAttendanceSettings(it, attendance.scope, attendance.thresholdPercent)
                    },
                )
            }
        }

        if (page == SettingsPage.SYNC) {
        item {
            SectionCard {
                CardTitle(
                    icon = Icons.Rounded.Sync,
                    title = stringResource(R.string.synchronizace_zarizeni),
                    trailing = { SyncStatusChip(ui.syncStatus.state) },
                )
                Text(
                    stringResource(R.string.bez_ciziho_cloudu_vyber_json_soubor_ve_slozce_kt) +
                        stringResource(R.string.zmeny_se_do_souboru_zapisuji_automaticky_a_novej),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    FilledTonalButton(onClick = { openSyncFolder.launch(null) }) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.vybrat_slozku))
                    }
                    FilledTonalButton(onClick = { openSyncFile.launch(arrayOf("*/*")) }) {
                        Text("Vybrat soubor")
                    }
                    FilledTonalButton(onClick = { createSyncFile.launch("skolnicek-sync.json") }) {
                        Text(stringResource(R.string.vytvorit_soubor))
                    }
                    if (ui.settings.syncUri != null) {
                        Button(onClick = { viewModel.syncNow() }) {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.synchronizovat_nyni))
                        }
                        FilledTonalButton(onClick = { detachOpen = true }) {
                            Text("Odpojit")
                        }
                    }
                }
                ui.syncStatus.fileName?.let { name ->
                    val last = if (ui.syncStatus.lastSyncAt > 0) {
                        " · naposledy ${timeAgoText(ui.syncStatus.lastSyncAt)}"
                    } else {
                        ""
                    }
                    Text(
                        "Soubor: $name$last",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                ui.syncStatus.message?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ui.syncStatus.state == SyncState.ERROR || ui.syncStatus.state == SyncState.CONFLICT) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (ui.syncStatus.state == SyncState.PENDING) {
                    LinearWavyProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Text(
                        stringResource(R.string.zapisuji_zmeny_do_souboru),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                if (ui.syncStatus.state == SyncState.CONFLICT) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Button(onClick = { viewModel.loadRemote() }) { Text(stringResource(R.string.nacist_soubor)) }
                        FilledTonalButton(onClick = { viewModel.keepLocal() }) { Text(stringResource(R.string.ponechat_zarizeni)) }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Text(
                    stringResource(R.string.parovani_a_jednorazovy_prenos),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(R.string.vygeneruj_kod_prenes_json_soubor_na_druhe_zarize),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    FilledTonalButton(onClick = {
                        val code = viewModel.newPairingCode()
                        pendingPairCode = code
                        createPairing.launch("skolnicek-parovani.json")
                    }) { Text(stringResource(R.string.vygenerovat_parovaci_kod)) }
                    FilledTonalButton(onClick = {
                        receiveCode = ""
                        receiveOpen = true
                    }) { Text(stringResource(R.string.prijmout_data_z_kodu)) }
                }
                Text(
                    stringResource(R.string.ve_spravci_souboru_otevri_slozku_syncup_uloz_do),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }

        }

        if (page == SettingsPage.APPEARANCE) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.NotificationsActive, stringResource(R.string.upozorneni))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { notificationsEnabled = it },
                    )
                    Text(stringResource(R.string.povolit_upozorneni_2), style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    stringResource(R.string.upozorneni_planuje_system_takze_dorazi_i_kdyz_ap) +
                        stringResource(R.string.pred_hodinou_respektuje_volno_suplovani_i_odpadl),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    OutlinedTextField(
                        value = lead,
                        onValueChange = { lead = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.pred_hodinou_min)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = reminderHour,
                        onValueChange = { reminderHour = it.filter(Char::isDigit).take(2) },
                        label = { Text(stringResource(R.string.pisemka_den_predem_h)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Button(onClick = {
                        viewModel.setNotifications(
                            enabled = notificationsEnabled,
                            lead = lead.toIntOrNull() ?: 5,
                            hour = reminderHour.toIntOrNull() ?: 18,
                        )
                    }) { Text(stringResource(R.string.ulozit_upozorneni)) }
                    FilledTonalButton(onClick = { viewModel.testNotification() }) { Text(stringResource(R.string.vyzkouset)) }
                }
                Text(
                    stringResource(R.string.pisemka_pripomene_dvakrat_o_predchazejicim_viken),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        }

        if (page == SettingsPage.ATTENDANCE) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.Event, stringResource(R.string.dochazka_a_absence))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 6.dp),
                ) {
                    Switch(checked = attendanceEnabled, onCheckedChange = { attendanceEnabled = it })
                    Text("  Sledovat absenci", style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                    stringResource(R.string.rychle_oznaceni_po_hodine_najdes_primo_v_rozvrhu),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.rozsah_vypoctu),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttendanceScope.entries.forEach { scope ->
                        FilterChip(
                            selected = attendanceScope == scope,
                            onClick = { attendanceScope = scope },
                            label = { Text(scope.label) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    OutlinedTextField(
                        value = attendanceThreshold,
                        onValueChange = { attendanceThreshold = it.filter(Char::isDigit).take(3) },
                        label = { Text(stringResource(R.string.prah_absence)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = {
                        viewModel.saveAttendanceSettings(
                            enabled = attendanceEnabled,
                            scope = attendanceScope,
                            threshold = attendanceThreshold.toIntOrNull() ?: 20,
                        )
                    }) { Text(stringResource(R.string.ulozit)) }
                }
                if (attendance.enabled) {
                    AttendanceSummaryBlock(
                        AttendanceEngine.summary(state, null),
                        Modifier.padding(top = 10.dp),
                    )
                }
                FilledTonalButton(
                    onClick = { plannedAbsenceOpen = true },
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Icon(Icons.Rounded.Event, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.naplanovat_absenci))
                }
            }
        }

        }

        if (page == SettingsPage.ATTENDANCE) {
        item {
            SectionCard {
                CardTitle(
                    icon = Icons.Rounded.BeachAccess,
                    title = stringResource(R.string.volno_a_prazdniny),
                    trailing = {
                        TextButton(onClick = { holidayOpen = true }) { Text(stringResource(R.string.pridat)) }
                    },
                )
                Text(
                    stringResource(R.string.pridej_datum_nebo_rozsah_dni_bez_vyuky_bezny_roz),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.oblast_pro_svatky_a_prazdniny),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
                val country = HolidayCatalog.country(state.settings.country)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HolidayCatalog.countries.forEach { item ->
                        FilterChip(
                            selected = country.id == item.id,
                            onClick = { viewModel.applyHolidayCalendar(countryId = item.id, regionId = "") },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.testTag("country-${item.id}"),
                        )
                    }
                }
                Text(
                    stringResource(R.string.region_v_zemi),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    country.regions.forEach { region ->
                        FilterChip(
                            selected = state.settings.region == region.id,
                            onClick = { viewModel.applyHolidayCalendar(country.id, region.id) },
                            label = { Text(region.label) },
                        )
                    }
                }
                if (state.settings.region.isNotBlank()) {
                    val selectedTurnus = state.settings.springTurnus.takeIf { it in 1..6 }
                        ?: CzechCalendar.defaultTurnus(state.settings.region)
                    Text(
                        stringResource(R.string.turnus_jarnich_prazdnin),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("spring-turnus"),
                    ) {
                        (1..6).forEach { turnus ->
                            FilterChip(
                                selected = selectedTurnus == turnus,
                                onClick = { viewModel.applyHolidayCalendar(country.id, state.settings.region, turnus) },
                                label = { Text("$turnus.") },
                            )
                        }
                    }
                    val year = ScheduleEngine.parseDate(state.settings.schoolYearEnd)?.year
                    if (year != null) {
                        val (from, to) = CzechCalendar.springBreak(year, selectedTurnus)
                        Text(
                            "Turnus $selectedTurnus · ${ScheduleEngine.formattedDateShort(from)} – ${ScheduleEngine.formattedDateShort(to)}",
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("spring-turnus-range"),
                        )
                    }
                }
                Text(
                    stringResource(R.string.svatky_podzimni_vanocni_pololetni_velikonocni_i) +
                        stringResource(R.string.kazdy_den_pak_muzes_rucne_upravit_nebo_doplnit),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (state.settings.region.isNotBlank()) {
                    val regionLabel = CzechCalendar.regionLabel(state.settings.region).orEmpty()
                    FilledTonalButton(
                        onClick = { viewModel.applyHolidayCalendar(country.id, state.settings.region) },
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Icon(Icons.Rounded.BeachAccess, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.aktualizovat_pro_1_s, regionLabel))
                    }
                }
                if (state.holidays.isEmpty()) {
                    Text(
                        stringResource(R.string.zatim_nemas_zadane_zadne_volno),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                state.holidays.forEach { holiday ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.BeachAccess,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(holiday.name, style = MaterialTheme.typography.bodyMedium)
                            val from = ScheduleEngine.parseDate(holiday.from)?.let(ScheduleEngine::formattedDateShort) ?: holiday.from
                            val to = ScheduleEngine.parseDate(holiday.to)?.let(ScheduleEngine::formattedDateShort) ?: holiday.to
                            Text(
                                "$from – $to",
                                style = MaterialTheme.typography.labelSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (holiday.source == CzechCalendar.SOURCE) {
                                Tag(stringResource(R.string.z_kalendare_oblasti))
                            }
                        }
                        IconButton(onClick = { holidayToDelete = holiday }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Smazat volno",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        }

        if (page == SettingsPage.SYNC) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.PictureAsPdf, "Rozvrh do PDF")
                Text(
                    stringResource(R.string.uloz_nebo_sdilej_cely_tyden_pondeli_patek_jako_p),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Button(onClick = { createSchedulePdf.launch(SchedulePdfExporter.fileName(ui.weekStart)) }) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.ulozit_pdf))
                    }
                    val shareTitle = stringResource(R.string.sdilet_rozvrh)
                    val shareError = stringResource(R.string.sdileni_pdf_se_nepodarilo_otevrit)
                    FilledTonalButton(onClick = {
                        scope.launch {
                            val uri = viewModel.prepareSchedulePdf(ui.weekStart)
                            if (uri != null) {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = SchedulePdfExporter.MIME_TYPE
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(intent, shareTitle))
                                }.onFailure {
                                    Toast.makeText(context, shareError, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sdilet_pdf))
                    }
                }
                Text(
                    stringResource(R.string.pdf_obsahuje_casy_hodin_predmety_ucitele_mistnos),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        }

        if (page == SettingsPage.SCHOOL) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.CalendarMonth, stringResource(R.string.skolni_rok_a_pololeti))
                Text(
                    SchoolPeriods.label(state.settings),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(
                        R.string.konec_pololeti_a_konec_roku,
                        state.settings.semesterBreak.ifBlank { stringResource(R.string.nenastaveno) },
                        state.settings.schoolYearEnd.ifBlank { stringResource(R.string.nenastaveno) },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    (1..2).forEach { semester ->
                        FilterChip(
                            selected = state.settings.semester == semester,
                            onClick = {
                                if (state.settings.semester != semester) semesterSwitchTarget = semester
                            },
                            label = { Text(stringResource(R.string.t_1_s_pololeti, semester)) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.prepnutim_se_znamky_a_pisemky_aktualniho_pololet),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                val breakDate = ScheduleEngine.parseDate(state.settings.semesterBreak)
                if (state.settings.semester == 1 && breakDate != null && LocalDate.now().isAfter(breakDate)) {
                    Text(
                        stringResource(R.string.prelom_1_pololeti_uz_nastal_prepni_na_2_pololeti),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                val yearEnd = ScheduleEngine.parseDate(state.settings.schoolYearEnd)
                if (yearEnd != null && LocalDate.now().isAfter(yearEnd)) {
                    Text(
                        stringResource(R.string.konec_skolniho_roku_uz_nastal_tlacitkem_nize_zah),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                val archived = state.grades
                    .groupBy { it.periodId.ifBlank { state.periodId } }
                    .filterKeys { it != state.periodId }
                    .toList()
                    .sortedByDescending { it.first }
                if (archived.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 10.dp))
                    Text(
                        stringResource(R.string.archiv_znamek),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    archived.forEach { (periodId, grades) ->
                        Text(
                            stringResource(R.string.t_1_s_2_s_3_s_prumer_4_s, SchoolPeriods.periodLabel(periodId), grades.size, pluralGrades(grades.size), Grades.formatAverage(Grades.weightedAverage(grades))),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                Button(
                    onClick = { newYearOpen = true },
                    modifier = Modifier.padding(top = 10.dp),
                ) {
                    Text(stringResource(R.string.zahajit_novy_skolni_rok))
                }
            }
        }

        }

        if (page == SettingsPage.APPEARANCE) {
        item {
            SectionCard {
                CardTitle(
                    icon = Icons.Rounded.Schedule,
                    title = stringResource(R.string.zvoneni_a_skolni_rok),
                    trailing = {
                        TextButton(onClick = { schoolOpen = true }) { Text("Upravit") }
                    },
                )
                Text(
                    stringResource(R.string.vychozi_casy_hodin_vcetne_nulte_konec_skolniho_r),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    state.settings.bells.forEach { bell ->
                        Tag("H${bell.slot}: ${bell.start}–${bell.end}")
                    }
                }
                Text(
                    stringResource(
                        R.string.konec_pololeti,
                        state.settings.semesterBreak.ifBlank { stringResource(R.string.nenastaveno) },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        }

        if (page == SettingsPage.APPEARANCE) {
        item {
            SectionCard {
                CardTitle(
                    icon = Icons.Rounded.CalendarMonth,
                    title = stringResource(R.string.vychozi_rozvrh),
                    trailing = {
                        TextButton(onClick = { defaultScheduleOpen = true }) { Text("Upravit") }
                    },
                )
                Text(
                    stringResource(R.string.rozvrh_pro_vsedni_dny_od_pondeli_do_patku_suplov),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.t_1_s_2_s_v_zakladnim_rozvrhu, state.schedule.size, pluralLessons(state.schedule.size)),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        }

        if (page == SettingsPage.APPEARANCE) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.Palette, stringResource(R.string.vzhled))
                Text(
                    stringResource(R.string.jazyk_rozhrani),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Language.entries.forEach { language ->
                        FilterChip(
                            selected = ui.settings.language == language,
                            onClick = {
                                if (ui.settings.language != language) {
                                    viewModel.setLanguage(language)
                                    (context as? Activity)?.recreate()
                                }
                            },
                            label = { Text(languageLabel(language)) },
                            modifier = Modifier.testTag("language-${language.name}"),
                        )
                    }
                }
                Text(
                    stringResource(R.string.rezim_motivu),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = ui.settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.akcentova_barva),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                val manualAccentsEnabled =
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !ui.settings.dynamicColor
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccentChoice.entries.forEach { accent ->
                        FilterChip(
                            selected = ui.settings.accent == accent,
                            enabled = accent == AccentChoice.DYNAMIC || manualAccentsEnabled,
                            onClick = { viewModel.setAccent(accent) },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (accent.seed != null) {
                                        Box(
                                            Modifier
                                                .size(12.dp)
                                                .background(Color(accent.seed.toInt()), CircleShape),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(accent.label)
                                }
                            },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    Switch(
                        checked = ui.settings.dynamicColor,
                        onCheckedChange = { viewModel.setDynamicColor(it) },
                        enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                    )
                    Text(
                        stringResource(R.string.dynamicke_barvy_systemu_material_you),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        stringResource(R.string.vychozi_volba_na_androidu_12_a_novejsim_aplikace)
                    } else {
                        stringResource(R.string.dynamicke_barvy_jsou_dostupne_od_androidu_12_na)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        }

        if (page == SettingsPage.SYNC) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.Backup, stringResource(R.string.zaloha_a_vzorova_data))
                Text(
                    stringResource(R.string.exportuj_citelny_json_a_uloz_ho_treba_do_slozky),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    Button(onClick = { createBackup.launch("skolnicek-backup.json") }) {
                        Text(stringResource(R.string.stahnout_zalohu))
                    }
                    FilledTonalButton(onClick = { openScheduleImport.launch(arrayOf("*/*")) }) {
                        Text("Importovat rozvrh")
                    }
                    FilledTonalButton(onClick = { openBackup.launch(arrayOf("*/*")) }) {
                        Text(stringResource(R.string.obnovit_celou_zalohu))
                    }
                }
                Text(
                    stringResource(R.string.import_rozvrhu_slouci_predmety_a_hodiny_z_jsonu),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                Text(
                    stringResource(R.string.vzorova_data),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(R.string.ukazkovy_rozvrh_znamky_pisemky_a_volno_muzes_jed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    if (ui.demoPresent) {
                        Button(onClick = { clearDemoOpen = true }) {
                            Icon(Icons.Rounded.AutoDelete, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Smazat vzor")
                        }
                    }
                    FilledTonalButton(onClick = { viewModel.seedDemo() }) {
                        Text(stringResource(R.string.nacist_ukazkova_data))
                    }
                    TextButton(onClick = { resetAllOpen = true }) {
                        Text(stringResource(R.string.smazat_vse), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        }

        if (page == SettingsPage.SCHOOL) {
        item {
            SectionCard {
                CardTitle(Icons.Rounded.Info, "O aplikaci")
                Text(
                    stringResource(R.string.skolnicek_nativni_aplikace_pro_android),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    stringResource(R.string.verze_1_s_offline_first_data_zustavaji_v_zarizen, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.rozvrh_se_suplovanim_dvojhodinovky_znamky_s_vaho),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FilledTonalButton(
                    onClick = { viewModel.restartOnboarding() },
                    modifier = Modifier.padding(top = 10.dp),
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.spustit_pruvodce_znovu))
                }
            }
        }
        }

    }

    }

    if (holidayOpen) {
        HolidayDialog(
            defaultDate = ui.selectedDate,
            onDismiss = { holidayOpen = false },
            onSave = {
                viewModel.addHoliday(it)
                holidayOpen = false
            },
        )
    }

    if (schoolOpen) {
        SchoolSettingsDialog(
            schoolYearEnd = state.settings.schoolYearEnd,
            semesterBreak = state.settings.semesterBreak,
            bells = state.settings.bells,
            onDismiss = { schoolOpen = false },
            onSave = { yearEnd, breakDate, bells ->
                viewModel.saveSchoolSettings(yearEnd, breakDate, bells)
                schoolOpen = false
            },
        )
    }

    if (newYearOpen) {
        NewSchoolYearDialog(
            currentYear = state.settings.schoolYear,
            nextYear = SchoolPeriods.schoolYearFor(SchoolPeriods.nextSchoolYearEnd(state.settings.schoolYearEnd)),
            onDismiss = { newYearOpen = false },
            onConfirm = { carrySubjects, carryBells, carrySchedule ->
                viewModel.startNewSchoolYear(carrySubjects, carryBells, carrySchedule)
                newYearOpen = false
            },
        )
    }

    semesterSwitchTarget?.let { target ->
        ConfirmDialog(
            title = stringResource(R.string.prepnout_na_1_s_pololeti, target),
            text = stringResource(R.string.znamky_a_pisemky_aktualniho_pololeti_zustanou_v),
            confirmLabel = stringResource(R.string.prepnout_pololeti),
            onConfirm = {
                viewModel.switchSemester(target)
                semesterSwitchTarget = null
            },
            onDismiss = { semesterSwitchTarget = null },
        )
    }

    if (plannedAbsenceOpen) {
        PlannedAbsenceDialog(
            state = state,
            defaultDate = ui.selectedDate,
            onDismiss = { plannedAbsenceOpen = false },
            onSave = { from, to, subjectId, slot, note ->
                viewModel.planAttendance(from, to, subjectId, slot, note)
                plannedAbsenceOpen = false
            },
        )
    }

    if (defaultScheduleOpen) {
        DefaultScheduleDialog(
            weekday = ui.selectedDate.dayOfWeek.value.coerceIn(1, 5),
            subjects = state.subjects,
            bells = state.settings.bells,
            lessons = state.schedule,
            state = state,
            onDismiss = { defaultScheduleOpen = false },
            onSave = { weekday, lessons ->
                viewModel.saveDefaultDay(weekday, lessons)
                defaultScheduleOpen = false
            },
        )
    }

    holidayToDelete?.let { holiday ->
        ConfirmDialog(
            title = "Smazat volno?",
            text = stringResource(R.string.t_1_s_2_s_3_s_bude_odstraneno_a_rozvrh_se_pro_tyto, holiday.name, holiday.from, holiday.to),
            confirmLabel = "Smazat",
            destructive = true,
            onConfirm = {
                viewModel.deleteHoliday(holiday)
                holidayToDelete = null
            },
            onDismiss = { holidayToDelete = null },
        )
    }

    if (detachOpen) {
        ConfirmDialog(
            title = "Odpojit synchronizaci?",
            text = stringResource(R.string.soubor_zustane_na_miste_ale_aplikace_do_nej_pres),
            confirmLabel = "Odpojit",
            onConfirm = {
                viewModel.disconnectSync()
                detachOpen = false
            },
            onDismiss = { detachOpen = false },
        )
    }

    if (clearDemoOpen) {
        ConfirmDialog(
            title = stringResource(R.string.smazat_vzorova_data),
            text = stringResource(R.string.odstrani_se_ukazkove_predmety_hodiny_znamky_pise),
            confirmLabel = "Smazat vzor",
            destructive = true,
            extraLabel = stringResource(R.string.smazat_vse),
            onExtra = {
                viewModel.resetAll()
                clearDemoOpen = false
            },
            onConfirm = {
                viewModel.clearDemo()
                clearDemoOpen = false
            },
            onDismiss = { clearDemoOpen = false },
        )
    }

    if (resetAllOpen) {
        ConfirmDialog(
            title = stringResource(R.string.smazat_vsechna_data),
            text = stringResource(R.string.tato_akce_nevratne_odstrani_cely_rozvrh_znamky_p),
            confirmLabel = stringResource(R.string.smazat_vse),
            destructive = true,
            onConfirm = {
                viewModel.resetAll()
                resetAllOpen = false
            },
            onDismiss = { resetAllOpen = false },
        )
    }

    pairingCode?.let { code ->
        AlertDialog(
            onDismissRequest = { pairingCode = null },
            title = { Text(stringResource(R.string.parovaci_kod_je_pripraveny)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.soubor_skolnicek_parovani_json_se_ulozil_prenes),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        code,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { pairingCode = null }) { Text(stringResource(R.string.rozumim)) }
            },
        )
    }

    if (receiveOpen) {
        AlertDialog(
            onDismissRequest = { receiveOpen = false },
            title = { Text(stringResource(R.string.prijmout_data_z_kodu)) },
            text = {
                Column {
                    Text(
                        stringResource(R.string.zadej_sestimistny_kod_z_druheho_zarizeni_a_vyber),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = receiveCode,
                        onValueChange = { receiveCode = it.filter(Char::isDigit).take(6) },
                        label = { Text(stringResource(R.string.parovaci_kod)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = receiveCode.length == 6,
                    onClick = {
                        pendingReceiveCode = receiveCode
                        receiveOpen = false
                        openPairing.launch(arrayOf("*/*"))
                    },
                ) { Text("Vybrat soubor") }
            },
            dismissButton = {
                TextButton(onClick = { receiveOpen = false }) { Text(stringResource(R.string.zrusit)) }
            },
        )
    }
}

@Composable
private fun SettingsOverview(
    state: cz.skolnicek.app.data.model.AppState,
    themeLabel: String,
    syncLabel: String,
    notificationsEnabled: Boolean,
    attendanceEnabled: Boolean,
    onOpen: (SettingsPage) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleAttendance: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            CardTitle(Icons.Rounded.Tune, stringResource(R.string.rychle_prepinace))
            QuickToggleRow(
                title = stringResource(R.string.upozorneni),
                subtitle = if (notificationsEnabled) stringResource(R.string.zapnuto_pripominky_hodin_a_pisemek) else "Vypnuto",
                checked = notificationsEnabled,
                onCheckedChange = onToggleNotifications,
            )
            QuickToggleRow(
                title = stringResource(R.string.sledovani_absence),
                subtitle = if (attendanceEnabled) stringResource(R.string.zapnuto_pocita_se_z_rozvrhu) else "Vypnuto",
                checked = attendanceEnabled,
                onCheckedChange = onToggleAttendance,
            )
        }
        SettingsNavCard(
            icon = Icons.Rounded.Palette,
            title = stringResource(R.string.vzhled_a_zvoneni),
            subtitle = stringResource(R.string.t_1_s_2_s_hodin_zvoneni_vychozi_rozvrh, themeLabel, state.settings.bells.size),
            onClick = { onOpen(SettingsPage.APPEARANCE) },
        )
        SettingsNavCard(
            icon = Icons.Rounded.Event,
            title = stringResource(R.string.dochazka_a_prazdniny),
            subtitle = if (state.settings.attendance.enabled) {
                "Zapnuto · ${CzechCalendar.regionLabel(state.settings.region) ?: "bez oblasti"}"
            } else {
                "Vypnuto · ${CzechCalendar.regionLabel(state.settings.region) ?: "vyber kraj"}"
            },
            onClick = { onOpen(SettingsPage.ATTENDANCE) },
        )
        SettingsNavCard(
            icon = Icons.Rounded.Sync,
            title = stringResource(R.string.synchronizace_a_zaloha),
            subtitle = stringResource(R.string.lokalni_data_1_s_json_zaloha, syncLabel),
            onClick = { onOpen(SettingsPage.SYNC) },
        )
        SettingsNavCard(
            icon = Icons.Rounded.CalendarMonth,
            title = stringResource(R.string.skolni_rok_a_aplikace),
            subtitle = SchoolPeriods.label(state.settings),
            onClick = { onOpen(SettingsPage.SCHOOL) },
        )
    }
}

@Composable
private fun QuickToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, expressiveShape(title.hashCode())),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(21.dp),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SyncStatusChip(state: SyncState) {
    val container = when (state) {
        SyncState.SYNCED -> MaterialTheme.colorScheme.primaryContainer
        SyncState.CONNECTED -> MaterialTheme.colorScheme.secondaryContainer
        SyncState.PENDING -> MaterialTheme.colorScheme.tertiaryContainer
        SyncState.CONFLICT, SyncState.ERROR -> MaterialTheme.colorScheme.errorContainer
        SyncState.LOCAL_ONLY -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when (state) {
        SyncState.SYNCED -> MaterialTheme.colorScheme.onPrimaryContainer
        SyncState.CONNECTED -> MaterialTheme.colorScheme.onSecondaryContainer
        SyncState.PENDING -> MaterialTheme.colorScheme.onTertiaryContainer
        SyncState.CONFLICT, SyncState.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        SyncState.LOCAL_ONLY -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Tag(text = state.label, container = container, content = content)
}
