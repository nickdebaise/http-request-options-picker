package com.github.nickdebaise.httprequestoptionspicker.integration

import com.github.nickdebaise.httprequestoptionspicker.model.ParameterBundle
import com.github.nickdebaise.httprequestoptionspicker.storage.BundleStorageManager
import com.github.nickdebaise.httprequestoptionspicker.util.HttpRequestUtil
import com.intellij.httpClient.execution.RestClientRequest
import com.intellij.httpClient.execution.common.RequestContext
import com.intellij.httpClient.execution.common.RequestConverter
import com.intellij.httpClient.execution.common.RequestExecutionSupport
import com.intellij.httpClient.execution.common.RequestHandler
import com.intellij.httpClient.execution.impl.HttpRequestConverter
import com.intellij.httpClient.execution.impl.HttpRequestRunSupport
import com.intellij.httpClient.http.request.HttpRequestVariableSubstitutor
import com.intellij.httpClient.http.request.psi.HttpRequest
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import com.intellij.psi.SmartPsiElementPointer

/**
 * Wraps the default HTTP request execution support to substitute <<VAR>> placeholders
 * from the selected bundle before execution.
 */
class BundleRequestExecutionSupport : RequestExecutionSupport<RestClientRequest> {

    private val delegate = HttpRequestRunSupport()

    override fun canProcess(requestContext: RequestContext): Boolean = delegate.canProcess(requestContext)

    override fun getRequestHandler(): RequestHandler<RestClientRequest> = delegate.getRequestHandler()

    override fun getRequestConverter(): RequestConverter<RestClientRequest> = BundleRequestConverter()

    override fun supportedMethods(project: Project?) = delegate.supportedMethods(project)

    override fun supportedMethods() = delegate.supportedMethods()

    override val needsScheme: Boolean
        get() = delegate.needsScheme

    override val supportedSchemes: List<String>
        get() = delegate.supportedSchemes
}

private class BundleRequestConverter : HttpRequestConverter() {

    private val log = logger<BundleRequestConverter>()

    override fun psiToCommonRequest(
        requestPsiPointer: SmartPsiElementPointer<HttpRequest>,
        substitutor: HttpRequestVariableSubstitutor
    ): RestClientRequest {
        val request = super.psiToCommonRequest(requestPsiPointer, substitutor)
        val httpRequest = requestPsiPointer.element ?: return request
        val psiFile = httpRequest.containingFile ?: return request

        val bundle = resolveSelectedBundle(psiFile, httpRequest.textRange.startOffset) ?: return request
        applyBundle(request, bundle)

        return request
    }

    private fun resolveSelectedBundle(psiFile: PsiFile, requestOffset: Int): ParameterBundle? {
        val project = psiFile.project
        val virtualFile = psiFile.virtualFile ?: return null
        val requests = HttpRequestUtil.findHttpRequests(psiFile)
        val requestInfo = requests.find {
            requestOffset >= it.startOffset && requestOffset <= it.endOffset
        } ?: return null

        val selectedBundleId = project.service<BundleStateManager>().getSelectedBundle(
            virtualFile.path,
            requestInfo.lineNumber
        ) ?: return null

        return project.service<BundleStorageManager>()
            .loadBundles()
            .find { it.getId() == selectedBundleId }
    }

    private fun applyBundle(request: RestClientRequest, bundle: ParameterBundle) {
        request.urlBase = substitute(request.urlBase, bundle)
        request.urlPath = substitute(request.urlPath, bundle)
        request.textToSend = substitute(request.textToSend, bundle)
        request.filesToSend = substitute(request.filesToSend, bundle)

        request.headers?.forEach { header ->
            header.setKey(substitute(header.getKey(), bundle))
            header.setValue(substitute(header.getValue(), bundle))
        }

        request.parameters?.forEach { parameter ->
            parameter.setKey(substitute(parameter.getKey(), bundle))
            parameter.setValue(substitute(parameter.getValue(), bundle))
        }

        request.formBodyPart?.forEach { part ->
            part.headers?.forEach { header ->
                header.setKey(substitute(header.getKey(), bundle))
                header.setValue(substitute(header.getValue(), bundle))
            }
        }
    }

    private fun substitute(value: String?, bundle: ParameterBundle): String? {
        if (value == null || !BundleVariableResolver.hasVariables(value)) return value
        val result = BundleVariableResolver.resolveVariables(value, bundle)
        if (result.hasUnresolvedVariables) {
            log.warn("Unresolved bundle variables during request execution: ${result.missingVariables}")
        }
        return result.resolvedText
    }
}
