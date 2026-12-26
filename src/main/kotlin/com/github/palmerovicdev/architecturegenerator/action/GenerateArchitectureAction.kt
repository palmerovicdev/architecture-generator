package com.github.palmerovicdev.architecturegenerator.action

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.plan.Destination
import com.github.palmerovicdev.architecturegenerator.plan.GenerationRequest
import com.github.palmerovicdev.architecturegenerator.plan.blocker
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorProjectSettings
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorSettings
import com.github.palmerovicdev.architecturegenerator.settings.TemplateCatalog
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.ui.GenerateDialog
import com.github.palmerovicdev.architecturegenerator.ui.GenerationRunner
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.guessProjectDir

/** Opens the common dialog with [templateId] selected, or with the preferred template when it is null. */
open class GenerateArchitectureAction(private val templateId: String?) : DumbAwareAction() {
    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun update(event: AnActionEvent) {
        val project = event.project
        val problem = if (project == null) message("destination.error.no.project") else Destination.problem(project, event.destination())
        event.presentation.isEnabled = problem == null
        if (event.isFromContextMenu) event.presentation.isVisible = problem == null
        event.presentation.description = problem ?: templatePresentation.description
        showEditedTemplate(event)
    }

    /** Built-in actions are registered with a fixed name and icon, but their template can be edited. */
    private fun showEditedTemplate(event: AnActionEvent) {
        if (templateId == null || BuiltInTemplates.find(templateId) == null) return
        val edited = try {
            GeneratorSettings.getInstance().readUserTemplates().firstOrNull { it.id == templateId }
        } catch (_: TemplateFormatException) {
            null
        }
        event.presentation.setText(edited?.name ?: templatePresentation.text, false)
        event.presentation.icon = edited?.icon?.icon ?: templatePresentation.icon
    }

    override fun actionPerformed(event: AnActionEvent) {
        val project = event.project ?: return
        val destination = event.destination() ?: return
        val catalog = TemplateCatalog.load(project)
        val template = catalog.find(templateId) ?: catalog.preferred()

        if (templateId != null && GeneratorSettings.getInstance().state.skipDialog) {
            val projectSettings = GeneratorProjectSettings.getInstance(project)
            val request = GenerationRequest(
                template,
                destination,
                enabledOptions = projectSettings.enabledOptions(template),
                gitkeep = projectSettings.state.gitkeep,
                reuseExisting = GeneratorSettings.getInstance().state.reuseExisting,
            )
            // Anything that needs a decision still goes through the dialog.
            val plan = request.plan()
            if (plan.blocker(request.reuseExisting) == null && plan.formerFolders.isEmpty()) {
                GenerationRunner.run(project, request)
                return
            }
        }
        val dialog = GenerateDialog(project, catalog, template, destination)
        if (dialog.showAndGet()) dialog.request()?.let { GenerationRunner.run(project, it) }
    }

    /** Without a selection, for example from Find Action, the project folder is used. */
    private fun AnActionEvent.destination() =
        Destination.from(dataContext) ?: project?.takeIf { !isFromContextMenu }?.guessProjectDir()
}

class NewArchitectureAction : GenerateArchitectureAction(null)
class ActionGenerateFlutter : GenerateArchitectureAction(BuiltInTemplates.FLUTTER)
class ActionGenerateSpring : GenerateArchitectureAction(BuiltInTemplates.SPRING)
class ActionGenerateHex : GenerateArchitectureAction(BuiltInTemplates.HEXAGONAL)
class ActionGenerateOnion : GenerateArchitectureAction(BuiltInTemplates.ONION)
class ActionGenerateMvc : GenerateArchitectureAction(BuiltInTemplates.MVC)
class ActionGenerateMvvm : GenerateArchitectureAction(BuiltInTemplates.MVVM)
