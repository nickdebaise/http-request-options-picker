package com.github.nickdebaise.httprequestoptionspicker.listeners

import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.fileEditor.FileEditorManagerListener
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiManager

class EditorOpenListener : FileEditorManagerListener {

    private val log = logger<EditorOpenListener>()

    override fun fileOpened(source: FileEditorManager, file: VirtualFile) {
        if (file.extension == "http" || file.extension == "rest") {
            val project = source.project
            val psiFile = PsiManager.getInstance(project).findFile(file)
            log.info("HTTP file opened: ${file.name}")
            log.info("  File type: ${file.fileType}")
            log.info("  PSI Language: ${psiFile?.language?.id}")
            log.info("  PSI Language Display Name: ${psiFile?.language?.displayName}")
        }
    }
}
