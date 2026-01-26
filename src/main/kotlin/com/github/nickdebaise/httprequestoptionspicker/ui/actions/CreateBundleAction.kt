package com.github.nickdebaise.httprequestoptionspicker.ui.actions

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent

class CreateBundleAction : AnAction() {

    override fun actionPerformed(e: AnActionEvent) {
        // Stub implementation
        // Will be implemented later with the dialog
    }

    override fun update(e: AnActionEvent) {
        // Only show in HTTP request files
        e.presentation.isEnabledAndVisible = false // Disabled for now
    }
}
