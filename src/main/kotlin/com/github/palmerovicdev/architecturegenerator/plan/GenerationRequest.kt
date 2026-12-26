package com.github.palmerovicdev.architecturegenerator.plan

import com.github.palmerovicdev.architecturegenerator.template.ArchitectureTemplate
import com.intellij.openapi.vfs.VirtualFile

/** Everything the user chose. The plan is derived from it, for the preview and again right before writing. */
data class GenerationRequest(
    val template: ArchitectureTemplate,
    val destination: VirtualFile,
    val rootName: String = "",
    val enabledOptions: Set<String> = emptySet(),
    val gitkeep: Boolean = false,
    val reuseExisting: Boolean = true,
    val excluded: Set<List<String>> = emptySet(),
) {
    fun plan(): GenerationPlan = GenerationPlanner.plan(
        VirtualExistingFile(destination),
        template.foldersFor(enabledOptions),
        rootName,
        gitkeep,
        excluded,
    )
}
