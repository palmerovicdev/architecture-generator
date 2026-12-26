package com.github.palmerovicdev.architecturegenerator.settings

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.TemplateOption
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.table.JBTable
import com.intellij.util.ui.JBUI
import javax.swing.JComponent
import javax.swing.ListSelectionModel
import javax.swing.table.AbstractTableModel

/** Options of a template. [onRename] gets the old id and the new one, or null when the option was removed. */
class OptionTable(initial: List<TemplateOption>, private val onRename: (String, String?) -> Unit, private val onChange: () -> Unit) {
    var options: List<TemplateOption> = initial
        private set

    internal val model = object : AbstractTableModel() {
        private val columns = listOf("editor.option.label", "editor.option.id", "editor.option.description")

        override fun getRowCount() = options.size
        override fun getColumnCount() = columns.size
        override fun getColumnName(column: Int) = message(columns[column])
        override fun isCellEditable(row: Int, column: Int) = true
        override fun getValueAt(row: Int, column: Int): String = options[row].let {
            when (column) {
                0 -> it.label
                1 -> it.id
                else -> it.description
            }
        }

        override fun setValueAt(value: Any?, row: Int, column: Int) {
            val old = options.getOrNull(row) ?: return
            val text = value?.toString()?.trim().orEmpty()
            val new = when (column) {
                0 -> old.copy(label = text.ifEmpty { old.label })
                // An unusable id would leave the folders that depend on it without option.
                1 -> if (TemplateOption.isValidId(text) && options.none { it !== old && it.id == text }) old.copy(id = text) else old
                else -> old.copy(description = text)
            }
            if (new == old) return
            options = options.mapIndexed { index, option -> if (index == row) new else option }
            if (new.id != old.id) onRename(old.id, new.id)
            onChange()
        }
    }

    private val table = JBTable(model)

    val component: JComponent = ToolbarDecorator.createDecorator(table)
        .setAddAction { add() }
        .setRemoveAction { remove(table.selectedRow) }
        .disableUpDownActions()
        .setPreferredSize(JBUI.size(200, 110))
        .createPanel()

    init {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION)
        table.emptyText.text = message("editor.options.empty")
        table.getAccessibleContext().accessibleName = message("editor.options")
    }

    fun reset(options: List<TemplateOption>) {
        if (table.isEditing) table.cellEditor.cancelCellEditing()
        this.options = options
        model.fireTableDataChanged()
    }

    internal fun add() {
        val id = generateSequence(1) { it + 1 }.map { "option$it" }.first { id -> options.none { it.id == id } }
        options = options + TemplateOption(id, message("editor.option.new"))
        model.fireTableDataChanged()
        table.selectionModel.setSelectionInterval(options.lastIndex, options.lastIndex)
        onChange()
    }

    internal fun remove(row: Int) {
        val removed = options.getOrNull(row) ?: return
        if (table.isEditing) table.cellEditor.cancelCellEditing()
        options = options - removed
        model.fireTableDataChanged()
        onRename(removed.id, null)
        onChange()
    }

    /** Commits the cell being edited, so that accepting the dialog does not lose it. */
    fun stopEditing() {
        if (table.isEditing) table.cellEditor.stopCellEditing()
    }
}
