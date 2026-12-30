package io.github.ianthella.foliumnotes.feature.feedback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ReportTransportTest {
    @Test
    fun readsTheIssueNumberFromTheRelayReply() {
        assertThat(HttpReportTransport.parseIssueNumber("{\"ok\":true,\"issueNumber\":42}")).isEqualTo(42)
    }

    @Test
    fun returnsNullWhenTheReplyHasNoIssueNumber() {
        assertThat(HttpReportTransport.parseIssueNumber("{\"ok\":true}")).isNull()
        assertThat(HttpReportTransport.parseIssueNumber("not json")).isNull()
    }
}
