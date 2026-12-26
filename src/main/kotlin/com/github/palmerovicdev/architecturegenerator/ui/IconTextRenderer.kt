package com.github.palmerovicdev.architecturegenerator.ui

import com.intellij.ui.ColoredListCellRenderer
import javax.swing.Icon
import javax.swing.JList

/** Combo box row with an icon and a text, built only on stable platform API. */
class IconTextRenderer<T>(private val iconOf: (T) -> Icon, private val textOf: (T) -> String) : ColoredListCellRenderer<T>() {
    override fun customizeCellRenderer(list: JList<out T>, value: T?, index: Int, selected: Boolean, hasFocus: Boolean) {
        if (value == null) return
        icon = iconOf(value)
        append(textOf(value))
    }
}
