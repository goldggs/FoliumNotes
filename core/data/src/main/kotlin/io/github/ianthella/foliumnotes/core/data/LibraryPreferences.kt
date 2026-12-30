package io.github.ianthella.foliumnotes.core.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.ianthella.foliumnotes.core.model.SortOrder
import io.github.ianthella.foliumnotes.core.model.ViewMode
import javax.inject.Inject

/** Per-user library display choices. Stored on the device only. */
public interface LibraryPreferences {
    /** The saved list or grid choice. */
    public fun viewMode(): ViewMode

    /** Saves the list or grid choice. */
    public fun setViewMode(mode: ViewMode)

    /** The saved sort order. */
    public fun sortOrder(): SortOrder

    /** Saves the sort order. */
    public fun setSortOrder(order: SortOrder)
}

/** SharedPreferences-backed choices. Unknown stored values fall back to the defaults. */
public class SharedLibraryPreferences
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : LibraryPreferences {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun viewMode(): ViewMode = readEnum(KEY_VIEW_MODE, ViewMode.LIST)

        override fun setViewMode(mode: ViewMode) {
            prefs.edit { putString(KEY_VIEW_MODE, mode.name) }
        }

        override fun sortOrder(): SortOrder = readEnum(KEY_SORT, SortOrder.NAME)

        override fun setSortOrder(order: SortOrder) {
            prefs.edit { putString(KEY_SORT, order.name) }
        }

        private inline fun <reified T : Enum<T>> readEnum(
            key: String,
            default: T,
        ): T {
            val stored = prefs.getString(key, null) ?: return default
            return enumValues<T>().firstOrNull { it.name == stored } ?: default
        }

        private companion object {
            const val PREFS_NAME = "library_preferences"
            const val KEY_VIEW_MODE = "view_mode"
            const val KEY_SORT = "sort_order"
        }
    }
