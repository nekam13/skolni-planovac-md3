package cz.skolnicek.app.ui.components

import cz.skolnicek.app.R

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.DailyQuotes
import cz.skolnicek.app.data.model.ScheduleEngine
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun DailyQuoteFooter(
    state: AppState,
    modifier: Modifier = Modifier,
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            today = LocalDate.now()
        }
    }
    val holiday = ScheduleEngine.holidayFor(state, today)
    val quote = remember(today, holiday) { DailyQuotes.forDate(today, holiday) }
    val note = quote.note.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 8.dp)
            .testTag("daily-quote"),
    ) {
        Text(
            stringResource(R.string.citat_dne),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(24.dp))
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                "„${quote.text}“",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "— ${quote.author}$note",
                style = MaterialTheme.typography.labelMedium,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
