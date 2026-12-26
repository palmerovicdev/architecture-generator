package com.github.palmerovicdev.architecturegenerator.template

/** Folder of a template. [onlyIf] and [unless] refer to the id of a [TemplateOption]. */
data class FolderNode(
    val name: String,
    val children: List<FolderNode> = emptyList(),
    val onlyIf: String? = null,
    val unless: String? = null,
    /** Name used by older plugin versions; only used to warn, existing folders are never renamed. */
    val formerName: String? = null,
)

data class TemplateOption(val id: String, val label: String, val description: String = "") {
    companion object {
        private val VALID_ID = Regex("[A-Za-z0-9_-]+")

        fun isValidId(id: String): Boolean = VALID_ID.matches(id)
    }
}

enum class TemplateOrigin { BUILT_IN, USER, PROJECT }

data class ArchitectureTemplate(
    val id: String,
    val name: String,
    val description: String = "",
    val icon: TemplateIcon = TemplateIcon.FOLDERS,
    val folders: List<FolderNode>,
    val options: List<TemplateOption> = emptyList(),
    val origin: TemplateOrigin = TemplateOrigin.USER,
) {
    /** Folders that apply for the given set of enabled option ids. */
    fun foldersFor(enabledOptions: Set<String>): List<FolderNode> = folders.filterFor(enabledOptions)

    private fun List<FolderNode>.filterFor(enabled: Set<String>): List<FolderNode> =
        filter { (it.onlyIf == null || it.onlyIf in enabled) && (it.unless == null || it.unless !in enabled) }
            .map { it.copy(children = it.children.filterFor(enabled)) }
}
