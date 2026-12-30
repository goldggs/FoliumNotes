package io.github.ianthella.foliumnotes.core.storage

import io.github.ianthella.foliumnotes.core.common.FailureReason
import io.github.ianthella.foliumnotes.core.common.Outcome
import io.github.ianthella.foliumnotes.core.ink.InkCodec
import io.github.ianthella.foliumnotes.core.ink.InkFormatException
import io.github.ianthella.foliumnotes.core.ink.InkPage
import io.github.ianthella.foliumnotes.core.ink.InkStroke
import io.github.ianthella.foliumnotes.core.ink.PageTemplate
import io.github.ianthella.foliumnotes.core.model.NodeId
import java.io.File
import java.nio.BufferUnderflowException

/**
 * Pages of a note. Metadata is in notes/<id>/pages/<n>.json, strokes in notes/<id>/ink/<n>.bin (spec 7.1, 7.2).
 * Page numbers start at 1 and have no gaps. A page without an ink file is blank. Files are the source of
 * truth: the page count is read from them and copied to the index (D49).
 */
@Suppress("TooManyFunctions") // Each method is one page operation; the file rules stay in one place (spec 7.1).
public class PageStore(
    private val root: File,
    private val index: LibraryIndex,
) {
    /** Number of pages the note has on disk. */
    @Synchronized
    public fun pageCount(noteId: NodeId): Outcome<Int> = noteGuarded(noteId) { countPages(noteId) }

    /** Page [number] with its template and strokes. A page whose ink file is damaged fails; the file is kept. */
    @Synchronized
    public fun loadPage(
        noteId: NodeId,
        number: Int,
    ): Outcome<InkPage> =
        noteGuarded(noteId) {
            val template = readTemplate(noteId, number)
            val ink = inkFile(noteId, number)
            val strokes: List<InkStroke> =
                if (ink.isFile) decodeInk(ink) else emptyList()
            InkPage(id = number.toString(), template = template, strokes = strokes)
        }

    /** Adds a blank page at the end of the note and records the new count in the index. Returns its number. */
    @Synchronized
    public fun addPage(
        noteId: NodeId,
        template: PageTemplate,
    ): Outcome<Int> =
        noteGuarded(noteId) {
            val number = countPages(noteId) + 1
            writeAtomically(pageFile(noteId, number), encodePageMeta(template))
            index.setPageCount(noteId, number)
            number
        }

    /**
     * Creates pages 1 to [count] for a PDF note. Each page file is blank; the PDF supplies the paper, and page n
     * is PDF page n. Fails if the note already has pages.
     */
    @Synchronized
    public fun createPdfPages(
        noteId: NodeId,
        count: Int,
    ): Outcome<Int> =
        noteGuarded(noteId) {
            require(count >= 1) { "A PDF needs at least one page" }
            require(countPages(noteId) == 0) { "The note already has pages" }
            for (number in 1..count) {
                writeAtomically(pageFile(noteId, number), encodePageMeta(PageTemplate.BLANK))
            }
            index.setPageCount(noteId, count)
            count
        }

    /** Writes the strokes of page [number]. The page must exist. The old ink stays if the write fails. */
    @Synchronized
    public fun saveInk(
        noteId: NodeId,
        number: Int,
        strokes: List<InkStroke>,
    ): Outcome<Unit> =
        noteGuarded(noteId) {
            readTemplate(noteId, number)
            writeBytesAtomically(inkFile(noteId, number), InkCodec.encode(strokes))
        }

    /**
     * Removes page [number] and shifts the pages after it down by one. Refuses to remove the last page.
     * Returns the new page count. Each file moves by one atomic rename; a crash between renames can leave the
     * pages after the cut hidden (not lost) until the next successful edit.
     */
    @Synchronized
    public fun deletePage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Int> =
        noteGuarded(noteId) {
            val count = countPages(noteId)
            if (count < 2 || number !in 1..count) throw LibraryFailure(FailureReason.INVALID_MOVE)
            pageFile(noteId, number).delete()
            inkFile(noteId, number).delete()
            for (n in number + 1..count) relocate(noteId, n, n - 1)
            index.setPageCount(noteId, count - 1)
            count - 1
        }

    /** Copies page [number] to the slot right after it. Later pages shift up. Returns the new page count. */
    @Synchronized
    public fun duplicatePage(
        noteId: NodeId,
        number: Int,
    ): Outcome<Int> =
        noteGuarded(noteId) {
            val count = countPages(noteId)
            if (number !in 1..count) throw LibraryFailure(FailureReason.NOT_FOUND)
            for (n in count downTo number + 1) relocate(noteId, n, n + 1)
            writeAtomically(pageFile(noteId, number + 1), pageFile(noteId, number).readText(Charsets.UTF_8))
            val ink = inkFile(noteId, number)
            if (ink.isFile) writeBytesAtomically(inkFile(noteId, number + 1), ink.readBytes())
            index.setPageCount(noteId, count + 1)
            count + 1
        }

    /** Moves page [from] so it ends at position [to]. The other pages keep their order. */
    @Synchronized
    public fun movePage(
        noteId: NodeId,
        from: Int,
        to: Int,
    ): Outcome<Unit> =
        noteGuarded(noteId) {
            val count = countPages(noteId)
            if (from !in 1..count || to !in 1..count) throw LibraryFailure(FailureReason.INVALID_MOVE)
            if (from == to) return@noteGuarded Unit
            val spare = count + 1
            relocate(noteId, from, spare)
            if (from < to) {
                for (n in from + 1..to) relocate(noteId, n, n - 1)
            } else {
                for (n in from - 1 downTo to) relocate(noteId, n, n + 1)
            }
            relocate(noteId, spare, to)
        }

    /** Moves the files of page [from] into the free slot [to]. Ink is moved only when it exists. */
    private fun relocate(
        noteId: NodeId,
        from: Int,
        to: Int,
    ) {
        val json = pageFile(noteId, from)
        val ink = inkFile(noteId, from)
        inkFile(noteId, to).delete()
        if (!json.renameTo(pageFile(noteId, to))) throw LibraryFailure(FailureReason.UNKNOWN)
        if (ink.isFile && !ink.renameTo(inkFile(noteId, to))) throw LibraryFailure(FailureReason.UNKNOWN)
    }

    private fun readTemplate(
        noteId: NodeId,
        number: Int,
    ): PageTemplate {
        val file = pageFile(noteId, number)
        if (!file.isFile) throw LibraryFailure(FailureReason.NOT_FOUND)
        return decodePageMeta(file.readText(Charsets.UTF_8))
    }

    private fun decodeInk(file: File): List<InkStroke> =
        try {
            InkCodec.decode(file.readBytes())
        } catch (ignored: InkFormatException) {
            throw LibraryFailure(FailureReason.UNREADABLE)
        } catch (ignored: BufferUnderflowException) {
            throw LibraryFailure(FailureReason.UNREADABLE)
        }

    private fun countPages(noteId: NodeId): Int {
        var number = 0
        while (pageFile(noteId, number + 1).isFile) number++
        return number
    }

    private fun noteDirectory(noteId: NodeId): File = File(root, "${LibraryStore.NOTES_DIR}/${noteId.value}")

    private fun pageFile(
        noteId: NodeId,
        number: Int,
    ): File = File(noteDirectory(noteId), "pages/$number.json")

    private fun inkFile(
        noteId: NodeId,
        number: Int,
    ): File = File(noteDirectory(noteId), "ink/$number.bin")

    /** Checks the note exists on disk, then runs [block] with the same error mapping as the library store. */
    private fun <T> noteGuarded(
        noteId: NodeId,
        block: () -> T,
    ): Outcome<T> =
        guarded {
            if (!File(noteDirectory(noteId), LibraryStore.NOTE_FILE).isFile) {
                throw LibraryFailure(FailureReason.NOT_FOUND)
            }
            block()
        }
}
