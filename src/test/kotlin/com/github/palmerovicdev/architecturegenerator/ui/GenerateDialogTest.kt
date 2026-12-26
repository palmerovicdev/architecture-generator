package com.github.palmerovicdev.architecturegenerator.ui

import com.github.palmerovicdev.architecturegenerator.GeneratorTestCase
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorProjectSettings
import com.github.palmerovicdev.architecturegenerator.settings.TemplateCatalog
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.NameStyle
import com.intellij.openapi.util.Disposer
import com.intellij.testFramework.PlatformTestUtil
import com.intellij.ui.CheckedTreeNode

class GenerateDialogTest : GeneratorTestCase() {
    private fun withDialog(id: String, block: GenerateDialog.() -> Unit) {
        val dialog = GenerateDialog(project, TemplateCatalog.load(project), template(id), root)
        try {
            dialog.block()
        } finally {
            Disposer.dispose(dialog.disposable)
        }
    }

    fun testOpensReadyAndChangesNothing() = withDialog(BuiltInTemplates.HEXAGONAL) {
        assertTrue(isOKActionEnabled)
        assertEquals(template(BuiltInTemplates.HEXAGONAL), request()!!.template)
        assertEmpty(tree())
    }

    fun testInvalidNameDisablesCreation() = withDialog(BuiltInTemplates.MVC) {
        nameField.text = "a/b"
        assertFalse(isOKActionEnabled)
        assertSame(nameField, doValidateAll().single().component)
        nameField.text = "orders"
        assertTrue(isOKActionEnabled)
        assertEquals("orders", request()!!.rootName)
    }

    fun testLocationOutsideTheProjectDisablesCreation() = withDialog(BuiltInTemplates.MVC) {
        locationField.text = "/"
        assertFalse(isOKActionEnabled)
    }

    fun testNameStyleIsApplied() {
        GeneratorProjectSettings.getInstance(project).state.nameStyle = NameStyle.SNAKE
        withDialog(BuiltInTemplates.MVC) {
            nameField.text = "User Orders"
            assertEquals("user_orders", request()!!.rootName)
        }
    }

    fun testUncheckedFolderIsSkippedEvenAfterRenamingTheRoot() = withDialog(BuiltInTemplates.MVC) {
        nameField.text = "one"
        val view = nodes().single { it.userObject.let { entry -> entry is com.github.palmerovicdev.architecturegenerator.plan.PlanEntry && entry.name == "view" } }
        tree.setNodeState(view, false)
        PlatformTestUtil.dispatchAllInvocationEventsInIdeEventQueue()
        assertEquals(setOf(listOf("one", "view")), request()!!.excluded)
        nameField.text = "two"
        assertEquals(setOf(listOf("two", "view")), request()!!.excluded)
        assertEquals(3, request()!!.plan().foldersToCreate)
    }

    fun testTemplateOptionsFollowTheSelection() = withDialog(BuiltInTemplates.MVC) {
        assertEmpty(optionBoxes.keys)
        templateBox.item = template(BuiltInTemplates.FLUTTER)
        optionBoxes.getValue("split").doClick()
        assertEquals(setOf("split"), request()!!.enabledOptions)
        assertTrue(request()!!.plan().active.any { it.path == listOf("data", "remote", "models") })
    }

    fun testTemplateEditedFromTheDialogIsUsed() = withDialog(BuiltInTemplates.MVC) {
        TemplateCatalog.save(project, template(BuiltInTemplates.MVC).let { it.copy(folders = it.folders.take(1)) })
        showEdited(BuiltInTemplates.MVC)
        assertEquals(1, request()!!.plan().foldersToCreate)
        assertTrue(isOKActionEnabled)
    }

    fun testFileInTheWayIsReported() {
        file("model")
        withDialog(BuiltInTemplates.MVC) { assertFalse(isOKActionEnabled) }
    }

    private fun GenerateDialog.nodes() =
        (tree.model.root as CheckedTreeNode).depthFirstEnumeration().asSequence().filterIsInstance<CheckedTreeNode>().toList()
}
