package com.github.palmerovicdev.architecturegenerator.plan

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.ThrowableComputable
import com.intellij.openapi.vfs.VirtualFile
import java.io.IOException

data class GenerationResult(
    val createdFolders: Int,
    val reusedFolders: Int,
    /** First generated folder, or the destination when nothing was created. */
    val target: VirtualFile,
    val error: String? = null,
)

object GenerationExecutor {
    /** Writes the plan of [request] as one named command. Existing files are never changed. */
    fun execute(project: Project, request: GenerationRequest): GenerationResult =
        WriteCommandAction.writeCommandAction(project)
            .withName(message("command.name", request.template.name))
            .withGlobalUndo()
            .compute(ThrowableComputable<GenerationResult, RuntimeException> { write(project, request) })

    private fun write(project: Project, request: GenerationRequest): GenerationResult {
        val destination = request.destination
        fun rejected(reason: String) = GenerationResult(0, 0, destination, reason)

        Destination.problem(project, destination)?.let { return rejected(it) }
        // The disk may have changed since the preview was shown.
        val plan = request.plan()
        plan.blocker(request.reuseExisting)?.let { return rejected(it) }

        var created = 0
        var firstCreated: VirtualFile? = null

        fun apply(entry: PlanEntry, parent: VirtualFile) {
            if (entry.excluded) return
            if (entry.isFile) {
                parent.createChildData(this, entry.name)
                return
            }
            val folder = parent.findChild(entry.name) ?: parent.createChildDirectory(this, entry.name).also {
                created++
                if (firstCreated == null) firstCreated = it
            }
            entry.children.forEach { apply(it, folder) }
        }

        val error = try {
            plan.entries.forEach { apply(it, destination) }
            null
        } catch (e: IOException) {
            logger<GenerationExecutor>().warn("Could not generate ${request.template.id} in ${destination.path}", e)
            message("result.error.io", e.localizedMessage ?: e.javaClass.simpleName)
        }
        val root = request.rootName.takeIf(String::isNotEmpty)?.let(destination::findChild)
        return GenerationResult(created, plan.reused.size, root ?: firstCreated ?: destination, error)
    }
}

/** Returns why the plan must not be applied, or null when it can. */
fun GenerationPlan.blocker(reuseExisting: Boolean): String? = when {
    conflicts.isNotEmpty() -> message("plan.error.conflict", conflicts.first().path.joinToString("/"))
    !reuseExisting && reused.isNotEmpty() -> message("plan.error.exists", reused.first().path.joinToString("/"))
    active.isEmpty() -> message("plan.error.nothing.selected")
    !hasWork -> message("plan.error.nothing.to.create")
    else -> null
}
