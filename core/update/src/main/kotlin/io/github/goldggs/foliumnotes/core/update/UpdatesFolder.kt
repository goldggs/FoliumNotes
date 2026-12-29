package io.github.goldggs.foliumnotes.core.update

import java.io.File

/** The private cache folder where a downloaded APK waits until it is installed or refused. */
public class UpdatesFolder(
    public val root: File,
)
