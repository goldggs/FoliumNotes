package io.github.ianthella.foliumnotes.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FolderTreeTest {
    private fun folder(
        id: String,
        parent: String?,
    ) = Folder(NodeId(id), parent?.let { NodeId(it) }, id, 0L, 0L)

    private val folders =
        listOf(
            folder("root", null),
            folder("child", "root"),
            folder("grandchild", "child"),
            folder("sibling", "root"),
        )

    @Test
    fun subtreeIncludesRootAndAllDescendants() {
        assertThat(FolderTree.subtreeIds(folders, NodeId("child")).map { it.value })
            .containsExactly("child", "grandchild")
    }

    @Test
    fun pathRunsFromRootToTarget() {
        assertThat(FolderTree.path(folders, NodeId("grandchild")).map { it.id.value })
            .containsExactly("root", "child", "grandchild")
            .inOrder()
    }

    @Test
    fun pathIsEmptyForRootAndUnknownIds() {
        assertThat(FolderTree.path(folders, null)).isEmpty()
        assertThat(FolderTree.path(folders, NodeId("missing"))).isEmpty()
    }

    @Test
    fun cannotMoveFolderIntoItself() {
        assertThat(FolderTree.isInvalidMove(folders, NodeId("child"), NodeId("child"))).isTrue()
    }

    @Test
    fun cannotMoveFolderIntoItsDescendant() {
        assertThat(FolderTree.isInvalidMove(folders, NodeId("child"), NodeId("grandchild"))).isTrue()
    }

    @Test
    fun canMoveFolderToSiblingOrRoot() {
        assertThat(FolderTree.isInvalidMove(folders, NodeId("child"), NodeId("sibling"))).isFalse()
        assertThat(FolderTree.isInvalidMove(folders, NodeId("child"), null)).isFalse()
    }

    @Test
    fun destinationsExcludeMovingFolderAndItsDescendants() {
        val ids = FolderTree.validDestinations(folders, NodeId("child")).map { it.id.value }
        assertThat(ids).containsExactly("root", "sibling")
    }
}
