package com.github.nickdebaise.httprequestoptionspicker.storage

import com.github.nickdebaise.httprequestoptionspicker.model.BundleStorage
import com.github.nickdebaise.httprequestoptionspicker.model.ParameterBundle
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import java.io.File
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

@Service(Service.Level.PROJECT)
class BundleStorageManager(private val project: Project) {
    private val lock = ReentrantReadWriteLock()
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private var cachedBundles: List<ParameterBundle>? = null

    companion object {
        const val STORAGE_FILE_NAME = ".http-params.json"
    }

    private fun getStorageFile(): File {
        val projectPath = project.basePath ?: throw IllegalStateException("Project base path is null")
        return File(projectPath, STORAGE_FILE_NAME)
    }

    fun loadBundles(): List<ParameterBundle> = lock.read {
        cachedBundles?.let { return it }

        val file = getStorageFile()
        if (!file.exists()) {
            return emptyList()
        }

        try {
            val storage = gson.fromJson(file.readText(), BundleStorage::class.java)
            cachedBundles = storage.bundles
            storage.bundles
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun saveBundles(bundles: List<ParameterBundle>) = lock.write {
        val file = getStorageFile()
        val storage = BundleStorage(bundles)
        file.writeText(gson.toJson(storage))
        cachedBundles = bundles
    }

    fun addBundle(bundle: ParameterBundle) {
        val bundles = loadBundles().toMutableList()
        bundles.add(bundle)
        saveBundles(bundles)
    }

    fun updateBundle(oldId: String, newBundle: ParameterBundle) {
        val bundles = loadBundles().toMutableList()
        val index = bundles.indexOfFirst { it.getId() == oldId }
        if (index >= 0) {
            bundles[index] = newBundle
            saveBundles(bundles)
        }
    }

    fun deleteBundle(bundleId: String) {
        val bundles = loadBundles().toMutableList()
        bundles.removeIf { it.getId() == bundleId }
        saveBundles(bundles)
    }

    fun invalidateCache() = lock.write {
        cachedBundles = null
    }

    fun bundleExists(environment: String, name: String): Boolean {
        return loadBundles().any { it.environment == environment && it.name == name }
    }
}
