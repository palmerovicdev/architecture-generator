package com.github.palmerovicdev.architecturegenerator.template

/** Position of a folder in a tree: the index at each level. An empty position is the root. */
typealias FolderPosition = List<Int>

/** Edits of a folder tree. Every function returns a new tree and leaves the original as it was. */
object FolderEdits {
    fun find(folders: List<FolderNode>, position: FolderPosition): FolderNode? {
        val folder = folders.getOrNull(position.firstOrNull() ?: return null) ?: return null
        return if (position.size == 1) folder else find(folder.children, position.drop(1))
    }

    fun childrenOf(folders: List<FolderNode>, position: FolderPosition): List<FolderNode> =
        if (position.isEmpty()) folders else find(folders, position)?.children.orEmpty()

    fun insert(folders: List<FolderNode>, parent: FolderPosition, index: Int, folder: FolderNode): List<FolderNode> =
        updateChildren(folders, parent) { it.toMutableList().apply { add(index.coerceIn(0, size), folder) } }

    fun remove(folders: List<FolderNode>, position: FolderPosition): List<FolderNode> =
        updateChildren(folders, position.dropLast(1)) { it.filterIndexed { index, _ -> index != position.last() } }

    fun update(folders: List<FolderNode>, position: FolderPosition, change: (FolderNode) -> FolderNode): List<FolderNode> =
        updateChildren(folders, position.dropLast(1)) { it.mapIndexed { index, folder -> if (index == position.last()) change(folder) else folder } }

    /**
     * Moves the folder at [from] to [index] in [parent], both as they are before the move.
     * Returns the new tree and position, or null when a folder would be moved into itself.
     */
    fun move(folders: List<FolderNode>, from: FolderPosition, parent: FolderPosition, index: Int): Pair<List<FolderNode>, FolderPosition>? {
        val folder = find(folders, from) ?: return null
        if (parent.take(from.size) == from) return null
        val fromParent = from.dropLast(1)
        // Removing the folder shifts the siblings that come after it.
        val newParent = parent.mapIndexed { level, value ->
            if (level == fromParent.size && parent.take(level) == fromParent && value > from.last()) value - 1 else value
        }
        val newIndex = if (parent == fromParent && index > from.last()) index - 1 else index
        val removed = remove(folders, from)
        val target = newIndex.coerceIn(0, childrenOf(removed, newParent).size)
        return insert(removed, newParent, target, folder) to newParent + target
    }

    fun freeName(siblings: List<FolderNode>, name: String): String {
        val taken = siblings.mapTo(mutableSetOf()) { it.name.lowercase() }
        return generateSequence(1) { it + 1 }.map { if (it == 1) name else "$name$it" }.first { it.lowercase() !in taken }
    }

    /** Follows the rename of an option, or drops its conditions when [newId] is null. */
    fun renameOption(folders: List<FolderNode>, id: String, newId: String?): List<FolderNode> = folders.map {
        it.copy(
            onlyIf = if (it.onlyIf == id) newId else it.onlyIf,
            unless = if (it.unless == id) newId else it.unless,
            children = renameOption(it.children, id, newId),
        )
    }

    /** The outline does not show former names: recovers those of the folders that keep their path. */
    fun restoreFormerNames(folders: List<FolderNode>, original: List<FolderNode>): List<FolderNode> = folders.map { folder ->
        val source = original.firstOrNull { it.name == folder.name }
        folder.copy(
            formerName = folder.formerName ?: source?.formerName,
            children = restoreFormerNames(folder.children, source?.children.orEmpty()),
        )
    }

    private fun updateChildren(
        folders: List<FolderNode>,
        parent: FolderPosition,
        change: (List<FolderNode>) -> List<FolderNode>,
    ): List<FolderNode> {
        if (parent.isEmpty()) return change(folders)
        return folders.mapIndexed { index, folder ->
            if (index == parent.first()) folder.copy(children = updateChildren(folder.children, parent.drop(1), change)) else folder
        }
    }
}
