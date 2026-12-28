package io.github.goldggs.foliumnotes.core.storage

import io.github.goldggs.foliumnotes.core.common.FailureReason
import io.github.goldggs.foliumnotes.core.common.Outcome
import io.github.goldggs.foliumnotes.core.ink.InkCodec
import io.github.goldggs.foliumnotes.core.ink.InkFormatException
import io.github.goldggs.foliumnotes.core.ink.InkPage
import io.github.goldggs.foliumnotes.core.ink.InkStroke
import io.github.goldggs.foliumnotes.core.ink.PageTemplate
import io.github.goldggs.foliumnotes.core.model.NodeId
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
