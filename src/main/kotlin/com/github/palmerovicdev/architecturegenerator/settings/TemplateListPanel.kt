package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.CheckBoxList
import com.intellij.ui.ToolbarDecorator
import java.io.IOException
import java.util.UUID
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.ListSelectionModel
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

/** Templates in menu order. Checked ones are shown in the menu; only the user's own can be edited or removed. */
class TemplateListPanel(private val project: Project) {
    private val list = object : CheckBoxList<ArchitectureTemplate>() {
        override fun getSecondaryText(index: Int): String? = getItemAt(index)?.let {
            when (it.origin) {
                TemplateOrigin.BUILT_IN ->
                    if (BuiltInTemplates.isModified(it)) message("settings.origin.modified") else message("settings.origin.built.in")
                TemplateOrigin.PROJECT -> message("settings.origin.project")
                TemplateOrigin.USER -> null
            }
        }
    }

    val component: JComponent = ToolbarDecorator.createDecorator(list)
        .setAddAction { edit(newTemplate(message("settings.new.name"), listOf(FolderNode("folder"))), replace = null) }
        .setEditAction { selected()?.let { edit(it, replace = it) } }
        .setRemoveAction { remove() }
        .setRemoveActionUpdater { selected().let { it != null && it.origin != TemplateOrigin.BUILT_IN } }
        .setMoveUpAction { move(-1) }
        .setMoveDownAction { move(1) }
        .addExtraAction(action("settings.duplicate", AllIcons.Actions.Copy, { selected() != null }) { duplicate() })
        .addExtraAction(
            action("settings.reset", AllIcons.Actions.Rollback, { selected()?.let(BuiltInTemplates::isModified) == true }) { resetToOriginal() },
        )
        .addExtraAction(action("settings.from.folder", AllIcons.Actions.NewFolder) { createFromFolder() })
        .addExtraAction(action("settings.import", AllIcons.ToolbarDecorator.Import) { import() })
        .addExtraAction(action("settings.export", AllIcons.ToolbarDecorator.Export, { selected() != null }) { export() })
        .createPanel()

    init {
        list.selectionMode = ListSelectionModel.SINGLE_SELECTION
        list.accessibleContext.accessibleName = message("settings.templates")
    }

    val templates: List<ArchitectureTemplate> get() = (0 until list.itemsCount).mapNotNull(list::getItemAt)
    /** Templates kept in the user's settings, as [GeneratorSettings.readUserTemplates] returns them. */
    val userTemplates: List<ArchitectureTemplate>
        get() = templates.filter(GeneratorSettings::isStored).map { it.copy(origin = TemplateOrigin.USER) }
    val projectTemplates: List<ArchitectureTemplate> get() = templates.filter { it.origin == TemplateOrigin.PROJECT }
    val hidden: Set<String> get() = templates.filterNot(list::isItemSelected).mapTo(mutableSetOf()) { it.id }

    fun show(templates: List<ArchitectureTemplate>, hidden: Set<String>, selectedId: String? = null) {
        list.clear()
        templates.forEach { list.addItem(it, it.name, it.id !in hidden) }
        list.selectedIndex = templates.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    }

    private fun selected(): ArchitectureTemplate? = list.selectedIndex.takeIf { it in 0 until list.itemsCount }?.let(list::getItemAt)

    private fun newTemplate(name: String, folders: List<FolderNode>) =
        ArchitectureTemplate(UUID.randomUUID().toString(), freeName(name), folders = folders)

    private fun freeName(name: String): String {
        val taken = templates.mapTo(mutableSetOf()) { it.name.lowercase() }
        return generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name ($it)" }.first { it.lowercase() !in taken }
    }

    private fun edit(template: ArchitectureTemplate, replace: ArchitectureTemplate?) {
        val dialog = TemplateEditorDialog(project, template, (templates - setOfNotNull(replace)).mapTo(mutableSetOf()) { it.name })
        if (!dialog.showAndGet()) return
        val edited = dialog.template()
        show(if (replace == null) templates + edited else templates.map { if (it.id == replace.id) edited else it }, hidden, edited.id)
    }

    private fun duplicate() {
        val source = selected() ?: return
        edit(
            source.copy(
                id = UUID.randomUUID().toString(),
                name = freeName(message("settings.copy.name", source.name)),
                origin = TemplateOrigin.USER,
            ),
            replace = null,
        )
    }

    private fun remove() {
        val template = selected() ?: return
        show(templates - template, hidden)
    }

    private fun resetToOriginal() {
        val original = selected()?.let { BuiltInTemplates.find(it.id) } ?: return
        show(templates.map { if (it.id == original.id) original else it }, hidden, original.id)
    }

    private fun move(offset: Int) {
        val from = list.selectedIndex
        val reordered = templates.toMutableList()
        if (from !in reordered.indices || from + offset !in reordered.indices) return
        val moved = reordered.removeAt(from)
        reordered.add(from + offset, moved)
        show(reordered, hidden, moved.id)
    }

    private fun createFromFolder() {
        val descriptor = FileChooserDescriptorFactory.singleDir().withTitle(message("settings.from.folder"))
        val folder = FileChooser.chooseFile(descriptor, project, project.guessProjectDir()) ?: return
        reportingErrors { edit(newTemplate(folder.name, FolderScanner.scan(folder)), replace = null) }
    }

    private fun import() {
        val descriptor = FileChooserDescriptorFactory.singleFile().withExtensionFilter("json").withTitle(message("settings.import"))
        val file = FileChooser.chooseFile(descriptor, project, project.guessProjectDir()) ?: return
        reportingErrors {
            for (template in TemplateCatalog.readFile(file, TemplateOrigin.USER)) {
                // New ids and free names: importing never replaces a template.
                val imported = template.copy(id = UUID.randomUUID().toString(), name = freeName(template.name))
                show(templates + imported, hidden, imported.id)
            }
        }
    }

    private fun export() {
        val template = selected() ?: return
        val descriptor = FileSaverDescriptor(message("settings.export"), message("settings.export.description", TemplateCatalog.PROJECT_FILE))
        val target = FileChooserFactory.getInstance().createSaveFileDialog(descriptor, project)
            .save(project.guessProjectDir(), TemplateCatalog.PROJECT_FILE) ?: return
        reportingErrors {
            val path = target.file.toPath()
            val existing = if (path.exists()) path.readText() else null
            path.writeText(TemplateJson.addTo(existing, template.copy(id = template.id.substringAfter(':'))))
            LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path)
        }
    }

    private fun reportingErrors(block: () -> Unit) {
        try {
            block()
        } catch (e: TemplateFormatException) {
            Messages.showErrorDialog(component, e.message.orEmpty(), message("settings.error.title"))
        } catch (e: IOException) {
            Messages.showErrorDialog(component, e.localizedMessage.orEmpty(), message("settings.error.title"))
        }
    }

    private fun action(key: String, icon: Icon, enabled: () -> Boolean = { true }, run: () -> Unit) =
        object : DumbAwareAction(message(key), null, icon) {
            override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT
            override fun update(event: AnActionEvent) {
                event.presentation.isEnabled = enabled()
            }

            override fun actionPerformed(event: AnActionEvent) = run()
        }
}
