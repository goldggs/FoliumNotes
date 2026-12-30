package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.backup.BackupProblem
import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.model.NodeId

/** The outcome of restoring a `.fnbackup`. A refused or failed restore changes nothing in the library. */
public sealed interface RestoreResult {
    /** The restore finished. [folder] is the new folder that holds the restored items. */
    public class Restored(
        public val folder: NodeId,
    ) : RestoreResult

    /** The archive was checked and refused for [problem]. */
    public class Refused(
        public val problem: BackupProblem,
    ) : RestoreResult

    /** The archive could not be restored because of [reason]. */
    public class Failed(
        public val reason: FailureReason,
    ) : RestoreResult
}
