package com.github.nickdebaise.httprequestoptionspicker.service

import com.google.gson.JsonParser
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import java.io.File

@Service(Service.Level.PROJECT)
class EnvironmentService(private val project: Project) {

    companion object {
        const val ENV_FILE_NAME = "http-client.env.json"
        const val PRIVATE_ENV_FILE_NAME = "http-client.private.env.json"
    }

    fun getAvailableEnvironments(): List<String> {
        val environments = mutableSetOf<String>()

        // Read http-client.env.json
        val envFile = getEnvFile()
        if (envFile.exists()) {
            environments.addAll(parseEnvironments(envFile))
        }

        // Read http-client.private.env.json
        val privateEnvFile = getPrivateEnvFile()
        if (privateEnvFile.exists()) {
            environments.addAll(parseEnvironments(privateEnvFile))
        }

        // If no environments found, provide a default
        if (environments.isEmpty()) {
            environments.add("dev")
        }

        return environments.sorted()
    }

    private fun parseEnvironments(file: File): Set<String> {
        return try {
            val json = JsonParser.parseString(file.readText()).asJsonObject
            json.keySet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun getEnvFile(): File {
        val projectPath = project.basePath ?: throw IllegalStateException("Project base path is null")
        return File(projectPath, ENV_FILE_NAME)
    }

    private fun getPrivateEnvFile(): File {
        val projectPath = project.basePath ?: throw IllegalStateException("Project base path is null")
        return File(projectPath, PRIVATE_ENV_FILE_NAME)
    }

    fun getDefaultEnvironment(): String {
        val environments = getAvailableEnvironments()
        return environments.firstOrNull() ?: "dev"
    }
}
