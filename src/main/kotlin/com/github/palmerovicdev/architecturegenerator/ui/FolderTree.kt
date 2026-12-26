package com.github.palmerovicdev.architecturegenerator.ui

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.template.FolderEdits
import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import com.github.palmerovicdev.architecturegenerator.template.FolderPosition
import com.github.palmerovicdev.architecturegenerator.template.TemplateOption
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.project.DumbAwareAction
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.ToolbarDecorator
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import javax.swing.DefaultCellEditor
import javax.swing.DropMode
import javax.swing.Icon
import javax.swing.JComponent
import javax.swing.JTextField
import javax.swing.JTree
import javax.swing.TransferHandler
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel
import javax.swing.tree.TreePath
import javax.swing.tree.TreeSelectionModel

/**
 * Editable folder tree of a template. Folders are renamed in place and moved with the toolbar or by dragging them.
 * [onChange] receives the whole new tree after each edit of the user.
 */
class FolderTree(private val options: () -> List<TemplateOption>, private val onChange: (List<FolderNode>) -> Unit) {
    var folders: List<FolderNode> = emptyList()
        private set

    /** False while the text next to the tree cannot be read: editing would discard it. */
    var isEditable: Boolean = true
        set(value) {
            field = value
            tree.isEnabled = value
            tree.isEditable = value
        }

    internal val tree = object : Tree(DefaultMutableTreeNode()) {
        override fun convertValueToText(
            value: Any?, selected: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean,
        ): String = ((value as? DefaultMutableTreeNode)?.userObject as? FolderNode)?.name.orEmpty()
    }

    val component: JComponent

    init {
        tree.isRootVisible = false
        tree.showsRootHandles = true
        tree.isEditable = true
        tree.selectionModel.selectionMode = TreeSelectionModel.SINGLE_TREE_SELECTION
        tree.cellRenderer = Renderer()
        tree.cellEditor = DefaultCellEditor(JTextField())
        tree.invokesStopCellEditing = true
        tree.getAccessibleContext().accessibleName = message("editor.folders")
        tree.dropMode = DropMode.ON_OR_INSERT
        tree.transferHandler = MoveHandler()
        if (!java.awt.GraphicsEnvironment.isHeadless()) tree.dragEnabled = true

        component = ToolbarDecorator.createDecorator(tree)
            .setAddAction { add(asChild = false) }
            .setAddActionName(message("editor.add"))
            .setAddActionUpdater { isEditable }
            .setEditAction { tree.selectionPath?.let(tree::startEditingAtPath) }
            .setEditActionName(message("editor.rename"))
            .setEditActionUpdater { canEditSelection() }
            .setRemoveAction { remove() }
            .setRemoveActionUpdater { canEditSelection() }
            .setMoveUpAction { shift(-1) }
            .setMoveUpActionUpdater { canShift(-1) }
            .setMoveDownAction { shift(1) }
            .setMoveDownActionUpdater { canShift(1) }
            .addExtraAction(action("editor.add.child", AllIcons.Actions.NewFolder, ::canEditSelection) { add(asChild = true) })
            .addExtraAction(
                action("editor.condition", AllIcons.General.Filter, { canEditSelection() && options().isNotEmpty() }, ::chooseCondition),
            )
            .createPanel()
    }

    fun show(folders: List<FolderNode>, selection: FolderPosition? = selected()) {
        this.folders = folders
        val root = DefaultMutableTreeNode()
        fun fill(parent: DefaultMutableTreeNode, children: List<FolderNode>) {
            for (child in children) parent.add(DefaultMutableTreeNode(child).also { fill(it, child.children) })
        }
        fill(root, folders)
        tree.model = Model(root)
        TreeUtil.expandAll(tree)
        select(selection)
    }

    internal fun selected(): FolderPosition? = tree.selectionPath?.let(::positionOf)?.takeIf { it.isNotEmpty() }

    internal fun select(position: FolderPosition?) {
        var node = tree.model.root as DefaultMutableTreeNode
        for (index in position ?: return) node = if (index < node.childCount) node.getChildAt(index) as DefaultMutableTreeNode else return
        val path = TreePath(node.path)
        tree.selectionPath = path
        tree.scrollPathToVisible(path)
    }

    internal fun add(asChild: Boolean) {
        val selected = selected()
        val parent = if (selected == null) emptyList() else if (asChild) selected else selected.dropLast(1)
        val siblings = FolderEdits.childrenOf(folders, parent)
        val index = if (selected == null || asChild) siblings.size else selected.last() + 1
        val folder = FolderNode(FolderEdits.freeName(siblings, message("editor.new.folder")))
        change(FolderEdits.insert(folders, parent, index, folder), parent + index)
        // The name is a placeholder: let the user type the real one right away.
        if (tree.isShowing) tree.startEditingAtPath(tree.selectionPath)
    }

    internal fun remove() {
        val position = selected() ?: return
        val siblings = FolderEdits.childrenOf(folders, position.dropLast(1)).size - 1
        val next = if (siblings > 0) position.dropLast(1) + position.last().coerceAtMost(siblings - 1) else position.dropLast(1)
        change(FolderEdits.remove(folders, position), next)
    }

    internal fun shift(offset: Int) {
        val position = selected() ?: return
        if (!canShift(offset)) return
        // Positions are given before the move, so going down skips the folder itself.
        moveTo(position, position.dropLast(1), position.last() + if (offset > 0) 2 else -1)
    }

    internal fun setCondition(onlyIf: String?, unless: String?) {
        val position = selected() ?: return
        change(FolderEdits.update(folders, position) { it.copy(onlyIf = onlyIf, unless = unless) }, position)
    }

    private fun moveTo(from: FolderPosition, parent: FolderPosition, index: Int): Boolean {
        val (moved, position) = FolderEdits.move(folders, from, parent, index) ?: return false
        change(moved, position)
        return true
    }

    private fun change(folders: List<FolderNode>, selection: FolderPosition?) {
        show(folders, selection)
        onChange(folders)
    }

    private fun canEditSelection() = isEditable && selected() != null

    private fun canShift(offset: Int): Boolean {
        val position = selected() ?: return false
        return isEditable && position.last() + offset in FolderEdits.childrenOf(folders, position.dropLast(1)).indices
    }

    private fun positionOf(path: TreePath): FolderPosition = path.path.toList().zipWithNext { parent, child ->
        (parent as DefaultMutableTreeNode).getIndex(child as DefaultMutableTreeNode)
    }

    private fun chooseCondition() {
        class Choice(val text: String, val onlyIf: String?, val unless: String?) {
            override fun toString() = text
        }

        val choices = listOf(Choice(message("editor.condition.always"), null, null)) + options().flatMap {
            listOf(
                Choice(message("editor.condition.if", it.label), it.id, null),
                Choice(message("editor.condition.unless", it.label), null, it.id),
            )
        }
        JBPopupFactory.getInstance().createPopupChooserBuilder(choices)
            .setTitle(message("editor.condition.title"))
            .setItemChosenCallback { setCondition(it.onlyIf, it.unless) }
            .createPopup()
            .showInCenterOf(tree)
    }

    private fun action(key: String, icon: Icon, enabled: () -> Boolean, run: () -> Unit) =
        object : DumbAwareAction(message(key), null, icon) {
            override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.EDT
            override fun update(event: AnActionEvent) {
                event.presentation.isEnabled = enabled()
            }

            override fun actionPerformed(event: AnActionEvent) = run()
        }

    private inner class Model(root: DefaultMutableTreeNode) : DefaultTreeModel(root) {
        /** Called by the tree when the user finishes renaming. */
        override fun valueForPathChanged(path: TreePath, newValue: Any?) {
            val position = positionOf(path)
            val name = newValue?.toString()?.trim().orEmpty()
            if (name.isEmpty() || name == FolderEdits.find(folders, position)?.name) return
            change(FolderEdits.update(folders, position) { it.copy(name = name) }, position)
        }
    }

    private inner class Renderer : ColoredTreeCellRenderer() {
        override fun customizeCellRenderer(
            tree: JTree, value: Any?, selected: Boolean, expanded: Boolean, leaf: Boolean, row: Int, hasFocus: Boolean,
        ) {
            val folder = (value as? DefaultMutableTreeNode)?.userObject as? FolderNode ?: return
            icon = AllIcons.Nodes.Folder
            append(folder.name)
            fun label(id: String) = options().firstOrNull { it.id == id }?.label ?: id
            folder.onlyIf?.let { append("  " + message("editor.condition.if", label(it)), SimpleTextAttributes.GRAYED_SMALL_ATTRIBUTES) }
            folder.unless?.let { append("  " + message("editor.condition.unless", label(it)), SimpleTextAttributes.GRAYED_SMALL_ATTRIBUTES) }
        }
    }

    /** Moves folders inside this tree. Nothing can be dropped from outside. */
    private inner class MoveHandler : TransferHandler() {
        private var dragged: FolderPosition? = null

        override fun getSourceActions(component: JComponent): Int = if (isEditable) MOVE else NONE

        override fun createTransferable(component: JComponent): Transferable? {
            dragged = selected()
            return dragged?.let { StringSelection(FolderEdits.find(folders, it)?.name.orEmpty()) }
        }

        override fun exportDone(source: JComponent, data: Transferable?, action: Int) {
            dragged = null
        }

        override fun canImport(support: TransferSupport): Boolean {
            val from = dragged ?: return false
            val target = (support.dropLocation as? JTree.DropLocation)?.path ?: return false
            return support.isDrop && support.isDataFlavorSupported(DataFlavor.stringFlavor) && positionOf(target).take(from.size) != from
        }

        override fun importData(support: TransferSupport): Boolean {
            if (!canImport(support)) return false
            val location = support.dropLocation as JTree.DropLocation
            val parent = positionOf(location.path)
            // -1 means that it was dropped on the folder, not between two of them.
            val index = location.childIndex.takeIf { it >= 0 } ?: FolderEdits.childrenOf(folders, parent).size
            return moveTo(dragged ?: return false, parent, index)
        }
    }
}
