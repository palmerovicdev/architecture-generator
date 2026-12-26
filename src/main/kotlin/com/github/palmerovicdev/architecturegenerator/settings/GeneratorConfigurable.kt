package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.NameStyle
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.intellij.icons.AllIcons
import com.intellij.openapi.options.BoundSearchableConfigurable
import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogPanel
import com.intellij.openapi.ui.MessageDialogBuilder
import com.intellij.openapi.util.text.StringUtil
import com.intellij.ui.CollectionComboBoxModel
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.bindItem
import com.intellij.ui.dsl.builder.bindSelected
import com.intellij.ui.dsl.builder.panel
import com.intellij.ui.dsl.builder.toNullableProperty
import com.intellij.ui.dsl.listCellRenderer.textListCellRenderer
import java.io.IOException

/** Settings | Tools | Architecture Generator. */
class GeneratorConfigurable(private val project: Project) :
    BoundSearchableConfigurable(message("settings.title"), "architecture.generator", ID) {

    private val settings = GeneratorSettings.getInstance()
    private val projectSettings = GeneratorProjectSettings.getInstance(project)
    private val templateList = TemplateListPanel(project)

    override fun createPanel(): DialogPanel {
        val catalog = TemplateCatalog.load(project)
        // Null stands for "the last one used".
        val choices = listOf(null) + catalog.templates.map { it.id }
        val names = catalog.templates.associate { it.id to it.name }

        return panel {
            group(message("settings.group.global")) {
                row(message("settings.default.template")) {
                    comboBox(
                        CollectionComboBoxModel(choices),
                        textListCellRenderer { id: String? -> id?.let(names::get) ?: message("settings.last.used") },
                    ).bindItem(
                        { settings.state.defaultTemplate?.takeIf(names::containsKey) },
                        { settings.state.defaultTemplate = it },
                    )
                }
                row {
                    checkBox(message("settings.reuse")).bindSelected(settings.state::reuseExisting)
                        .comment(message("settings.reuse.comment"))
                }
                row {
                    checkBox(message("settings.skip.dialog")).bindSelected(settings.state::skipDialog)
                        .comment(message("settings.skip.dialog.comment"))
                }
                row { checkBox(message("settings.select.result")).bindSelected(settings.state::selectResult) }
            }
            group(message("settings.group.project")) {
                row(message("settings.name.style")) {
                    comboBox(NameStyle.entries).bindItem(projectSettings.state::nameStyle.toNullableProperty())
                }
                row {
                    checkBox(message("settings.gitkeep")).bindSelected(projectSettings.state::gitkeep)
                        .comment(message("settings.gitkeep.comment"))
                }
                for (template in catalog.templates) for (option in template.options) {
                    row {
                        checkBox("${template.name}: ${option.label}").bindSelected(
                            { option.id in projectSettings.enabledOptions(template) },
                            { projectSettings.setOption(template.id, option.id, it) },
                        )
                    }
                }
            }
            group(message("settings.templates")) {
                for (problem in catalog.problems) {
                    row { icon(AllIcons.General.Warning); text(StringUtil.escapeXmlEntities(problem)) }
                }
                row {
                    cell(templateList.component).align(Align.FILL)
                        .comment(message("settings.templates.comment", TemplateCatalog.PROJECT_FILE))
                        .onReset { resetTemplates() }
                        .onIsModified { isTemplateListModified() }
                        .onApply { applyTemplates() }
                }.resizableRow()
                row { button(message("settings.restore")) { restoreDefaults() } }
            }
        }
    }

    private var loadedProjectTemplates: List<ArchitectureTemplate> = emptyList()

    private fun resetTemplates() {
        templateList.show(TemplateCatalog.load(project).templates, settings.state.hiddenTemplates)
        loadedProjectTemplates = templateList.projectTemplates
    }

    private fun isTemplateListModified(): Boolean {
        val stored = TemplateCatalog.load(project).templates
        return templateList.templates != stored || templateList.hidden != settings.state.hiddenTemplates.intersect(stored.mapTo(mutableSetOf()) { it.id })
    }

    private fun applyTemplates() {
        // Only when they were edited here: the file may have changed on disk in the meantime.
        val projectTemplates = templateList.projectTemplates
        if (projectTemplates.toSet() != loadedProjectTemplates.toSet()) {
            try {
                TemplateCatalog.writeProjectTemplates(project, projectTemplates)
            } catch (e: IOException) {
                throw ConfigurationException(message("settings.error.project", TemplateCatalog.PROJECT_FILE, e.localizedMessage.orEmpty()))
            }
            loadedProjectTemplates = projectTemplates
        }
        val stored = try {
            settings.readUserTemplates()
        } catch (_: TemplateFormatException) {
            // Unreadable data may come from a newer plugin version: never overwrite it just by saving other options.
            if (templateList.userTemplates.isEmpty() || !confirmOverwrite()) return
            null
        }
        if (stored != templateList.userTemplates) settings.writeUserTemplates(templateList.userTemplates)
        // Ids of templates from other projects are kept.
        val known = templateList.templates.mapTo(mutableSetOf()) { it.id }
        settings.state.hiddenTemplates = (settings.state.hiddenTemplates - known + templateList.hidden).toMutableSet()
        val order = templateList.templates.map { it.id }
        settings.state.templateOrder =
            if (order == TemplateCatalog.sort(templateList.templates, emptyList()).map { it.id } && settings.state.templateOrder.isEmpty()) mutableListOf()
            else (order + (settings.state.templateOrder - known)).toMutableList()
    }

    private fun confirmOverwrite(): Boolean =
        MessageDialogBuilder.yesNo(message("settings.overwrite.title"), message("settings.overwrite.text")).ask(project)

    /** Restores order and visibility. Edited templates keep their changes, and nothing is saved until Apply. */
    private fun restoreDefaults() {
        val (builtIn, others) = templateList.templates.partition { it.origin == TemplateOrigin.BUILT_IN }
        templateList.show(TemplateCatalog.sort(builtIn, BuiltInTemplates.all.map { it.id }) + others, emptySet())
    }

    companion object {
        const val ID = "com.github.palmerovicdev.architecturegenerator.settings"
    }
}
