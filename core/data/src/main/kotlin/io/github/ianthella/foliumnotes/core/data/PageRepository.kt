package io.github.ianthella.foliumnotes.core.data
import android.graphics.Bitmap
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.model.NodeId

/**
 * Pages of a note (spec 7.1, 7.2). Page numbers start at 1. Every call returns an [Outcome]; no exception
 * leaves this layer. Implementations never delete a page file they do not own.
 */
public interface PageRepository {
    /** Number of pages the note has. */
    public suspend fun pageCount(noteId: NodeId): Outcome<Int>

    /** Page [number] with its template and strokes. */
    public suspend fun loadPage(
        noteId: NodeId,
        number: Int,
    ): Outcome<InkPage>

    /** Page [number] of a PDF note as a bitmap of the page box. Fails when the PDF cannot be rendered. */
    public suspend fun renderPdfPage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Bitmap>

    /** Closes the PDF file of [noteId] if it is open. Pages are rendered again when they are needed. */
    public suspend fun releasePdf(noteId: NodeId)

    /** Adds a blank page at the end. Returns its number. */
    public suspend fun addPage(
        noteId: NodeId,
        template: PageTemplate,
    ): Outcome<Int>

    /** Saves the strokes of page [number]. */
    public suspend fun saveInk(
        noteId: NodeId,
        number: Int,
        strokes: List<InkStroke>,
    ): Outcome<Unit>

    /** Removes page [number]. Refused for the last page. Returns the new page count. */
    public suspend fun deletePage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Int>

    /** Copies page [number] to the slot after it. Returns the new page count. */
    public suspend fun duplicatePage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Int>

    /** Moves page [from] so it ends at position [to]. */
    public suspend fun movePage(
        noteId: NodeId,
        from: Int,
        to: Int,
    ): Outcome<Unit>
}
