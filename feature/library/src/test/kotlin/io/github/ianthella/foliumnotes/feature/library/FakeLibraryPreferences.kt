package io.github.ianthella.foliumnotes.feature.library

import io.github.ianthella.foliumnotes.core.data.LibraryPreferences
import io.github.ianthella.foliumnotes.core.model.SortOrder
import io.github.ianthella.foliumnotes.core.model.ViewMode

internal class FakeLibraryPreferences : LibraryPreferences {
    private var mode = ViewMode.LIST
    private var order = SortOrder.NAME

    override fun viewMode(): ViewMode = mode

    override fun setViewMode(mode: ViewMode) {
        this.mode = mode
    }

    override fun sortOrder(): SortOrder = order

    override fun setSortOrder(order: SortOrder) {
        this.order = order
    }
}
