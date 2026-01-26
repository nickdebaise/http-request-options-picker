package com.github.nickdebaise.httprequestoptionspicker.integration

import com.github.nickdebaise.httprequestoptionspicker.storage.BundleStorageManager
import com.github.nickdebaise.httprequestoptionspicker.util.HttpRequestUtil
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile

/**
 * Intercepts HTTP request execution to resolve bundle variables
 */
object HttpRequestExecutionInterceptor {

    private val log = logger<HttpRequestExecutionInterceptor>()

    /**
     * Processes an HTTP request before execution, substituting variables from selected bundle
     *
     * @param project The current project
     * @param psiFile The HTTP request file
     * @param editor The editor containing the request
     * @param requestOffset The offset of the request in the file
     * @return The processed request text with variables resolved, or null if no processing needed
     */
    fun processRequest(
        project: Project,
        psiFile: PsiFile,
        editor: Editor?,
        requestOffset: Int
    ): String? {
        try {
            // Find the HTTP request at the given offset
            val requests = HttpRequestUtil.findHttpRequests(psiFile)
            val request = requests.find {
                requestOffset >= it.startOffset && requestOffset <= it.endOffset
            } ?: return null

            if (request.variables.isEmpty()) {
                // No variables to resolve
                return null
            }

            // Get the selected bundle for this request
            val stateManager = project.service<BundleStateManager>()
            val selectedBundleId = stateManager.getSelectedBundle(
                psiFile.virtualFile.path,
                request.lineNumber
            ) ?: return null

            // Load the bundle
            val storageManager = project.service<BundleStorageManager>()
            val bundle = storageManager.loadBundles().find {
                it.getId() == selectedBundleId
            } ?: return null

            // Get the request text
            val requestText = psiFile.text.substring(request.startOffset, request.endOffset)

            // Resolve variables
            val result = BundleVariableResolver.resolveVariables(requestText, bundle)

            if (result.hasUnresolvedVariables) {
                log.warn("Request has unresolved variables: ${result.missingVariables}")
            }

            return result.resolvedText
        } catch (e: Exception) {
            log.error("Error processing HTTP request", e)
            return null
        }
    }

    /**
     * Gets the currently selected bundle for a request at the given offset
     */
    fun getSelectedBundle(
        project: Project,
        psiFile: PsiFile,
        requestOffset: Int
    ): String? {
        val requests = HttpRequestUtil.findHttpRequests(psiFile)
        val request = requests.find {
            requestOffset >= it.startOffset && requestOffset <= it.endOffset
        } ?: return null

        val stateManager = project.service<BundleStateManager>()
        return stateManager.getSelectedBundle(
            psiFile.virtualFile.path,
            request.lineNumber
        )
    }
}
