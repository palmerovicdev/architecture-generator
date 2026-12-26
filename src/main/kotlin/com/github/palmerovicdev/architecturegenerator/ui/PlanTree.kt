package com.github.palmerovicdev.architecturegenerator.ui

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.plan.EntryStatus
import com.github.palmerovicdev.architecturegenerator.plan.PlanEntry
import com.intellij.icons.AllIcons
import com.intellij.ui.CheckboxTree
import com.intellij.ui.CheckboxTreeBase
import com.intellij.ui.CheckedTreeNode
import com.intellij.ui.SimpleTextAttributes
import com.intellij.util.ui.tree.TreeUtil
import javax.swing.JTree
import javax.swing.SwingUtilities
import javax.swing.tree.DefaultTreeModel

/** Preview of a plan. Unchecked folders are left out; [onExclusionChange] fires when the user toggles one. */
class PlanTree(private val onExclusionChange: () -> Unit) :
    CheckboxTree(Renderer(), CheckedTreeNode(null), CheckboxTreeBase.CheckPolicy(true, true, true, false)) {

    private var updating = false
    private var changePending = false

    init {
        isRootVisible = false
        showsRootHandles = true
        // The getter creates it; the property syntax would read the still empty field.
        getAccessibleContext().accessibleName = message("dialog.preview")
    }

    val excluded: Set<List<String>>
        get() = buildSet {
            fun visit(node: CheckedTreeNode) {
                val entry = node.userObject as? PlanEntry
                if (entry != null && !entry.isFile && !node.isChecked) {
                    add(entry.path)
                    return
                }
                node.children().asSequence().filterIsInstance<CheckedTreeNode>().forEach(::visit)
            }
            visit(model.root as CheckedTreeNode)
        }

    fun show(entries: List<PlanEntry>) {
        updating = true
        try {
            val selected = (selectionPath?.lastPathComponent as? CheckedTreeNode)?.userObject as? PlanEntry
            val root = CheckedTreeNode(null)
            entries.forEach { root.add(node(it)) }
            model = DefaultTreeModel(root)
            TreeUtil.expandAll(this)
            if (selected != null) {
                TreeUtil.findNode(root) { ((it as CheckedTreeNode).userObject as? PlanEntry)?.path == selected.path }
                    ?.let { TreeUtil.selectNode(this, it) }
            }
        } finally {
            updating = false
        }
    }

    override fun onNodeStateChanged(node: CheckedTreeNode?) {
        // One click changes several nodes: wait until all of them have their final state.
        if (updating || changePending) return
        changePending = true
        SwingUtilities.invokeLater {
            changePending = false
            onExclusionChange()
        }
    }

    private fun node(entry: PlanEntry): CheckedTreeNode = CheckedTreeNode(entry).apply {
        isChecked = !entry.excluded
        isEnabled = !entry.isFile
        entry.children.forEach { add(node(it)) }
    }

    private class Renderer : CheckboxTreeCellRenderer() {
        override fun customizeRenderer(
            tree: JTree, value: Any, selected: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean,
        ) {
            val entry = (value as? CheckedTreeNode)?.userObject as? PlanEntry ?: return
            val conflict = entry.status == EntryStatus.CONFLICT && !entry.excluded
            textRenderer.icon = when {
                conflict -> AllIcons.General.Error
                entry.isFile -> AllIcons.FileTypes.Text
                else -> AllIcons.Nodes.Folder
            }
            textRenderer.append(
                entry.name,
                when {
                    entry.excluded -> SimpleTextAttributes.GRAYED_ATTRIBUTES
                    conflict -> SimpleTextAttributes.ERROR_ATTRIBUTES
                    else -> SimpleTextAttributes.REGULAR_ATTRIBUTES
                },
            )
            // The status is always written, so that it never depends on color alone.
            val status = when {
                entry.excluded -> message("preview.skipped")
                entry.status == EntryStatus.CREATE -> message("preview.new")
                entry.status == EntryStatus.REUSE -> message("preview.exists")
                else -> message("preview.conflict")
            }
            textRenderer.append("  $status", SimpleTextAttributes.GRAYED_SMALL_ATTRIBUTES)
        }
    }
}
