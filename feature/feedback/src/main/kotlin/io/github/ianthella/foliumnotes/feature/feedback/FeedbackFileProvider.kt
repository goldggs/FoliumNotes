package io.github.ianthella.foliumnotes.feature.feedback

import androidx.core.content.FileProvider

/**
 * Shares the report text file through the share sheet. It is a subclass so the manifest merger keeps it apart
 * from the update module's provider, which uses the plain FileProvider class.
 */
public class FeedbackFileProvider : FileProvider()
