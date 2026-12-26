package com.github.palmerovicdev.architecturegenerator

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.PropertyKey

private const val BUNDLE = "messages.ArchitectureGeneratorBundle"

object ArchitectureGeneratorBundle {
    private val bundle = DynamicBundle(ArchitectureGeneratorBundle::class.java, BUNDLE)

    @Nls
    fun message(@PropertyKey(resourceBundle = BUNDLE) key: String, vararg params: Any): String =
        bundle.getMessage(key, *params)
}
