package com.github.palmerovicdev.architecturegenerator.template

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FolderNamesTest {
    @Test
    fun acceptsUsualNames() =
        listOf("orders", "user_orders", "ok.name", ".github", "Ñandú", "viewModel", "console").forEach { assertNull(it, FolderNames.validate(it)) }

    @Test
    fun rejectsNamesThatAreNotOnePortableFolder() =
        listOf("", "  ", ".", "..", "a/b", "a\\b", "../x", "/abs", " lead", "trail ", "dot.", "a:b", "a*", "a\u0000", "CON", "nul.txt", "x".repeat(256))
            .forEach { assertNotNull("<$it>", FolderNames.validate(it)) }

    @Test
    fun appliesStyles() {
        for (name in listOf("User Orders", "userOrders", "user-orders", "user_orders")) {
            assertEquals("user_orders", NameStyle.SNAKE.apply(name))
            assertEquals("user-orders", NameStyle.KEBAB.apply(name))
            assertEquals("userOrders", NameStyle.CAMEL.apply(name))
        }
        assertEquals("User Orders", NameStyle.FREE.apply("User Orders"))
    }

    @Test
    fun stylesDoNotHideInvalidPaths() {
        assertEquals("a/B", NameStyle.SNAKE.apply("a/B"))
        assertEquals("..", NameStyle.CAMEL.apply(".."))
    }
}
