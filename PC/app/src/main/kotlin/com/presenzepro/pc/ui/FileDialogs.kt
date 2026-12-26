package com.presenzepro.pc.ui

import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Path

object FileDialogs {
    fun save(parent: Frame?, title: String, defaultName: String, extension: String): Path? {
        val dialog = FileDialog(parent, title, FileDialog.SAVE)
        dialog.file = defaultName
        dialog.isVisible = true
        val file = dialog.file ?: return null
        val directory = dialog.directory ?: return null
        var target = Path.of(directory, file)
        if (!target.fileName.toString().lowercase().endsWith(extension.lowercase())) {
            target = target.resolveSibling(target.fileName.toString() + extension)
        }
        return target
    }

    fun open(parent: Frame?, title: String, extension: String = ".json"): Path? {
        val dialog = FileDialog(parent, title, FileDialog.LOAD)
        dialog.filenameFilter = java.io.FilenameFilter { _, name -> name.lowercase().endsWith(extension.lowercase()) }
        dialog.isVisible = true
        val file = dialog.file ?: return null
        val directory = dialog.directory ?: return null
        return Path.of(directory, file)
    }

    fun openFolder(path: Path) {
        try {
            Files.createDirectories(path)
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(path.toFile())
        } catch (_: Exception) {
        }
    }
}
