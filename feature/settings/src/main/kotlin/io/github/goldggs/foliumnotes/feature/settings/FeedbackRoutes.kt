package io.github.goldggs.foliumnotes.feature.settings

/** The two Feedback destinations, grouped so the Settings functions keep a short parameter list. */
internal class FeedbackRoutes(
    val onReportProblem: () -> Unit,
    val onSuggestion: () -> Unit,
)
