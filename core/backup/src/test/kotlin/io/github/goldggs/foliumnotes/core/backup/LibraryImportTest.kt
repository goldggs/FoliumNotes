package io.github.goldggs.foliumnotes.core.backup

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LibraryImportTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val inkBytes = byteArrayOf(0x46, 0x4E, 0x49, 0x4B, 1, 0, 0, 0, 0, 0)
    private val pdfBytes = ByteArray(200) { (it * 7).toByte() }

    private fun library(): File {
        val root = temp.newFolder("library")

        fun put(
            path: String,
            text: String,
        ) = File(root, path).apply { parentFile!!.mkdirs() }.writeText(text)

        fun putBytes(
            path: String,
            bytes: ByteArray,
        ) = File(
            root,
            path,
        ).apply { parentFile!!.mkdirs() }.writeBytes(bytes)
        put("format.json", """{"format":"foliumnotes-library","version":1}""")
        put(
            "folders/F1/folder.json",
            """{"version":1,"id":"F1","parentId":null,"name":"Work","created":1,"modified":1}""",
        )
        put(
            "folders/F2/folder.json",
            """{"version":1,"id":"F2","parentId":"F1","name":"Sub","created":1,"modified":1}""",
        )
        put(
            "folders/F3/folder.json",
            """{"version":1,"id":"F3","parentId":null,"name":"Home","created":1,"modified":1}""",
        )
        put(
            "notes/N1/note.json",
            """{"version":1,"id":"N1","folderId":"F2","title":"Cells","kind":"HANDWRITTEN","created":1,"modified":1}""",
        )
        put("notes/N1/pages/1.json", """{"version":1,"template":"LINED"}""")
        putBytes("notes/N1/ink/1.bin", inkBytes)
        put(
            "notes/N2/note.json",
            """{"version":1,"id":"N2","folderId":null,"title":"Loose","kind":"HANDWRITTEN","created":1,"modified":1}""",
        )
        put(
            "notes/N3/note.json",
            """{"version":1,"id":"N3","folderId":"F1","title":"Paper","kind":"PDF","created":1,"modified":1}""",
        )
        putBytes("notes/N3/pdf/source.pdf", pdfBytes)
        put("notes/N3/pages/1.json", """{"version":1}""")
        return root
    }

    private fun counterIds(): () -> String {
        var n = 0
        return { "id-${++n}" }
    }

    private fun folder(
        id: String,
        parent: String?,
        version: Int = 1,
    ): ByteArray {
        val parentJson = if (parent == null) "null" else "\"$parent\""
        val text = """{"version":$version,"id":"$id","parentId":$parentJson,"name":"n","created":1,"modified":1}"""
        return text.toByteArray()
    }

    private fun note(
        id: String,
        folder: String,
    ): ByteArray =
        """{"version":1,"id":"$id","folderId":"$folder","title":"x","kind":"HANDWRITTEN","created":1,"modified":1}"""
            .toByteArray()

    /** A note at the top level of the library, with no folder. */
    private fun looseNote(id: String): ByteArray =
        """{"version":1,"id":"$id","folderId":null,"title":"x","kind":"HANDWRITTEN","created":1,"modified":1}"""
            .toByteArray()

    private fun json(bytes: ByteArray) = Json.parseToJsonElement(bytes.toString(Charsets.UTF_8)).jsonObject

    @Test
    fun aFolderExportContainsOnlyItsSubtree() {
        val files = LibraryExport.collect(library(), "F1")
        assertThat(files.keys).containsExactly(
            "folders/F1/folder.json",
            "folders/F2/folder.json",
            "notes/N1/note.json",
            "notes/N1/pages/1.json",
            "notes/N1/ink/1.bin",
            "notes/N3/note.json",
            "notes/N3/pdf/source.pdf",
            "notes/N3/pages/1.json",
        )
    }

    @Test
    fun aWholeLibraryExportContainsEverything() {
        val files = LibraryExport.collect(library(), null)
        assertThat(files.keys).containsAtLeast("folders/F3/folder.json", "notes/N2/note.json")
    }

    @Test
    fun anImportGivesEveryItemANewIdAndKeepsEveryAssetByte() {
        val files = LibraryExport.collect(library(), null)
        val plan =
            LibraryImport.planImport(
                files,
                "Restored",
                parentId = "TARGET",
                createdAt = 9,
                newId = counterIds(),
            )
        assertThat(plan).isInstanceOf(ImportPlan.Ready::class.java)
        val ready = plan as ImportPlan.Ready
        val wrapper = ready.wrapperId

        val wrapperJson = json(ready.files.getValue("folders/$wrapper/folder.json"))
        assertThat(wrapperJson["parentId"]!!.jsonPrimitive.content).isEqualTo("TARGET")
        assertThat(wrapperJson["name"]!!.jsonPrimitive.content).isEqualTo("Restored")

        // New IDs are checked by content, not by number.
        val byName = ready.files.filterKeys { it.endsWith("/folder.json") }.mapValues { json(it.value) }
        val work = byName.values.single { it["name"]!!.jsonPrimitive.content == "Work" }
        val sub = byName.values.single { it["name"]!!.jsonPrimitive.content == "Sub" }
        val home = byName.values.single { it["name"]!!.jsonPrimitive.content == "Home" }
        assertThat(work["parentId"]!!.jsonPrimitive.content).isEqualTo(wrapper)
        assertThat(sub["parentId"]!!.jsonPrimitive.content).isEqualTo(work["id"]!!.jsonPrimitive.content)
        assertThat(home["parentId"]!!.jsonPrimitive.content).isEqualTo(wrapper)
        assertThat(setOf(work["id"]!!, sub["id"]!!, home["id"]!!).map { it.jsonPrimitive.content }).doesNotContain("F1")

        val workId = work["id"]!!.jsonPrimitive.content
        val notes = ready.files.filterKeys { it.endsWith("/note.json") }.mapValues { json(it.value) }
        val cells = notes.values.single { it["title"]!!.jsonPrimitive.content == "Cells" }
        assertThat(cells["folderId"]!!.jsonPrimitive.content).isEqualTo(sub["id"]!!.jsonPrimitive.content)
        val loose = notes.values.single { it["title"]!!.jsonPrimitive.content == "Loose" }
        assertThat(loose["folderId"]!!.jsonPrimitive.content).isEqualTo(wrapper)
        val paper = notes.values.single { it["title"]!!.jsonPrimitive.content == "Paper" }
        assertThat(paper["folderId"]!!.jsonPrimitive.content).isEqualTo(workId)

        val cellsDir = "notes/${cells["id"]!!.jsonPrimitive.content}"
        assertThat(ready.files.getValue("$cellsDir/ink/1.bin")).isEqualTo(inkBytes)
        val paperDir = "notes/${paper["id"]!!.jsonPrimitive.content}"
        assertThat(ready.files.getValue("$paperDir/pdf/source.pdf")).isEqualTo(pdfBytes)
        assertThat(ready.files.keys.none { it.contains("N1") || it.contains("F2") }).isTrue()
    }

    @Test
    fun aFullArchiveRoundTripRestoresEveryAssetByte() {
        val source = library()
        val collected = LibraryExport.collect(source, null)
        val archive = java.io.ByteArrayOutputStream()
        BackupWriter.write(collected, appVersion = "t", createdAt = "2026-12-27T00:00:00Z", out = archive)
        val read = BackupReader.read(java.io.ByteArrayInputStream(archive.toByteArray()))
        assertThat(read).isInstanceOf(BackupResult.Valid::class.java)
        val valid = read as BackupResult.Valid
        val ready = LibraryImport.planImport(valid.files, "Back", null, 5, counterIds()) as ImportPlan.Ready
        val target = temp.newFolder("restored")
        for ((path, bytes) in ready.files) File(target, path).apply { parentFile!!.mkdirs() }.writeBytes(bytes)
        val restoredPdf = target.walkTopDown().single { it.name == "source.pdf" }
        val restoredInk = target.walkTopDown().single { it.name == "1.bin" && it.parentFile.name == "ink" }
        assertThat(restoredPdf.readBytes()).isEqualTo(pdfBytes)
        assertThat(restoredInk.readBytes()).isEqualTo(inkBytes)
        // Every page and note asset that was exported is present under a new note directory.
        val exportedAssets = collected.keys.filter { it.startsWith("notes/") && !it.endsWith("note.json") }
        assertThat(exportedAssets).hasSize(4)
        assertThat(target.walkTopDown().count { it.isFile && it.path.contains("/notes/") }).isEqualTo(
            exportedAssets.size + 3,
        )
    }

    @Test
    fun anImportedArchiveCanBeWrittenIntoAnEmptyLibrary() {
        val files = LibraryExport.collect(library(), null)
        val ready = LibraryImport.planImport(files, "Restored", null, 9, counterIds()) as ImportPlan.Ready
        val target = temp.newFolder("empty")
        for ((path, bytes) in ready.files) File(target, path).apply { parentFile!!.mkdirs() }.writeBytes(bytes)
        val again = LibraryExport.collect(target, null)
        assertThat(again.keys).contains("folders/${ready.wrapperId}/folder.json")
        assertThat(again.size).isEqualTo(ready.files.size)
    }

    private fun refused(files: Map<String, ByteArray>): BackupProblem {
        val plan = LibraryImport.planImport(files, "X", null, 1, counterIds())
        assertThat(plan).isInstanceOf(ImportPlan.Refused::class.java)
        return (plan as ImportPlan.Refused).problem
    }

    @Test
    fun aFileOutsideTheLibraryLayoutIsRefused() {
        val files = LibraryExport.collect(library(), null) + mapOf("folders/F1/evil.txt" to byteArrayOf(1))
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aNoteFileWithAnUnknownNameIsRefused() {
        val files = LibraryExport.collect(library(), null) + mapOf("notes/N2/extra.bin" to byteArrayOf(1))
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aNoteFolderMissingFromTheArchiveIsRefused() {
        val files = LibraryExport.collect(library(), "F1").toMutableMap()
        files["notes/N9/note.json"] =
            note("N9", "GONE")
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aCyclicFolderTreeIsRefused() {
        val files =
            mapOf(
                "folders/A/folder.json" to folder("A", "B"),
                "folders/B/folder.json" to folder("B", "A"),
            )
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun anAssetWithoutItsNoteIsRefused() {
        val files = mapOf("notes/N7/ink/1.bin" to inkBytes)
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aNewerLibraryVersionIsRefused() {
        val files =
            mapOf(
                "folders/A/folder.json" to folder("A", null, version = 2),
            )
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aSubtreeExportStandsAloneAndImportsUnderTheWrapper() {
        val files = LibraryExport.collect(library(), "F2")
        assertThat(files.keys).containsExactly(
            "folders/F2/folder.json",
            "notes/N1/note.json",
            "notes/N1/pages/1.json",
            "notes/N1/ink/1.bin",
        )
        assertThat(json(files.getValue("folders/F2/folder.json"))["parentId"]).isEqualTo(JsonNull)

        val ready = LibraryImport.planImport(files, "Sub only", null, 1, counterIds()) as ImportPlan.Ready
        val folders = ready.files.filterKeys { it.endsWith("/folder.json") }.mapValues { json(it.value) }
        val sub = folders.values.single { it["name"]!!.jsonPrimitive.content == "Sub" }
        assertThat(folders.keys).containsExactly(
            "folders/${sub["id"]!!.jsonPrimitive.content}/folder.json",
            "folders/${ready.wrapperId}/folder.json",
        )
        assertThat(sub["parentId"]!!.jsonPrimitive.content).isEqualTo(ready.wrapperId)
        val cells = ready.files.filterKeys { it.endsWith("/note.json") }.values.single().let { json(it) }
        assertThat(cells["folderId"]!!.jsonPrimitive.content).isEqualTo(sub["id"]!!.jsonPrimitive.content)
    }

    @Test
    fun everyReferenceInAnImportPointsAtAnItemOfTheImport() {
        val ready =
            LibraryImport.planImport(LibraryExport.collect(library(), null), "All", "TARGET", 1, counterIds())
                as ImportPlan.Ready
        val folderIds =
            ready.files.filterKeys { it.endsWith("/folder.json") }.values.map {
                json(it)["id"]!!.jsonPrimitive.content
            }.toSet()
        for ((path, bytes) in ready.files) {
            val obj = json(bytes)
            // The wrapper's parent is the target folder, which is not part of the import.
            if (path.endsWith("/folder.json") && path != "folders/${ready.wrapperId}/folder.json") {
                val parent = obj["parentId"]?.takeUnless { it is JsonNull }?.jsonPrimitive?.content
                assertThat(parent == null || parent in folderIds).isTrue()
            }
            if (path.endsWith("/note.json")) {
                assertThat(obj["folderId"]!!.jsonPrimitive.content in folderIds).isTrue()
            }
        }
        // The old IDs from the source library appear nowhere in the import.
        val text = ready.files.values.joinToString("\n") { it.toString(Charsets.UTF_8) }
        for (old in listOf("F1", "F2", "F3", "N1", "N2", "N3")) {
            assertThat(text).doesNotContain("\"$old\"")
        }
    }

    @Test
    fun aFolderWhoseParentIsNotInTheArchiveIsRefused() {
        val files = mapOf("folders/A/folder.json" to folder("A", "GONE"))
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aNoteWhoseJsonCannotBeReadIsRefused() {
        val files = LibraryExport.collect(library(), null) + mapOf("notes/N2/note.json" to "{not json".toByteArray())
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aFolderWithoutAVersionIsRefused() {
        val text = """{"id":"A","parentId":null,"name":"n","created":1,"modified":1}"""
        assertThat(refused(mapOf("folders/A/folder.json" to text.toByteArray()))).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aFolderIdWithUnsafeCharactersIsRefused() {
        assertThat(refused(mapOf("folders/bad.id/folder.json" to folder("bad.id", null))))
            .isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun anInkFileWithAnUnknownNameIsRefused() {
        val files =
            mapOf(
                "notes/N2/note.json" to looseNote("N2"),
                "notes/N2/ink/x.bin" to inkBytes,
            )
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aPageFileWithAnUnknownNameIsRefused() {
        val files =
            mapOf(
                "notes/N2/note.json" to looseNote("N2"),
                "notes/N2/pages/one.json" to """{"version":1}""".toByteArray(),
            )
        assertThat(refused(files)).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aNewerNoteVersionIsRefused() {
        val text =
            """{"version":2,"id":"N2","folderId":null,"title":"x","kind":"HANDWRITTEN","created":1,"modified":1}"""
        assertThat(refused(mapOf("notes/N2/note.json" to text.toByteArray()))).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }

    @Test
    fun aFolderThatIsItsOwnParentIsRefused() {
        assertThat(refused(mapOf("folders/A/folder.json" to folder("A", "A")))).isEqualTo(BackupProblem.NOT_A_LIBRARY)
    }
}
