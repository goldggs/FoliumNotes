package io.github.goldggs.foliumnotes.core.data

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.goldggs.foliumnotes.core.ink.PenType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** [AppSettingsStore] kept in SharedPreferences. One instance, so every screen sees the same choices. */
@Singleton
public class SharedAppSettingsStore
    @Inject
    constructor(
        @ApplicationContext context: Context,
    ) : AppSettingsStore {
        private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        private val mutable = MutableStateFlow(readAll())
        override val settings: StateFlow<AppSettings> = mutable.asStateFlow()

        override fun update(change: (AppSettings) -> AppSettings) {
            val next = change(mutable.value)
            prefs.edit {
                putString(KEY_THEME, next.theme.name)
                putString(KEY_PEN, next.defaultPen.name)
                putInt(KEY_COLOR, next.defaultColorArgb)
                putBoolean(KEY_PRESSURE, next.pressureResponse)
                putBoolean(KEY_FINGER, next.fingerDrawing)
                putBoolean(KEY_CENTIMETRES, next.rulerCentimetres)
            }
            mutable.value = next
        }

        private fun readAll(): AppSettings {
            val defaults = AppSettings()
            return AppSettings(
                theme = AppSettingsCodec.theme(prefs.getString(KEY_THEME, null)),
                defaultPen = AppSettingsCodec.pen(prefs.getString(KEY_PEN, null)),
                defaultColorArgb = AppSettingsCodec.color(prefs.getInt(KEY_COLOR, defaults.defaultColorArgb)),
                pressureResponse = prefs.getBoolean(KEY_PRESSURE, defaults.pressureResponse),
                fingerDrawing = prefs.getBoolean(KEY_FINGER, defaults.fingerDrawing),
                rulerCentimetres = prefs.getBoolean(KEY_CENTIMETRES, defaults.rulerCentimetres),
            )
        }

        private companion object {
            const val PREFS_NAME = "app_settings"
            const val KEY_THEME = "theme"
            const val KEY_PEN = "default_pen"
            const val KEY_COLOR = "default_color"
            const val KEY_PRESSURE = "pressure_response"
            const val KEY_FINGER = "finger_drawing"
            const val KEY_CENTIMETRES = "ruler_centimetres"
        }
    }
