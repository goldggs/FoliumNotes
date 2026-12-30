package io.github.ianthella.foliumnotes

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.ianthella.foliumnotes.core.data.LibraryRepository

/**
 * Lets instrumented tests reach the app's own library repository, the one the library screen reads from. The app does
 * not use this entry point itself.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface LibraryTestAccess {
    fun libraryRepository(): LibraryRepository
}
