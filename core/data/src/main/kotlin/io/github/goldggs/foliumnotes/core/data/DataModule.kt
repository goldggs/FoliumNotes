package io.github.goldggs.foliumnotes.core.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the library repository and preferences to their implementations. */
@Module
@InstallIn(SingletonComponent::class)
public abstract class DataModule {
    @Binds
    /** Uses the file-backed repository. */
    public abstract fun bindLibraryRepository(impl: FileLibraryRepository): LibraryRepository

    @Binds
    /** Uses the SharedPreferences-backed choices. */
    public abstract fun bindLibraryPreferences(impl: SharedLibraryPreferences): LibraryPreferences
}
