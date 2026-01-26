package com.github.nickdebaise.httprequestoptionspicker.service

import com.google.gson.JsonParser
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import java.io.File

@Service(Service.Level.PROJECT)
class EnvironmentService(private val project: Project) {

    companion object {
        const val ENV_FILE_NAME = "http-client.env.json"
        const val PRIVATE_ENV_FILE_NAME = "http-client.private.env.json"
    }

    /**
     * Get available environments for a specific .http file.
     * Searches upward from the file's directory to find environment files.
     */
    fun getAvailableEnvironments(httpFile: VirtualFile? = null): List<String> {
        val environments = mutableSetOf<String>()

        val envFiles = if (httpFile != null) {
            findEnvironmentFiles(httpFile)
        } else {
            // Fallback to project root for backward compatibility
            listOf(getEnvFileInProjectRoot(), getPrivateEnvFileInProjectRoot())
        }

        envFiles.forEach { envFile ->
            if (envFile.exists()) {
                environments.addAll(parseEnvironments(envFile))
            }
        }

        // If no environments found, provide a default
        if (environments.isEmpty()) {
            environments.add("dev")
        }

        return environments.sorted()
    }

    /**
     * Finds environment files by walking up from the .http file's directory
     * to the project root, following IntelliJ's HTTP Client behavior.
     */
    private fun findEnvironmentFiles(httpFile: VirtualFile): List<File> {
        val projectPath = project.basePath ?: return emptyList()
        val projectDir = File(projectPath)

        var currentDir = File(httpFile.parent.path)
        val envFiles = mutableListOf<File>()

        // Walk up the directory tree from the .http file to the project root
        while (currentDir.canonicalPath.startsWith(projectDir.canonicalPath)) {
            val envFile = File(currentDir, ENV_FILE_NAME)
            val privateEnvFile = File(currentDir, PRIVATE_ENV_FILE_NAME)

            if (envFile.exists()) {
                envFiles.add(envFile)
            }
            if (privateEnvFile.exists()) {
                envFiles.add(privateEnvFile)
            }

            // If we found files, stop searching (use closest files)
            if (envFiles.isNotEmpty()) {
                break
            }

            // Move up to parent directory
            currentDir = currentDir.parentFile ?: break
        }

        return envFiles
    }

    private fun parseEnvironments(file: File): Set<String> {
        return try {
            val json = JsonParser.parseString(file.readText()).asJsonObject
            json.keySet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun getEnvFileInProjectRoot(): File {
        val projectPath = project.basePath ?: throw IllegalStateException("Project base path is null")
        return File(projectPath, ENV_FILE_NAME)
    }

    private fun getPrivateEnvFileInProjectRoot(): File {
        val projectPath = project.basePath ?: throw IllegalStateException("Project base path is null")
        return File(projectPath, PRIVATE_ENV_FILE_NAME)
    }

    fun getDefaultEnvironment(httpFile: VirtualFile? = null): String {
        val environments = getAvailableEnvironments(httpFile)
        return environments.firstOrNull() ?: "dev"
    }
}
