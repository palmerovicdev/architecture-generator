package com.github.palmerovicdev.architecturegenerator.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateJsonTest {
    private fun read(text: String) = TemplateJson.read(text, TemplateOrigin.USER)
    private fun rejects(text: String) = assertThrows(TemplateFormatException::class.java) { read(text) }
    private fun withFolders(folders: String) = """{"schemaVersion":1,"templates":[{"id":"a","name":"A","folders":$folders}]}"""

    @Test
    fun roundTripKeepsEverythingButInternalData() {
        val expected = BuiltInTemplates.all.map { template ->
            template.copy(origin = TemplateOrigin.USER, folders = template.folders.map { it.copy(formerName = null) })
        }
        assertEquals(expected, read(TemplateJson.write(BuiltInTemplates.all)))
    }

    @Test
    fun rejectsNewerVersionAndDamagedFiles() {
        assertTrue(rejects("""{"schemaVersion":2,"templates":[]}""").message!!.contains("2"))
        listOf("", "[]", "{", "{}", """{"schemaVersion":"1"}""", """{"schemaVersion":1,"templates":{}}""").forEach(::rejects)
    }

    @Test
    fun rejectsPathsThatEscapeTheDestination() {
        listOf("..", "/etc", "a/b", "C:", "").forEach { rejects(withFolders("""[{"name":"$it"}]""")) }
        rejects(withFolders("""[{"name":"ok","children":[{"name":".."}]}]"""))
        rejects(withFolders("""[{"name":5}]"""))
        rejects(withFolders("[]"))
    }

    @Test
    fun rejectsExcessiveNesting() {
        val deep = "[{\"name\":\"a\",\"children\":".repeat(40) + "[]" + "}]".repeat(40)
        rejects(withFolders(deep))
    }

    @Test
    fun repeatedFoldersNeedExclusiveConditions() {
        val base = ArchitectureTemplate("a", "A", folders = emptyList(), options = listOf(TemplateOption("x", "X")))
        assertNotNull(TemplateJson.validate(base.copy(folders = listOf(FolderNode("a"), FolderNode("A")))))
        assertNull(TemplateJson.validate(base.copy(folders = listOf(FolderNode("a", onlyIf = "x"), FolderNode("a", unless = "x")))))
        assertNotNull(TemplateJson.validate(base.copy(folders = listOf(FolderNode("a", onlyIf = "missing")))))
    }

    @Test
    fun exportingKeepsTheOtherTemplatesOfTheFile() {
        val a = ArchitectureTemplate("a", "A", folders = listOf(FolderNode("x")))
        val b = ArchitectureTemplate("b", "B", folders = listOf(FolderNode("y")))
        val both = TemplateJson.addTo(TemplateJson.addTo(null, a), b)
        assertEquals(listOf(a, b), read(both))
        assertEquals(listOf(a.copy(name = "New"), b), read(TemplateJson.addTo(both, a.copy(name = "New"))))
        assertThrows(TemplateFormatException::class.java) { TemplateJson.addTo("not json", a) }
    }

    @Test
    fun unknownIconFallsBack() {
        val text = withFolders("""[{"name":"a"}]""").replace("\"name\":\"A\"", "\"name\":\"A\",\"icon\":\"future\"")
        assertEquals(TemplateIcon.FOLDERS, read(text).single().icon)
    }
}
