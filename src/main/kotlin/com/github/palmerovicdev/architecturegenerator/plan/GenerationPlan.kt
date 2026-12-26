package com.github.palmerovicdev.architecturegenerator.plan

import com.github.palmerovicdev.architecturegenerator.template.FolderNode

enum class EntryStatus { CREATE, REUSE, CONFLICT }

/** One folder, or one .gitkeep file, of a [GenerationPlan]. [path] is relative to the destination. */
data class PlanEntry(
    val path: List<String>,
    val status: EntryStatus,
    val children: List<PlanEntry> = emptyList(),
    val isFile: Boolean = false,
    val excluded: Boolean = false,
) {
    val name: String get() = path.last()
}

data class FormerFolder(val path: List<String>, val currentName: String)

data class GenerationPlan(val entries: List<PlanEntry>, val formerFolders: List<FormerFolder> = emptyList()) {
    /** Entries that take part in the generation, parents before children. */
    val active: List<PlanEntry> by lazy {
        buildList {
            fun visit(entry: PlanEntry) {
                if (entry.excluded) return
                add(entry)
                entry.children.forEach(::visit)
            }
            entries.forEach(::visit)
        }
    }
    val foldersToCreate: Int get() = active.count { it.status == EntryStatus.CREATE && !it.isFile }
    val reused: List<PlanEntry> get() = active.filter { it.status == EntryStatus.REUSE }
    val conflicts: List<PlanEntry> get() = active.filter { it.status == EntryStatus.CONFLICT }
    val hasWork: Boolean get() = active.any { it.status == EntryStatus.CREATE }
}

/** The part of the file system the planner needs. Lookups must be exact, following the case rules of the disk. */
interface ExistingFile {
    val isDirectory: Boolean
    fun child(name: String): ExistingFile?
}

object GenerationPlanner {
    const val GITKEEP = ".gitkeep"

    fun plan(
        destination: ExistingFile,
        folders: List<FolderNode>,
        rootName: String? = null,
        gitkeep: Boolean = false,
        excluded: Set<List<String>> = emptySet(),
    ): GenerationPlan {
        val former = mutableListOf<FormerFolder>()

        fun visit(folder: FolderNode, parentPath: List<String>, parent: ExistingFile?, parentExcluded: Boolean): PlanEntry {
            val path = parentPath + folder.name
            val isExcluded = parentExcluded || path in excluded
            val existing = parent?.child(folder.name)
            val status = when {
                existing == null -> EntryStatus.CREATE
                existing.isDirectory -> EntryStatus.REUSE
                else -> EntryStatus.CONFLICT
            }
            if (!isExcluded && status == EntryStatus.CREATE && folder.formerName != null &&
                parent?.child(folder.formerName)?.isDirectory == true
            ) {
                former += FormerFolder(parentPath + folder.formerName, folder.name)
            }
            val directory = existing?.takeIf { it.isDirectory }
            val children = folder.children.map { visit(it, path, directory, isExcluded) }
            val needsGitkeep = gitkeep && status == EntryStatus.CREATE && children.none { !it.excluded }
            return PlanEntry(
                path, status,
                if (needsGitkeep) children + PlanEntry(path + GITKEEP, EntryStatus.CREATE, isFile = true, excluded = isExcluded) else children,
                excluded = isExcluded,
            )
        }

        val tree = if (rootName.isNullOrEmpty()) folders else listOf(FolderNode(rootName, folders))
        val entries = tree.map { visit(it, emptyList(), destination, false) }
        return GenerationPlan(entries, former)
    }
}
