package com.github.palmerovicdev.architecturegenerator.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FolderOutlineTest {
    @Test
    fun roundTripsEveryBuiltInTemplate() = BuiltInTemplates.all.forEach { template ->
        assertEquals(template.folders.map { it.copy(formerName = null) }, FolderOutline.read(FolderOutline.write(template.folders)))
    }

    @Test
    fun readsAnyConsistentIndentation() {
        val expected = listOf(FolderNode("a", listOf(FolderNode("b", listOf(FolderNode("c"))), FolderNode("d"))), FolderNode("e"))
        assertEquals(expected, FolderOutline.read("a\n  b\n    c\n  d\ne"))
        assertEquals(expected, FolderOutline.read("a/\n    b/\n        c\n\n    d\ne\n"))
        assertEquals(expected, FolderOutline.read("a\n\tb\n\t\tc\n\td\ne"))
    }

    @Test
    fun rejectsAmbiguousIndentation() {
        assertThrows(TemplateFormatException::class.java) { FolderOutline.read("a\n    b\n  c") }
        assertThrows(TemplateFormatException::class.java) { FolderOutline.read("  a\nb") }
    }
}
