package io.github.ianthella.foliumnotes.feature.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.ianthella.foliumnotes.core.common.Endpoints
import io.github.ianthella.foliumnotes.core.data.CrashTraceStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Where the composer is in the flow. Nothing is sent before [PREVIEW] and the explicit send action. */
public enum class FeedbackStep { COMPOSE, PREVIEW, RESULT }

/** Everything the composer, preview, and result screens show. */
public data class FeedbackState(
    val loading: Boolean = true,
    val step: FeedbackStep = FeedbackStep.COMPOSE,
    val title: String = "",
    val category: ReportCategory = ReportCategory.OTHER,
    val description: String = "",
    val available: List<ReportItem> = emptyList(),
    val selected: Set<ReportItem> = emptySet(),
    val composeProblem: ReportProblem? = null,
    val previewTitle: String = "",
    val previewDescription: String = "",
    val previewText: String = "",
    val previewProblem: ReportProblem? = null,
    val sending: Boolean = false,
    val sentIssue: Int? = null,
    val sent: Boolean = false,
    val failed: Boolean = false,
)

/** Drives the report composer, the preview, and the send. Loads diagnostics off the main thread. */
@HiltViewModel
public class FeedbackViewModel
    @Inject
    constructor(
        private val crashTraces: CrashTraceStore,
        private val facts: DeviceFactsSource,
        private val transport: ReportTransport,
    ) : ViewModel() {
        private val mutable = MutableStateFlow(FeedbackState())

        /** The state the screen draws from. */
        public val state: StateFlow<FeedbackState> = mutable.asStateFlow()

        private var values: Map<ReportItem, String> = emptyMap()
        private var appRoots: List<String> = emptyList()
        private var preview: ReportPreview? = null
        private var crashIncluded = false

        /** Loads the diagnostics for [report]. [crashReview] preselects the Crash category. Runs once. */
        public fun open(
            report: ReportContext,
            crashReview: Boolean,
        ) {
            if (!mutable.value.loading) return
            viewModelScope.launch {
                val loaded =
                    withContext(Dispatchers.IO) {
                        ReportText.availableValues(report, facts, crashTraces.read())
                    }
                values = loaded
                appRoots = facts.appRoots()
                mutable.value =
                    mutable.value.copy(
                        loading = false,
                        category = if (crashReview) ReportCategory.CRASH else ReportCategory.OTHER,
                        available = loaded.keys.sortedBy { it.ordinal },
                        selected = ReportText.defaultSelection(loaded.keys),
                    )
            }
        }

        /** Updates the title field of the composer. */
        public fun onTitle(text: String) {
            mutable.value = mutable.value.copy(title = text, composeProblem = null)
        }

        /** Updates the description field of the composer. */
        public fun onDescription(text: String) {
            mutable.value = mutable.value.copy(description = text, composeProblem = null)
        }

        /** Chooses the category. */
        public fun onCategory(category: ReportCategory) {
            mutable.value = mutable.value.copy(category = category)
        }

        /** Turns one diagnostic on or off. */
        public fun onToggle(item: ReportItem) {
            val current = mutable.value.selected
            val next = if (item in current) current - item else current + item
            mutable.value = mutable.value.copy(selected = next)
        }

        /** Checks the fields and moves to the preview. Nothing leaves the device here. */
        public fun onPreview() {
            val current = mutable.value
            val problem = ReportText.problemWith(current.title, current.description)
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
                )
            rebuildPreview()
        }

        /** Edits the title and description inside the preview. The preview text is rebuilt with redaction. */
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

        /** Posts the previewed report. Only this action sends anything. */
        public fun onSend() {
            val current = mutable.value
            val report = preview ?: return
            if (current.sending || current.previewProblem != null) return
            crashIncluded = ReportItem.CRASH_TRACE in current.selected && ReportItem.CRASH_TRACE in values
            mutable.value = current.copy(sending = true)
            viewModelScope.launch {
                val outcome = transport.post(Endpoints.BUG_REPORT_ENDPOINT, ReportText.toJson(report).toString())
                val base = mutable.value.copy(sending = false, step = FeedbackStep.RESULT)
                mutable.value =
                    when (outcome) {
                        is SendOutcome.Sent -> {
                            if (crashIncluded) withContext(Dispatchers.IO) { crashTraces.clear() }
                            base.copy(sent = true, sentIssue = outcome.issueNumber)
                        }
                        SendOutcome.Failed -> base.copy(failed = true)
                    }
            }
        }

        private fun rebuildPreview() {
            val current = mutable.value
            val draft =
                ReportDraft(
                    title = current.previewTitle,
                    category = current.category,
                    description = current.previewDescription,
                    selected = current.selected,
                )
            val built = ReportText.preview(draft, values, appRoots)
            preview = built
            mutable.value =
                current.copy(
                    previewText = ReportText.plainText(built),
                    previewProblem = ReportText.problemWith(built.title, built.description),
                )
        }
    }
