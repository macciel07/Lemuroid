package com.swordfish.lemuroid.app.mobile.feature.library

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.swordfish.lemuroid.app.shared.library.LibraryIndexScheduler
import com.swordfish.lemuroid.app.shared.library.PendingOperationsMonitor
import com.swordfish.lemuroid.app.shared.settings.StorageFrameworkPickerLauncher
import com.swordfish.lemuroid.app.mobile.feature.look.ConsoleKind
import com.swordfish.lemuroid.lib.library.db.RetrogradeDatabase
import com.swordfish.lemuroid.lib.library.db.entity.Game
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

class LibraryViewModel(
    private val appContext: Context,
    retrogradeDb: RetrogradeDatabase,
) : ViewModel() {
    class Factory(
        private val appContext: Context,
        private val retrogradeDb: RetrogradeDatabase,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LibraryViewModel(appContext, retrogradeDb) as T
    }

    enum class Filter(
        val kind: ConsoleKind? = null,
    ) {
        ALL,
        GB(ConsoleKind.GB),
        GBC(ConsoleKind.GBC),
        GBA(ConsoleKind.GBA),
        DS(ConsoleKind.DS),
        N3DS(ConsoleKind.N3DS),
        FAVORITES,
        RECENT,
    }

    data class UiState(
        val loaded: Boolean = false,
        val total: Int = 0,
        val games: List<Game> = emptyList(),
        val lastPlayed: Game? = null,
        val filter: Filter = Filter.ALL,
        /** Consoles only get a chip once there is something to tell apart. */
        val filters: List<Filter> = Filter.entries,
        val query: String = "",
        val scanning: Boolean = false,
    )

    private val preferences = appContext.getSharedPreferences("indigo_ui", Context.MODE_PRIVATE)
    private val shelfState = MutableStateFlow(preferences.getBoolean(KEY_SHELF, false))

    /** Shelf shows every cover in a grid, otherwise one game at a time takes the stage. */
    val shelf = shelfState.asStateFlow()

    fun setShelf(value: Boolean) {
        shelfState.value = value
        preferences.edit().putBoolean(KEY_SHELF, value).apply()
    }

    private val filter = MutableStateFlow(Filter.ALL)
    private val query = MutableStateFlow("")

    val state: StateFlow<UiState> =
        combine(
            retrogradeDb.gameDao().observeBySystems(ConsoleKind.entries.map { it.systemId.dbname }),
            filter,
            query,
            PendingOperationsMonitor(appContext).anyLibraryOperationInProgress().onStart { emit(false) },
        ) { games, filter, query, scanning ->
            UiState(
                loaded = true,
                total = games.size,
                games = select(games, filter, query.trim()),
                lastPlayed = games.filter { it.lastPlayedAt != null }.maxByOrNull { it.lastPlayedAt ?: 0L },
                filter = filter,
                filters = availableFilters(games),
                query = query,
                scanning = scanning,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    private fun availableFilters(games: List<Game>): List<Filter> {
        val systems = games.map { it.systemId }.toSet()
        return Filter.entries.filter { it.kind == null || (systems.size > 1 && it.kind.systemId.dbname in systems) }
    }

    private fun select(
        games: List<Game>,
        filter: Filter,
        query: String,
    ): List<Game> {
        val filtered =
            when (filter) {
                Filter.ALL -> games
                Filter.FAVORITES -> games.filter { it.isFavorite }
                Filter.RECENT -> games.filter { it.lastPlayedAt != null }.sortedByDescending { it.lastPlayedAt }
                else -> games.filter { it.systemId == filter.kind?.systemId?.dbname }
            }
        return if (query.isEmpty()) filtered else filtered.filter { it.title.contains(query, ignoreCase = true) }
    }

    fun setFilter(value: Filter) {
        filter.value = value
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun rescan() {
        LibraryIndexScheduler.scheduleLibrarySync(appContext)
    }

    fun pickFolder(context: Context) {
        StorageFrameworkPickerLauncher.pickFolder(context)
    }

    private companion object {
        const val KEY_SHELF = "shelf"
    }
}
