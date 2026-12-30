package io.github.ianthella.foliumnotes.feature.feedback

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Binds the report transport and the device facts to their Android implementations. */
@Module
@InstallIn(SingletonComponent::class)
public abstract class FeedbackModule {
    /** Uses the platform HTTP client for reports. */
    @Binds
    public abstract fun bindTransport(impl: HttpReportTransport): ReportTransport

    /** Reads device facts from Android. */
    @Binds
    public abstract fun bindFacts(impl: AndroidDeviceFacts): DeviceFactsSource
}
