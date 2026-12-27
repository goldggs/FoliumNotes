package io.github.goldggs.foliumnotes

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/** Application entry point. Holds only dependency wiring. */
@HiltAndroidApp
class FoliumNotesApp : Application()
