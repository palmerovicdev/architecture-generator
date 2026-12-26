package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.plan.ExistingFile
import com.github.palmerovicdev.architecturegenerator.plan.GenerationPlanner
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.FolderOutline
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateIcon
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.ui.IconTextRenderer
import com.github.palmerovicdev.architecturegenerator.ui.PlanTree
import com.intellij.openapi.observable.util.whenTextChanged
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.MessageDialogBuilder
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import java.awt.Font
import javax.swing.JComponent
import javax.swing.JSplitPane

/** Edits a user template as an indented outline, with the same preview used when generating. */
class TemplateEditorDialog(
    project: Project?,
    private val original: ArchitectureTemplate,
    private val takenNames: Set<String>,
) : DialogWrapper(project) {
    private val nameField = JBTextField(original.name)
    private val descriptionField = JBTextField(original.description)
    private val iconBox = ComboBox(TemplateIcon.entries.toTypedArray())
    private val outlineArea = JBTextArea(FolderOutline.write(original.folders), 18, 30)
    private val preview = PlanTree {}.apply { isEnabled = false }

    init {
        title = message("editor.title")
        iconBox.renderer = IconTextRenderer({ it.icon }, { it.displayName })
        iconBox.item = original.icon
        outlineArea.font = Font(Font.MONOSPACED, Font.PLAIN, outlineArea.font.size)
        outlineArea.accessibleContext.accessibleName = message("editor.folders")
        outlineArea.whenTextChanged(disposable) { showPreview() }
        init()
        showPreview()
        initValidation()
    }

    override fun createCenterPanel(): JComponent = panel {
        row(message("editor.name")) { cell(nameField).align(AlignX.FILL) }
        row(message("editor.description")) { cell(descriptionField).align(AlignX.FILL) }
        row(message("editor.icon")) { cell(iconBox) }
        row {
            val split = JSplitPane(JSplitPane.HORIZONTAL_SPLIT, JBScrollPane(outlineArea), JBScrollPane(preview))
            split.resizeWeight = 0.5
            split.border = JBUI.Borders.empty()
            cell(split).align(Align.FILL).comment(message("editor.folders.comment"))
        }.resizableRow()
        if (original.options.isNotEmpty()) {
            row { comment(message("editor.options.comment", original.options.joinToString { it.id })) }
        }
    }.apply {
        preferredSize = JBUI.size(640, 520)
    }

    override fun getPreferredFocusedComponent(): JComponent = nameField

    override fun getDimensionServiceKey(): String = "ArchitectureGenerator.TemplateEditor"

    @Throws(TemplateFormatException::class)
    fun template(): ArchitectureTemplate = original.copy(
        name = nameField.text.trim(),
        description = descriptionField.text.trim(),
        icon = iconBox.item,
        folders = FolderOutline.read(outlineArea.text),
    )

    public override fun doValidateAll(): List<ValidationInfo> {
        val template = try {
            template()
        } catch (e: TemplateFormatException) {
            return listOf(ValidationInfo(e.message.orEmpty(), outlineArea))
        }
        if (template.name.isEmpty()) return listOf(ValidationInfo(message("template.error.name"), nameField))
        if (takenNames.any { it.equals(template.name, ignoreCase = true) }) {
            return listOf(ValidationInfo(message("editor.error.name.taken"), nameField))
        }
        return listOfNotNull(TemplateJson.validate(template)?.let { ValidationInfo(it, outlineArea) })
    }

    override fun doCancelAction() {
        if (isChanged() && !MessageDialogBuilder.yesNo(message("editor.discard.title"), message("editor.discard.text")).ask(contentPane)) return
        super.doCancelAction()
    }

    private fun isChanged(): Boolean = try {
        template() != original
    } catch (_: TemplateFormatException) {
        true
    }

    private fun showPreview() {
        val folders = try {
            FolderOutline.read(outlineArea.text)
        } catch (_: TemplateFormatException) {
            return // The outline shows the error; keep the last valid preview.
        }
        preview.show(GenerationPlanner.plan(EmptyFolder, folders).entries)
    }

    private object EmptyFolder : ExistingFile {
        override val isDirectory = true
        override fun child(name: String): ExistingFile? = null
    }
}
