package com.github.palmerovicdev.architecturegenerator.action

import com.github.palmerovicdev.architecturegenerator.GeneratorTestCase
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorSettings
import com.github.palmerovicdev.architecturegenerator.settings.TemplateCatalog
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionPlaces
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.actionSystem.Presentation
import com.intellij.openapi.actionSystem.ex.ActionUtil
import com.intellij.openapi.actionSystem.impl.SimpleDataContext
import com.intellij.openapi.vfs.VirtualFile

class ActionsTest : GeneratorTestCase() {
    private val manager get() = ActionManager.getInstance()
    private val group get() = manager.getAction("com.github.palmerovicdev.architecturegenerator") as ArchitectureActionGroup

    private fun event(action: AnAction, selected: VirtualFile?): AnActionEvent {
        val context = SimpleDataContext.builder().add(CommonDataKeys.PROJECT, project).add(CommonDataKeys.VIRTUAL_FILE, selected).build()
        return AnActionEvent.createEvent(context, Presentation().apply { copyFrom(action.templatePresentation) }, ActionPlaces.PROJECT_VIEW_POPUP, com.intellij.openapi.actionSystem.ActionUiKind.POPUP, null)
    }

    fun testPublishedIdsStillExist() {
        for ((template, id) in ArchitectureActionGroup.BUILT_IN_ACTIONS) {
            val action = manager.getAction(id)
            assertNotNull(id, action)
            assertEquals(template(template).name, action.templatePresentation.text)
            assertNotNull(action.templatePresentation.icon)
            assertEquals(ActionUpdateThread.BGT, action.actionUpdateThread)
        }
        assertEquals("Architecture", group.templatePresentation.text)
    }

    fun testGroupFollowsVisibilityAndOrder() {
        GeneratorSettings.getInstance().state.hiddenTemplates.add("mvc")
        GeneratorSettings.getInstance().state.templateOrder = mutableListOf("mvvm")
        val names = group.getChildren(event(group, root)).map { it.templatePresentation.text }
        assertEquals("MVVM", names.first())
        assertFalse("MVC" in names)
    }

    fun testEditedBuiltInIsShownWithItsNewName() {
        val action = manager.getAction(ArchitectureActionGroup.BUILT_IN_ACTIONS.getValue("mvc"))
        fun shown() = event(action, root).also(action::update).presentation.text
        assertEquals("MVC", shown())
        TemplateCatalog.save(project, template("mvc").copy(name = "My_MVC"))
        assertEquals("My_MVC", shown())
        TemplateCatalog.save(project, template("mvc"))
        assertEquals("MVC", shown())
    }

    fun testVisibleOnlyWithAValidDestination() {
        fun visible(selected: VirtualFile?) = event(group, selected).also(group::update).presentation.isVisible
        assertTrue(visible(root))
        assertTrue(visible(file("Main.kt")))
        assertFalse(visible(null))
        assertFalse(visible(outsideFolder()))
    }

    fun testSkippingTheDialogGeneratesNextToTheSelectedFile() {
        GeneratorSettings.getInstance().state.skipDialog = true
        val action = manager.getAction(ArchitectureActionGroup.BUILT_IN_ACTIONS.getValue("mvc"))
        ActionUtil.performAction(action, event(action, file("Main.kt")))
        assertEquals(setOf("Main.kt", "model", "view", "controller"), tree())
        assertEquals("mvc", GeneratorSettings.getInstance().state.lastTemplate)
    }
}
