package cz.skolnicek.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import cz.skolnicek.app.SkolnicekApp
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.CompactWidgetContent
import cz.skolnicek.app.data.model.DayWidgetContent
import cz.skolnicek.app.data.model.WidgetContentBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime

internal object WidgetRepository {

    private const val LOAD_TIMEOUT_MS = 2_500L

    suspend fun state(context: Context): AppState {
        val app = context.applicationContext as? SkolnicekApp ?: return AppState()
        return try {
            withTimeoutOrNull(LOAD_TIMEOUT_MS) { app.container.repository.snapshot() } ?: AppState()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            AppState()
        }
    }
}

/** Spočítá obsah widgetu s tvrdým limitem, takže se nikdy nečeká na data bez konce. */
internal object WidgetRefresher {

    const val TIMEOUT_MS = 3_000L

    suspend fun day(context: Context, date: LocalDate): DayWidgetContent? = try {
        withTimeoutOrNull(TIMEOUT_MS) {
            WidgetContentBuilder.daySafe(WidgetRepository.state(context), date, context)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }

    suspend fun compact(context: Context, now: LocalDateTime): CompactWidgetContent? = try {
        withTimeoutOrNull(TIMEOUT_MS) {
            WidgetContentBuilder.compactSafe(WidgetRepository.state(context), now, context)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Throwable) {
        null
    }
}

object WidgetUpdater {
    suspend fun updateAll(context: Context) {
        refreshSnapshot(context)
        try {
            CompactWidget().updateAll(context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Widget nesmí shodit aplikaci, když launcher nebo Glance není dostupný.
        }
        try {
            DayWidget().updateAll(context)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
        }
    }

    /** Uloží poslední známý obsah, aby ho widget mohl vykreslit okamžitě. */
    suspend fun refreshSnapshot(context: Context) {
        try {
            val now = LocalDateTime.now()
            val state = WidgetRepository.state(context)
            WidgetSnapshot.write(
                context,
                WidgetContentBuilder.daySafe(state, now.toLocalDate(), context),
                WidgetContentBuilder.compactSafe(state, now, context),
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            // Bez snapshotu widget použije výchozí stav, ne nekonečné načítání.
        }
    }
}
