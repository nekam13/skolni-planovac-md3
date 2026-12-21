package cz.skolnicek.app

import android.content.Context
import cz.skolnicek.app.data.db.AppDatabase
import cz.skolnicek.app.data.prefs.UserPrefs
import cz.skolnicek.app.data.repo.AppRepository
import cz.skolnicek.app.data.sync.SyncManager
import cz.skolnicek.app.notify.ReminderScheduler
import cz.skolnicek.app.widget.WidgetUpdateScheduler
import cz.skolnicek.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database = AppDatabase.build(appContext)
    val prefs = UserPrefs(appContext)
    val repository = AppRepository(database)
    val syncManager = SyncManager(appContext, prefs, scope)

    init {
        syncManager.stateProvider = { repository.snapshot() }
        syncManager.remoteApplier = { remote ->
            repository.replaceFromRemote(remote)
            val state = repository.snapshot()
            ReminderScheduler.reschedule(appContext, state)
            WidgetUpdater.updateAll(appContext)
            WidgetUpdateScheduler.schedule(appContext, state)
        }
        repository.onStateSaved = { state ->
            syncManager.onLocalChange()
            scope.launch {
                ReminderScheduler.reschedule(appContext, state)
                WidgetUpdater.updateAll(appContext)
                WidgetUpdateScheduler.schedule(appContext, state)
            }
        }
    }

    fun start() {
        scope.launch {
            try {
                repository.load()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                android.util.Log.e("Skolnicek", "Načtení dat selhalo", error)
            }
            try {
                syncManager.start()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                android.util.Log.e("Skolnicek", "Synchronizace se nespustila", error)
            }
            val state = repository.snapshot()
            // Widgety a připomínky se obnoví i po chybě načtení, aby nezůstaly viset.
            try {
                ReminderScheduler.reschedule(appContext, state)
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                android.util.Log.e("Skolnicek", "Připomínky se nepodařilo naplánovat", error)
            }
            WidgetUpdater.updateAll(appContext)
            WidgetUpdateScheduler.schedule(appContext, state)
        }
    }
}
