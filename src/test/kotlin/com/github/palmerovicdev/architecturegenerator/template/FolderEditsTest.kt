package com.github.palmerovicdev.architecturegenerator.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FolderEditsTest {
    private val tree = FolderOutline.read("a\n  b\n  c\nd\n  e\nf")
    private fun text(folders: List<FolderNode>) = FolderOutline.write(folders).replace("\n", "|")
    private fun move(from: FolderPosition, parent: FolderPosition, index: Int) =
        FolderEdits.move(tree, from, parent, index)?.let { (folders, position) -> text(folders) to FolderEdits.find(folders, position)!!.name }

    @Test
    fun insertsRemovesAndUpdatesAnyLevel() {
        assertEquals("a|  b|  x|  c|d|  e|f", text(FolderEdits.insert(tree, listOf(0), 1, FolderNode("x"))))
        assertEquals("a|  c|d|  e|f", text(FolderEdits.remove(tree, listOf(0, 0))))
        assertEquals("a|  b|  c|d|  z|f", text(FolderEdits.update(tree, listOf(1, 0)) { it.copy(name = "z") }))
    }

    @Test
    fun movesKeepTheFolderSelected() {
        assertEquals("d|  e|a|  b|  c|f" to "a", move(listOf(0), emptyList(), 2))
        assertEquals("f|a|  b|  c|d|  e" to "f", move(listOf(2), emptyList(), 0))
        // The parent itself shifts when an earlier sibling moves into it.
        assertEquals("d|  e|  a|    b|    c|f" to "a", move(listOf(0), listOf(1), 1))
        assertEquals("a|  c|b|d|  e|f" to "b", move(listOf(0, 0), emptyList(), 1))
    }

    @Test
    fun aFolderCannotMoveIntoItself() {
        assertNull(move(listOf(0), listOf(0), 0))
        assertNull(move(listOf(0), listOf(0, 1), 0))
    }

    @Test
    fun optionsAreRenamedAndRemoved() {
        val folders = FolderOutline.read("a [if x]\n  b [unless x]\nc [if y]")
        assertEquals("a [if z]|  b [unless z]|c [if y]", text(FolderEdits.renameOption(folders, "x", "z")))
        assertEquals("a|  b|c [if y]", text(FolderEdits.renameOption(folders, "x", null)))
    }

    @Test
    fun formerNamesSurviveTheOutline() {
        val spring = BuiltInTemplates.find(BuiltInTemplates.SPRING)!!.folders
        assertEquals(spring, FolderEdits.restoreFormerNames(FolderOutline.read(FolderOutline.write(spring)), spring))
    }
}
