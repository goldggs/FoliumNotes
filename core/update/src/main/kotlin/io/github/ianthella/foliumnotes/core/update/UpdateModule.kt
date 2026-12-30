package io.github.ianthella.foliumnotes.core.update

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/** Binds the update network, package inspector, and dismissal store to their implementations. */
@Module
@InstallIn(SingletonComponent::class)
public abstract class UpdateModule {
    @Binds
    /** Uses HttpURLConnection for the two fixed release URLs. */
    public abstract fun bindUpdateHttp(impl: HttpUrlConnectionUpdateHttp): UpdateHttp

    @Binds
    /** Uses PackageManager for the installed build and the downloaded file. */
    public abstract fun bindApkInspector(impl: PackageManagerApkInspector): ApkInspector

    @Binds
    /** Uses a SharedPreferences file of its own. */
    public abstract fun bindDismissStore(impl: SharedUpdateDismissStore): UpdateDismissStore

    /** Objects that need a constructed value rather than a binding. */
    public companion object {
        /** The download folder is in the app's cache, and the FileProvider shares only that folder. */
        @Provides
        @Singleton
        public fun provideUpdatesFolder(
            @ApplicationContext context: Context,
        ): UpdatesFolder = UpdatesFolder(File(context.cacheDir, "updates"))
    }
}
