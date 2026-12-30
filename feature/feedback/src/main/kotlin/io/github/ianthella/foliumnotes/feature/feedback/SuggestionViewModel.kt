package io.github.ianthella.foliumnotes.feature.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.common.Endpoints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Everything the suggestion screens show. */
public data class SuggestionState(
    val loading: Boolean = true,
    val step: FeedbackStep = FeedbackStep.COMPOSE,
    val title: String = "",
    val category: SuggestionCategory? = null,
    val description: String = "",
    val available: List<SuggestionItem> = emptyList(),
    val selected: Set<SuggestionItem> = emptySet(),
    val composeProblem: ReportProblem? = null,
    val previewTitle: String = "",
    val previewDescription: String = "",
    val previewText: String = "",
    val previewProblem: ReportProblem? = null,
    val unavailable: Boolean = false,
    val sending: Boolean = false,
    val sent: Boolean = false,
    val failed: Boolean = false,
)

/**
 * Drives the suggestion composer, preview, and send. While [Endpoints.SUGGESTIONS_ENDPOINT] is empty, sending is
 * refused with a visible message and nothing leaves the device.
 */
@HiltViewModel
public class SuggestionViewModel
    @Inject
    constructor(
        private val facts: DeviceFactsSource,
        private val transport: ReportTransport,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(SuggestionState())

        /** The state the screen draws from. */
        public val state: StateFlow<SuggestionState> = mutable.asStateFlow()

        private var values: Map<SuggestionItem, String> = emptyMap()
        private var appRoots: List<String> = emptyList()
        private var preview: SuggestionPreview? = null

        /** Loads the diagnostics for [report]. Runs once. */
        public fun open(report: ReportContext) {
            if (!mutable.value.loading) return
            viewModelScope.launch {
                val loaded = withContext(Dispatchers.IO) { SuggestionText.availableValues(report, facts) }
                values = loaded
                appRoots = withContext(Dispatchers.IO) { facts.appRoots() }
                mutable.value =
                    mutable.value.copy(
                        loading = false,
                        available = loaded.keys.sortedBy { it.ordinal },
                        selected = SuggestionText.defaultSelection(loaded.keys),
                    )
            }
        }

        /** Updates the title field. */
        public fun onTitle(text: String) {
            mutable.value = mutable.value.copy(title = text, composeProblem = null)
        }

        /** Updates the description field. */
        public fun onDescription(text: String) {
            mutable.value = mutable.value.copy(description = text, composeProblem = null)
        }

        /** Chooses the category, which is required. */
        public fun onCategory(category: SuggestionCategory) {
            mutable.value = mutable.value.copy(category = category, composeProblem = null)
        }

        /** Turns one diagnostic on or off. */
        public fun onToggle(item: SuggestionItem) {
            val current = mutable.value.selected
            val next = if (item in current) current - item else current + item
            mutable.value = mutable.value.copy(selected = next)
        }

        /** Checks the required fields and moves to the preview. Nothing leaves the device here. */
        public fun onPreview() {
            val current = mutable.value
            val problem = SuggestionText.problemWith(current.title, current.description, current.category)
            if (problem != null) {
                mutable.value = current.copy(composeProblem = problem)
                return
            }
            mutable.value =
                current.copy(
                    step = FeedbackStep.PREVIEW,
                    previewTitle = current.title,
                    previewDescription = current.description,
                    composeProblem = null,
                    unavailable = false,
                )
            rebuildPreview()
        }

        /** Edits the title and description inside the preview. The text is rebuilt with redaction. */
        public fun onPreviewEdit(
            title: String,
            description: String,
        ) {
            mutable.value = mutable.value.copy(previewTitle = title, previewDescription = description)
            rebuildPreview()
        }

        /** Returns from the preview to the composer with the entered text kept. */
        public fun backToEdit() {
            mutable.value = mutable.value.copy(step = FeedbackStep.COMPOSE)
        }

        /** Posts the previewed suggestion. Only this action sends anything. */
        public fun onSend() {
            val current = mutable.value
            val built = preview ?: return
            if (current.sending || current.previewProblem != null) return
            if (Endpoints.SUGGESTIONS_ENDPOINT.isBlank()) {
                mutable.value = current.copy(unavailable = true)
                return
            }
            mutable.value = current.copy(sending = true, unavailable = false)
            viewModelScope.launch {
                val outcome =
                    transport.post(Endpoints.SUGGESTIONS_ENDPOINT, SuggestionText.toJson(built).toString())
                val base = mutable.value.copy(sending = false, step = FeedbackStep.RESULT)
                mutable.value =
                    when (outcome) {
                        is SendOutcome.Sent -> base.copy(sent = true)
                        SendOutcome.Failed -> base.copy(failed = true)
                    }
            }
        }

        private fun rebuildPreview() {
            val current = mutable.value
            val category = current.category ?: return
            val draft =
                SuggestionDraft(
                    title = current.previewTitle,
                    category = category,
                    description = current.previewDescription,
                    selected = current.selected,
                )
            val built = SuggestionText.preview(draft, values, appRoots)
            preview = built
            mutable.value =
                current.copy(
                    previewText = SuggestionText.plainText(built),
                    previewProblem = SuggestionText.problemWith(built.title, built.description, built.category),
                )
        }
    }
