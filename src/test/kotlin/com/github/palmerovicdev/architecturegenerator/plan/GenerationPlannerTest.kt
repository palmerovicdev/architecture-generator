package com.github.palmerovicdev.architecturegenerator.plan

import com.github.palmerovicdev.architecturegenerator.template.FolderNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GenerationPlannerTest {
    private class Fake(override val isDirectory: Boolean, private val children: Map<String, Fake> = emptyMap()) : ExistingFile {
        override fun child(name: String) = children[name]
    }

    private fun folder(vararg children: Pair<String, Fake>) = Fake(true, children.toMap())
    private val file = Fake(false)
    private val template = listOf(FolderNode("application", listOf(FolderNode("port"))), FolderNode("domain"))

    private fun GenerationPlan.describe() = active.map { "${it.path.joinToString("/")} ${it.status}" }

    @Test
    fun emptyDestinationCreatesEverything() {
        val plan = GenerationPlanner.plan(folder(), template)
        assertEquals(listOf("application CREATE", "application/port CREATE", "domain CREATE"), plan.describe())
        assertNull(plan.blocker(reuseExisting = false))
    }

    @Test
    fun similarNamesAreNeverConfused() {
        val plan = GenerationPlanner.plan(folder("application.yml" to file, "old-application" to folder("port" to folder())), template)
        assertEquals(3, plan.foldersToCreate)
    }

    @Test
    fun existingFoldersAreCompletedOrBlockTheGeneration() {
        val plan = GenerationPlanner.plan(folder("application" to folder()), template)
        assertEquals(listOf("application REUSE", "application/port CREATE", "domain CREATE"), plan.describe())
        assertNull(plan.blocker(reuseExisting = true))
        assertNotNull(plan.blocker(reuseExisting = false))
    }

    @Test
    fun aFileInTheWayBlocksUntilThatFolderIsExcluded() {
        val destination = folder("application" to file)
        assertNotNull(GenerationPlanner.plan(destination, template).blocker(true))
        val without = GenerationPlanner.plan(destination, template, excluded = setOf(listOf("application")))
        assertEquals(listOf("domain CREATE"), without.describe())
        assertNull(without.blocker(true))
    }

    @Test
    fun nothingToDoIsReported() {
        val complete = folder("application" to folder("port" to folder()), "domain" to folder())
        assertNotNull(GenerationPlanner.plan(complete, template).blocker(true))
        assertNotNull(GenerationPlanner.plan(folder(), template, excluded = template.mapTo(mutableSetOf()) { listOf(it.name) }).blocker(true))
    }

    @Test
    fun rootFolderContainsTheTemplate() =
        assertEquals("orders/application/port CREATE", GenerationPlanner.plan(folder(), template, "orders").describe()[2])

    @Test
    fun gitkeepOnlyGoesToNewEmptyFolders() {
        val plan = GenerationPlanner.plan(folder("domain" to folder()), template, gitkeep = true)
        assertEquals(listOf("application/port/.gitkeep"), plan.active.filter { it.isFile }.map { it.path.joinToString("/") })
        assertEquals(2, plan.foldersToCreate)

        val childless = GenerationPlanner.plan(folder(), template, gitkeep = true, excluded = setOf(listOf("application", "port")))
        assertEquals(listOf("application/.gitkeep", "domain/.gitkeep"), childless.active.filter { it.isFile }.map { it.path.joinToString("/") })
    }

    @Test
    fun formerNameIsReportedAndLeftAlone() {
        val spring = listOf(FolderNode("middleware", formerName = "middelware"))
        assertEquals("middelware", GenerationPlanner.plan(folder("middelware" to folder()), spring).formerFolders.single().path.single())
        assertFalse(GenerationPlanner.plan(folder(), spring).formerFolders.isNotEmpty())
    }
}
