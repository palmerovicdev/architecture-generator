package com.github.palmerovicdev.architecturegenerator.template

import com.intellij.openapi.util.IconLoader
import javax.swing.Icon

/** Closed set of icons a template can use, so that templates never reference arbitrary files. */
enum class TemplateIcon(val displayName: String) {
    FOLDERS("Folders"),
    LAYERS("Layers"),
    LEAF("Leaf"),
    HEXAGON("Hexagon"),
    ONION("Onion"),
    TRIANGLE("Triangle"),
    BINDING("Binding");

    val icon: Icon by lazy { IconLoader.getIcon("/icons/${name.lowercase()}.svg", TemplateIcon::class.java) }

    override fun toString(): String = displayName
}
