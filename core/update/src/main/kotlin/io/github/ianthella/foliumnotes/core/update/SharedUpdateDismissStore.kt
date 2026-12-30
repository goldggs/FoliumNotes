package io.github.ianthella.foliumnotes.core.update

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** [UpdateDismissStore] kept in its own SharedPreferences file, separate from the user's settings. */
@Singleton
public class SharedUpdateDismissStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : UpdateDismissStore {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        override fun dismissedVersionCode(): Int = prefs.getInt(KEY_DISMISSED, 0)

        override fun dismiss(versionCode: Int) {
            prefs.edit { putInt(KEY_DISMISSED, versionCode) }
        }

        private companion object {
            const val PREFS_NAME = "app_update"
            const val KEY_DISMISSED = "dismissed_version_code"
        }
    }
