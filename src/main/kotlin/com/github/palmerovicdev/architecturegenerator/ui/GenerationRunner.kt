package com.github.palmerovicdev.architecturegenerator.ui

import com.github.palmerovicdev.architecturegenerator.ArchitectureGeneratorBundle.message
import com.github.palmerovicdev.architecturegenerator.plan.GenerationExecutor
import com.github.palmerovicdev.architecturegenerator.plan.GenerationRequest
import com.github.palmerovicdev.architecturegenerator.plan.GenerationResult
import com.github.palmerovicdev.architecturegenerator.settings.GeneratorSettings
import com.intellij.ide.projectView.ProjectView
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.project.Project

/** Runs a generation and reports it once, whatever the number of folders. */
object GenerationRunner {
    private const val NOTIFICATION_GROUP = "Architecture Generator"

    fun run(project: Project, request: GenerationRequest) {
        val result = GenerationExecutor.execute(project, request)
        val settings = GeneratorSettings.getInstance().state
        settings.lastTemplate = request.template.id
        if (result.createdFolders > 0 && settings.selectResult) {
            ProjectView.getInstance(project).select(null, result.target, true)
        }
        notify(project, request, result)
    }

    private fun notify(project: Project, request: GenerationRequest, result: GenerationResult) {
        val summary = message("result.summary", result.createdFolders, result.reusedFolders)
        val group = NotificationGroupManager.getInstance().getNotificationGroup(NOTIFICATION_GROUP)
        val notification = when {
            result.error == null ->
                group.createNotification(message("result.title.success", request.template.name), summary, NotificationType.INFORMATION)
            result.createdFolders == 0 ->
                group.createNotification(message("result.title.nothing"), result.error, NotificationType.WARNING)
            else ->
                group.createNotification(message("result.title.partial"), "${result.error} $summary", NotificationType.ERROR)
        }
        notification.notify(project)
    }
}
