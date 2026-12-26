package com.github.palmerovicdev.architecturegenerator.ui

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.plan.Destination
import com.github.palmerovicdev.architecturegenerator.plan.GenerationPlan
import com.github.palmerovicdev.architecturegenerator.plan.GenerationRequest
import com.github.palmerovicdev.architecturegenerator.plan.blocker
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorProjectSettings
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorSettings
import com.github.palmerovicdev.architecturegenerator.settings.TemplateCatalog
import com.github.palmerovicdev.architecturegenerator.settings.TemplateEditorDialog
import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.github.palmerovicdev.architecturegenerator.template.FolderNames
import com.github.palmerovicdev.architecturegenerator.template.TemplateFormatException
import com.intellij.icons.AllIcons
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.observable.util.whenItemSelected
import com.intellij.openapi.observable.util.whenTextChanged
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.TextFieldWithBrowseButton
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.util.text.StringUtil
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.Align
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.COLUMNS_MEDIUM
import com.intellij.ui.dsl.builder.LabelPosition
import com.intellij.ui.dsl.builder.columns
import com.intellij.ui.dsl.builder.panel
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import java.io.IOException
import javax.swing.DefaultComboBoxModel
import javax.swing.JComponent
import javax.swing.JEditorPane
import javax.swing.JPanel

/** The one dialog used by every architecture. It only collects choices: nothing is written until it is accepted. */
class GenerateDialog(
    private val project: Project,
    private var catalog: TemplateCatalog,
    initialTemplate: ArchitectureTemplate,
    private val initialDestination: VirtualFile,
) : DialogWrapper(project) {
    private val projectSettings = GeneratorProjectSettings.getInstance(project)
    internal val templateBox = ComboBox(
        (catalog.visible + initialTemplate).distinctBy { it.id }.toTypedArray(),
    )
    internal val locationField = TextFieldWithBrowseButton()
    internal val nameField = JBTextField()
    private val reuseBox = JBCheckBox(message("dialog.reuse"), GeneratorSettings.getInstance().state.reuseExisting)
    private val optionsPanel = JPanel(BorderLayout())
    internal val optionBoxes = linkedMapOf<String, JBCheckBox>()
    internal val tree = PlanTree(::readExclusions)
    private lateinit var descriptionLabel: JEditorPane
    private lateinit var summaryLabel: JEditorPane

    /** Folders the user unchecked. */
    private var excluded: Set<List<String>> = emptySet()
    private var plan: GenerationPlan? = null

    private val template: ArchitectureTemplate get() = templateBox.item

    init {
        title = message("dialog.title")
        templateBox.renderer = IconTextRenderer({ it.icon.icon }, { it.name })
        templateBox.item = initialTemplate
        templateBox.isSwingPopup = false
        locationField.text = initialDestination.presentableUrl
        locationField.addBrowseFolderListener(
            project,
            FileChooserDescriptorFactory.singleDir()
                .withTitle(message("dialog.location.choose"))
                .withRoots(listOfNotNull(project.guessProjectDir())),
        )
        nameField.emptyText.text = message("dialog.name.empty")
        init()
        showOptions()
        refresh()
        templateBox.whenItemSelected(disposable) {
            excluded = emptySet()
            showOptions()
            refresh()
        }
        locationField.textField.whenTextChanged(disposable) { refresh() }
        nameField.whenTextChanged(disposable) { refresh() }
        reuseBox.addActionListener { refresh() }
        initValidation()
    }

    override fun createCenterPanel(): JComponent = panel {
        row(message("dialog.architecture")) {
            cell(templateBox).align(AlignX.FILL).resizableColumn()
            link(message("dialog.edit")) { editTemplate() }
        }
        row("") { descriptionLabel = comment("").component }
        row(message("dialog.location")) {
            cell(locationField).columns(COLUMNS_MEDIUM).align(AlignX.FILL)
        }
        row(message("dialog.name")) {
            cell(nameField).align(AlignX.FILL).comment(message("dialog.name.comment"))
        }
        row { cell(optionsPanel).align(AlignX.FILL) }
        row { cell(reuseBox) }
        row {
            scrollCell(tree).align(Align.FILL)
                .label(message("dialog.preview.label"), LabelPosition.TOP)
        }.resizableRow()
        row { summaryLabel = comment("").component }
        for (problem in catalog.problems) {
            row { icon(AllIcons.General.Warning); text(StringUtil.escapeXmlEntities(problem)) }
        }
    }.apply {
        preferredSize = JBUI.size(520, 560)
    }

    override fun getPreferredFocusedComponent(): JComponent = nameField

    override fun getDimensionServiceKey(): String = "ArchitectureGenerator.GenerateDialog"

    /** The current choices, or null while the destination does not exist. */
    fun request(): GenerationRequest? {
        val root = rootName()
        return GenerationRequest(
            template,
            destination() ?: return null,
            root,
            optionBoxes.filterValues { it.isSelected }.keys.toSet(),
            projectSettings.state.gitkeep,
            reuseBox.isSelected,
            excluded.mapTo(mutableSetOf()) { if (root.isEmpty()) it else listOf(root) + it },
        )
    }

    public override fun doValidateAll(): List<ValidationInfo> {
        val name = rootName()
        if (nameField.text.isNotEmpty()) {
            FolderNames.validate(name)?.let { return listOf(ValidationInfo(it, nameField)) }
        }
        Destination.problem(project, destination())?.let { return listOf(ValidationInfo(it, locationField.textField)) }
        return listOfNotNull(plan?.blocker(reuseBox.isSelected)?.let { ValidationInfo(it) })
    }

    override fun doOKAction() {
        optionBoxes.forEach { (id, box) -> projectSettings.setOption(template.id, id, box.isSelected) }
        super.doOKAction()
    }

    private fun rootName(): String = projectSettings.state.nameStyle.apply(nameField.text)

    private fun destination(): VirtualFile? {
        val path = locationField.text.trim()
        if (path == initialDestination.presentableUrl) return initialDestination.takeIf { it.isValid }
        return LocalFileSystem.getInstance().findFileByPath(FileUtil.toSystemIndependentName(path))
    }

    /** Edits the selected template and saves it right away, for this and later generations. */
    private fun editTemplate() {
        val editor = TemplateEditorDialog(project, template, (catalog.templates - template).mapTo(mutableSetOf()) { it.name })
        if (!editor.showAndGet()) return
        val edited = editor.template()
        try {
            TemplateCatalog.save(project, edited)
        } catch (e: TemplateFormatException) {
            Messages.showErrorDialog(project, e.message.orEmpty(), message("settings.error.title"))
            return
        } catch (e: IOException) {
            Messages.showErrorDialog(project, e.localizedMessage.orEmpty(), message("settings.error.title"))
            return
        }
        showEdited(edited.id)
    }

    internal fun showEdited(id: String) {
        catalog = TemplateCatalog.load(project)
        val edited = catalog.find(id) ?: return
        templateBox.model = DefaultComboBoxModel((catalog.visible + edited).distinctBy { it.id }.toTypedArray())
        templateBox.item = edited
        excluded = emptySet()
        showOptions()
        refresh()
    }

    private fun showOptions() {
        val enabled = projectSettings.enabledOptions(template)
        optionBoxes.clear()
        optionsPanel.removeAll()
        if (template.options.isNotEmpty()) {
            optionsPanel.add(
                panel {
                    for (option in template.options) {
                        row {
                            val box = checkBox(option.label).component
                            if (option.description.isNotEmpty()) box.toolTipText = option.description
                            box.accessibleContext.accessibleDescription = option.description
                            box.isSelected = option.id in enabled
                            box.addActionListener { refresh() }
                            optionBoxes[option.id] = box
                        }.rowComment(StringUtil.escapeXmlEntities(option.description))
                    }
                },
            )
        }
        optionsPanel.revalidate()
        descriptionLabel.text = StringUtil.escapeXmlEntities(template.description)
    }

    /** Paths are kept relative to the root folder, so that renaming it does not lose them. */
    private fun readExclusions() {
        val depth = if (rootName().isEmpty()) 0 else 1
        excluded = tree.excluded.mapTo(mutableSetOf()) { it.drop(depth) }
        refresh()
    }

    private fun refresh() {
        val root = rootName()
        val nameIsValid = root.isEmpty() || FolderNames.validate(root) == null
        val current = request()
            ?.takeIf { nameIsValid && Destination.problem(project, it.destination) == null }
            ?.plan()
        plan = current
        tree.show(current?.entries.orEmpty())
        summaryLabel.text = current?.let(::summary).orEmpty()
        setOKButtonText(message("dialog.create", current?.foldersToCreate ?: 0))
        isOKActionEnabled = doValidateAll().isEmpty()
    }

    private fun summary(plan: GenerationPlan): String {
        val former = plan.formerFolders.joinToString("") {
            "<br>" + message("dialog.former", it.path.joinToString("/"), it.currentName)
        }
        return message("dialog.summary", plan.foldersToCreate, plan.reused.size) + former
    }
}
