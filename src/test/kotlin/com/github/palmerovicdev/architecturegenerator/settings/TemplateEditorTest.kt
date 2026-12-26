package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.GeneratorTestCase
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import com.github.palmerovicdev.architecturegenerator.template.FolderOutline
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VfsUtilCore

class TemplateEditorTest : GeneratorTestCase() {
    private val settings get() = GeneratorSettings.getInstance()
    private val catalog get() = TemplateCatalog.load(project)
    private val mvc get() = catalog.find(BuiltInTemplates.MVC)!!

    private fun edit(template: ArchitectureTemplate, block: TemplateEditorDialog.() -> Unit) {
        val dialog = TemplateEditorDialog(project, template, emptySet())
        try {
            dialog.block()
        } finally {
            Disposer.dispose(dialog.disposable)
        }
    }

    private fun withPage(block: (GeneratorConfigurable) -> Unit) {
        val page = GeneratorConfigurable(project)
        try {
            page.createComponent()
            page.reset()
            block(page)
        } finally {
            page.disposeUIResources()
        }
    }

    fun testOpeningAnyTemplateChangesNothing() = BuiltInTemplates.all.forEach { template ->
        edit(template) {
            assertEquals(template, template())
            assertEmpty(doValidateAll())
        }
    }

    fun testTreeEditsUpdateTheText() = edit(mvc) {
        folderTree.select(listOf(1))
        folderTree.add(asChild = true)
        assertEquals("model\nview\n  folder\ncontroller", outlineArea.text)
        val path = folderTree.tree.selectionPath
        folderTree.tree.model.valueForPathChanged(path, "pages")
        folderTree.select(listOf(2))
        folderTree.shift(-1)
        assertEquals("model\ncontroller\nview\n  pages", outlineArea.text)
        assertEquals(listOf(1), folderTree.selected())
        folderTree.shift(1)
        folderTree.select(listOf(0))
        folderTree.remove()
        assertEquals(FolderOutline.read("view\n  pages\ncontroller"), template().folders)
    }

    fun testTextEditsUpdateTheTreeAndInvalidTextLocksIt() = edit(mvc) {
        outlineArea.text = "a\n  b"
        assertEquals(listOf(FolderNode("a", listOf(FolderNode("b")))), folderTree.folders)
        outlineArea.text = "a\n    b\n  c"
        assertFalse(folderTree.isEditable)
        assertSame(outlineArea, doValidateAll().single().component)
        outlineArea.text = "a"
        assertTrue(folderTree.isEditable)
        assertEmpty(doValidateAll())
    }

    fun testOptionsCanBeCreatedRenamedAndRemoved() = edit(mvc) {
        optionTable.add()
        folderTree.select(listOf(1))
        folderTree.setCondition("option1", null)
        assertEquals("model\nview [if option1]\ncontroller", outlineArea.text)
        optionTable.model.setValueAt("ui", 0, 1)
        optionTable.model.setValueAt("not valid]", 0, 1)
        assertEquals("ui", template().folders[1].onlyIf)
        assertEmpty(doValidateAll())
        optionTable.remove(0)
        assertEquals(mvc, template())
    }

    fun testBuiltInCanBeEditedAndReset() {
        val edited = mvc.copy(name = "My MVC", folders = mvc.folders + FolderNode("routes"))
        TemplateCatalog.save(project, edited)
        assertEquals(edited, mvc)
        assertTrue(BuiltInTemplates.isModified(mvc))
        assertEquals(BuiltInTemplates.all.size, catalog.templates.size)
        edit(mvc) {
            load(BuiltInTemplates.find(BuiltInTemplates.MVC)!!)
            TemplateCatalog.save(project, template())
        }
        assertFalse(BuiltInTemplates.isModified(mvc))
        assertNull(settings.state.userTemplates)
    }

    fun testEditedSpringStillWarnsAboutTheFormerName() {
        val spring = catalog.find(BuiltInTemplates.SPRING)!!
        TemplateCatalog.save(project, spring.copy(folders = spring.folders + FolderNode("dto")))
        assertEquals("middelware", catalog.find(spring.id)!!.folders.single { it.name == "middleware" }.formerName)
    }

    fun testSettingsPageKeepsEditedBuiltIns() {
        val edited = mvc.copy(name = "My MVC")
        TemplateCatalog.save(project, edited)
        withPage { page ->
            assertFalse(page.isModified)
            page.apply()
        }
        assertEquals(edited, mvc)
    }

    fun testProjectTemplateIsSavedInItsFile() {
        val base = project.guessProjectDir()!!
        val one = ArchitectureTemplate("one", "One", folders = listOf(FolderNode("a")))
        val two = one.copy(id = "two", name = "Two")
        val file = file(TemplateCatalog.PROJECT_FILE, TemplateJson.write(listOf(one, two)), base)
        TemplateCatalog.save(project, catalog.find("project:one")!!.copy(name = "Changed"))
        val stored = TemplateJson.read(VfsUtilCore.loadText(file), TemplateOrigin.USER)
        assertEquals(listOf(one.copy(name = "Changed"), two), stored)
        assertNull(settings.state.userTemplates)

        val text = VfsUtilCore.loadText(file)
        withPage { it.apply() }
        assertEquals(text, VfsUtilCore.loadText(file))
    }

    fun testSavingNeverReplacesUnreadableTemplates() {
        val newer = """{"schemaVersion":99,"templates":[]}"""
        settings.state.userTemplates = newer
        org.junit.Assert.assertThrows(TemplateFormatException::class.java) { TemplateCatalog.save(project, mvc.copy(name = "X")) }
        assertEquals(newer, settings.state.userTemplates)
    }
}
