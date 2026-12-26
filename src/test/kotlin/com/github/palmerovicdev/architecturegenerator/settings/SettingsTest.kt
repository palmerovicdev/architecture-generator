package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.GeneratorTestCase
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import com.github.palmerovicdev.architecturegenerator.template.NameStyle
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.intellij.configurationStore.deserialize
import com.intellij.configurationStore.serialize
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.util.Disposer

class SettingsTest : GeneratorTestCase() {
    private val settings get() = GeneratorSettings.getInstance()
    private val own = ArchitectureTemplate("own", "Own", folders = listOf(FolderNode("a", listOf(FolderNode("b")))))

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

    fun testStateSurvivesSerialization() {
        settings.writeUserTemplates(listOf(own))
        settings.state.skipDialog = true
        settings.state.hiddenTemplates.add("mvc")
        settings.state.templateOrder = mutableListOf("own", "mvc")
        val restored = serialize(settings.state)!!.deserialize(GeneratorSettings.Preferences::class.java)
        settings.loadState(restored)
        assertEquals(listOf(own), settings.readUserTemplates())
        assertTrue(settings.state.skipDialog)
        assertEquals(setOf("mvc"), settings.state.hiddenTemplates)
        val catalog = TemplateCatalog.load(project)
        assertEquals(listOf("own", "mvc"), catalog.templates.take(2).map { it.id })
        assertFalse(catalog.visible.any { it.id == "mvc" })
    }

    fun testProjectStateSurvivesSerialization() {
        val state = GeneratorProjectSettings.getInstance(project)
        state.state.nameStyle = NameStyle.KEBAB
        state.setOption("flutter", "split", true)
        state.loadState(serialize(state.state)!!.deserialize(GeneratorProjectSettings.Preferences::class.java))
        assertEquals(NameStyle.KEBAB, state.state.nameStyle)
        assertEquals(setOf("split"), state.enabledOptions(template(BuiltInTemplates.FLUTTER)))
    }

    fun testDeletedDefaultTemplateFallsBack() {
        settings.state.defaultTemplate = "deleted"
        settings.state.lastTemplate = "onion"
        assertEquals("onion", TemplateCatalog.load(project).preferred().id)
    }

    fun testUnreadableStoredTemplatesAreReportedAndKept() {
        val newer = """{"schemaVersion":99,"templates":[]}"""
        settings.state.userTemplates = newer
        val catalog = TemplateCatalog.load(project)
        assertEquals(1, catalog.problems.size)
        assertEquals(BuiltInTemplates.all.size, catalog.templates.size)
        withPage { it.apply() }
        assertEquals(newer, settings.state.userTemplates)
        assertThrows(TemplateFormatException::class.java) { settings.readUserTemplates() }
    }

    fun testProjectFileAddsTemplatesWithoutReplacingOthers() {
        val base = project.guessProjectDir()!!
        file(TemplateCatalog.PROJECT_FILE, TemplateJson.write(listOf(own.copy(id = "mvc", name = "Team"))), base)
        val catalog = TemplateCatalog.load(project)
        assertEquals("MVC", catalog.find("mvc")!!.name)
        assertEquals(TemplateOrigin.PROJECT, catalog.find("project:mvc")!!.origin)
    }

    fun testDamagedProjectFileDoesNotBreakTheCatalog() {
        file(TemplateCatalog.PROJECT_FILE, """{"schemaVersion":1,"templates":[{"id":"x","name":"X","folders":[{"name":".."}]}]}""", project.guessProjectDir()!!)
        val catalog = TemplateCatalog.load(project)
        assertEquals(1, catalog.problems.size)
        assertEquals(BuiltInTemplates.all.size, catalog.templates.size)
    }

    fun testSettingsPageIsUnmodifiedAfterOpening() {
        settings.writeUserTemplates(listOf(own))
        settings.state.hiddenTemplates.add("onion")
        withPage { page ->
            assertFalse(page.isModified)
            page.apply()
            assertEquals(listOf(own), settings.readUserTemplates())
            assertEquals(setOf("onion"), settings.state.hiddenTemplates)
            settings.state.skipDialog = true
            assertTrue(page.isModified)
            page.reset()
            assertFalse(page.isModified)
        }
    }

    fun testScannerReadsOnlyVisibleFolders() {
        val feature = folder("feature")
        folder("inner", folder("lib", feature))
        folder(".git", feature)
        file("readme.md", "", feature)
        assertEquals(listOf(FolderNode("lib", listOf(FolderNode("inner")))), FolderScanner.scan(feature))
        assertThrows(TemplateFormatException::class.java) { FolderScanner.scan(folder("empty")) }
    }

    fun testEditorValidatesNameAndOutline() {
        val dialog = TemplateEditorDialog(project, own, setOf("Taken"))
        try {
            assertEquals(own, dialog.template())
            assertEmpty(dialog.doValidateAll())
        } finally {
            Disposer.dispose(dialog.disposable)
        }
        val taken = TemplateEditorDialog(project, own.copy(name = "taken"), setOf("Taken"))
        try {
            assertSize(1, taken.doValidateAll())
        } finally {
            Disposer.dispose(taken.disposable)
        }
    }

    private fun assertThrows(type: Class<out Throwable>, block: () -> Unit) {
        org.junit.Assert.assertThrows(type) { block() }
    }
}
