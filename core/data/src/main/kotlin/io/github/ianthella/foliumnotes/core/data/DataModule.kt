package io.github.ianthella.foliumnotes.core.data

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/** Binds the library repository, preferences, and settings to their implementations. */
@Module
@InstallIn(SingletonComponent::class)
public abstract class DataModule {
    @Binds
    /** Uses the file-backed repository. */
    public abstract fun bindLibraryRepository(impl: FileLibraryRepository): LibraryRepository

    @Binds
    /** Pages use the same file-backed repository, so both share one index. */
    public abstract fun bindPageRepository(impl: FileLibraryRepository): PageRepository

    @Binds
    /** Uses the SharedPreferences-backed choices. */
    public abstract fun bindLibraryPreferences(impl: SharedLibraryPreferences): LibraryPreferences

    @Binds
    /** Uses the SharedPreferences-backed settings. */
    public abstract fun bindAppSettingsStore(impl: SharedAppSettingsStore): AppSettingsStore

    /** Objects that need a constructed value rather than a binding. */
    public companion object {
        /** The crash trace lives in its own folder under the app's private storage. */
        @Provides
        @Singleton
        public fun provideCrashTraceStore(
            @ApplicationContext context: Context,
        ): CrashTraceStore = CrashTraceStore(File(context.filesDir, "crash"))
    }
}
