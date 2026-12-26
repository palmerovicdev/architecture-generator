package com.github.palmerovicdev.architecturegenerator.action

import com.github.palmerovicdev.architecturegenerator.plan.Destination
import com.github.palmerovicdev.architecturegenerator.settings.TemplateCatalog
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.intellij.openapi.actionSystem.ActionGroup
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.Separator
import com.intellij.openapi.project.DumbAware

/** New | Architecture. Its content follows the visible templates and their order in the settings. */
class ArchitectureActionGroup : ActionGroup(), DumbAware {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        val project = event.project
        event.presentation.isEnabledAndVisible =
            project != null && Destination.problem(project, Destination.from(event.dataContext)) == null
    }

    override fun getChildren(event: AnActionEvent?): Array<AnAction> {
        val project = event?.project ?: return EMPTY_ARRAY
        val manager = ActionManager.getInstance()
        return buildList {
            TemplateCatalog.load(project).visible.mapNotNullTo(this) { template ->
                BUILT_IN_ACTIONS[template.id]?.let(manager::getAction) ?: templateAction(template)
            }
            add(Separator.getInstance())
            manager.getAction(NEW_ARCHITECTURE)?.let(::add)
            manager.getAction(CONFIGURE)?.let(::add)
        }.toTypedArray()
    }

    private fun templateAction(template: ArchitectureTemplate) = GenerateArchitectureAction(template.id).apply {
        templatePresentation.setText(template.name, false)
        templatePresentation.description = template.description
        templatePresentation.icon = template.icon.icon
    }

    companion object {
        private const val PREFIX = "com.github.palmerovicdev.architecturegenerator.action"
        const val NEW_ARCHITECTURE = "$PREFIX.NewArchitecture"
        const val CONFIGURE = "$PREFIX.ConfigureTemplates"

        /** Ids published since 1.0; changing them would drop the shortcuts users assigned. */
        val BUILT_IN_ACTIONS = mapOf(
            BuiltInTemplates.FLUTTER to "$PREFIX.ActionGenerateFlutter",
            BuiltInTemplates.SPRING to "$PREFIX.ActionGenerateSpring",
            BuiltInTemplates.HEXAGONAL to "$PREFIX.ActionGenerateHex",
            BuiltInTemplates.ONION to "$PREFIX.ActionGenerateOnion",
            BuiltInTemplates.MVC to "$PREFIX.ActionGenerateMvc",
            BuiltInTemplates.MVVM to "$PREFIX.ActionGenerateMvvm",
        )
    }
}
