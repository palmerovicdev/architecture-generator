package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.BuiltInTemplates
import com.github.palmerovicdev.architecturegenerator.template.FolderEdits
import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import com.github.palmerovicdev.architecturegenerator.template.FolderOutline
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.github.palmerovicdev.architecturegenerator.template.TemplateIcon
import com.github.palmerovicdev.architecturegenerator.template.TemplateJson
import com.github.palmerovicdev.architecturegenerator.template.TemplateOrigin
import com.github.palmerovicdev.architecturegenerator.ui.FolderTree
import com.github.palmerovicdev.architecturegenerator.ui.IconTextRenderer
import com.intellij.openapi.observable.util.whenTextChanged
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.MessageDialogBuilder
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.ui.OnePixelSplitter
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.components.JBTextArea
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import java.awt.Font
import java.awt.event.ActionEvent
import javax.swing.AbstractAction
import javax.swing.Action
import javax.swing.JComponent

/**
 * Edits any template. The folders are shown as a tree and as text, always in sync:
 * the tree is easier to explore, the text is faster to write or paste.
 */
class TemplateEditorDialog(
    project: Project?,
    private val original: ArchitectureTemplate,
    private val takenNames: Set<String>,
) : DialogWrapper(project) {
    private val nameField = JBTextField(original.name)
    private val descriptionField = JBTextField(original.description)
    private val iconBox = ComboBox(TemplateIcon.entries.toTypedArray())
    internal val outlineArea = JBTextArea(FolderOutline.write(original.folders), 16, 28)
    internal val optionTable: OptionTable = OptionTable(original.options, ::renameOption) { folderTree.show(folderTree.folders) }
    internal val folderTree: FolderTree = FolderTree({ optionTable.options }, ::showOutline)
    private var updatingOutline = false

    init {
        title = message("editor.title", original.name)
        iconBox.renderer = IconTextRenderer({ it.icon }, { it.displayName })
        iconBox.item = original.icon
        outlineArea.font = Font(Font.MONOSPACED, Font.PLAIN, outlineArea.font.size)
        outlineArea.getAccessibleContext().accessibleName = message("editor.text")
        folderTree.show(original.folders)
        outlineArea.whenTextChanged(disposable) { if (!updatingOutline) readOutline() }
        init()
        initValidation()
    }

    override fun createCenterPanel(): JComponent = panel {
        row(message("editor.name")) { cell(nameField).align(AlignX.FILL) }
        row(message("editor.description")) { cell(descriptionField).align(AlignX.FILL) }
        row(message("editor.icon")) { cell(iconBox) }
        row { label(message("editor.folders.label")).component.labelFor = folderTree.tree }
        row {
            val splitter = OnePixelSplitter(false, "ArchitectureGenerator.TemplateEditor.Split", 0.55f)
            splitter.firstComponent = folderTree.component
            splitter.secondComponent = JBScrollPane(outlineArea)
            cell(splitter).align(Align.FILL).comment(message("editor.folders.comment"))
        }.resizableRow()
        row { label(message("editor.options.label")) }
        row {
            cell(optionTable.component).align(AlignX.FILL).comment(message("editor.options.comment"))
        }
    }.apply {
        preferredSize = JBUI.size(720, 680)
    }

    override fun createLeftSideActions(): Array<Action> {
        val source = BuiltInTemplates.find(original.id)?.takeIf { original.origin == TemplateOrigin.BUILT_IN } ?: return emptyArray()
        return arrayOf(object : AbstractAction(message("editor.reset")) {
            override fun actionPerformed(event: ActionEvent) = load(source)
        })
    }

    override fun getPreferredFocusedComponent(): JComponent = nameField

    override fun getDimensionServiceKey(): String = "ArchitectureGenerator.TemplateEditor"

    @Throws(TemplateFormatException::class)
    fun template(): ArchitectureTemplate = original.copy(
        name = nameField.text.trim(),
        description = descriptionField.text.trim(),
        icon = iconBox.item,
        options = optionTable.options,
        folders = FolderEdits.restoreFormerNames(FolderOutline.read(outlineArea.text), original.folders),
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

    override fun doOKAction() {
        folderTree.tree.stopEditing()
        optionTable.stopEditing()
        if (doValidateAll().isEmpty()) super.doOKAction()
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

    /** Shows the values of [source]; nothing is saved until the dialog is accepted. */
    internal fun load(source: ArchitectureTemplate) {
        nameField.text = source.name
        descriptionField.text = source.description
        iconBox.item = source.icon
        optionTable.reset(source.options)
        outlineArea.text = FolderOutline.write(source.folders)
    }

    private fun readOutline() {
        val folders = try {
            FolderOutline.read(outlineArea.text)
        } catch (_: TemplateFormatException) {
            // The error is shown on the text. The tree keeps the last valid folders and waits.
            folderTree.isEditable = false
            return
        }
        folderTree.isEditable = true
        folderTree.show(folders)
    }

    private fun showOutline(folders: List<FolderNode>) {
        updatingOutline = true
        try {
            outlineArea.text = FolderOutline.write(folders)
        } finally {
            updatingOutline = false
        }
        folderTree.isEditable = true
    }

    private fun renameOption(id: String, newId: String?) {
        // With invalid text, the text itself is the only complete version: leave its conditions for the user to fix.
        if (!folderTree.isEditable) return
        val folders = FolderEdits.renameOption(folderTree.folders, id, newId)
        folderTree.show(folders)
        showOutline(folders)
    }
}
