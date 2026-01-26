package com.github.nickdebaise.httprequestoptionspicker.listeners

import com.github.nickdebaise.httprequestoptionspicker.storage.BundleStorageManager
import com.intellij.openapi.components.service
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent

class FileChangeListener : BulkFileListener {

    override fun after(events: List<VFileEvent>) {
        for (event in events) {
            val file = event.file ?: continue

            if (file.name == BundleStorageManager.STORAGE_FILE_NAME) {
                // Invalidate cache for all projects
                ProjectManager.getInstance().openProjects.forEach { project ->
                    project.service<BundleStorageManager>().invalidateCache()
                }
            }
        }
    }
}
