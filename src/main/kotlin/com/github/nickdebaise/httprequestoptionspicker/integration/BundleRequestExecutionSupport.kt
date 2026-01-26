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
import com.intellij.httpClient.http.request.HttpRequestVariableSubstitutionKey
import com.intellij.httpClient.http.request.HttpRequestVariableSubstitutor
import com.intellij.httpClient.http.request.psi.HttpRequest
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.Logger
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Condition
import com.intellij.psi.PsiElement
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
        val httpRequest = requestPsiPointer.element ?: return super.psiToCommonRequest(requestPsiPointer, substitutor)
        val psiFile = httpRequest.containingFile ?: return super.psiToCommonRequest(requestPsiPointer, substitutor)

        val bundle = resolveSelectedBundle(psiFile, httpRequest.textRange.startOffset)

        // If we have a bundle, wrap the substitutor to resolve <<VAR>> patterns
        val enhancedSubstitutor = if (bundle != null) {
            BundleAwareSubstitutor(substitutor, bundle, log)
        } else {
            substitutor
        }

        val request = super.psiToCommonRequest(requestPsiPointer, enhancedSubstitutor)

        // Also apply direct request modification as a fallback
        if (bundle != null) {
            applyBundleToRequest(request, bundle)
        }

        return request
    }

    private fun applyBundleToRequest(request: RestClientRequest, bundle: ParameterBundle) {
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
            log.warn("Unresolved bundle variables during request modification: ${result.missingVariables}")
        }
        return result.resolvedText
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

}

/**
 * Wraps IntelliJ's HttpRequestVariableSubstitutor to handle <<VAR>> patterns from bundles.
 * This ensures that substituted values appear correctly in both the executed request
 * and the HTTP Client service window display.
 */
private class BundleAwareSubstitutor(
    private val delegate: HttpRequestVariableSubstitutor,
    private val bundle: ParameterBundle,
    private val log: Logger
) : HttpRequestVariableSubstitutor by delegate {

    override fun getVariableValue(
        variableName: String?,
        defaultValue: String?,
        project: Project,
        key: HttpRequestVariableSubstitutionKey?
    ): String? {
        // First try the delegate (IntelliJ's standard variables)
        val delegateValue = delegate.getVariableValue(variableName, defaultValue, project, key)

        // If the delegate returned a value with <<VAR>> patterns, resolve them from the bundle
        if (delegateValue != null && BundleVariableResolver.hasVariables(delegateValue)) {
            val result = BundleVariableResolver.resolveVariables(delegateValue, bundle)
            if (result.hasUnresolvedVariables) {
                log.warn("Unresolved bundle variables in ${variableName}: ${result.missingVariables}")
            }
            return result.resolvedText
        }

        return delegateValue
    }

    override fun getValue(element: PsiElement): String {
        // First apply the delegate's substitution
        val delegateResult = delegate.getValue(element)

        // Then resolve any remaining <<VAR>> patterns from our bundle
        if (BundleVariableResolver.hasVariables(delegateResult)) {
            val result = BundleVariableResolver.resolveVariables(delegateResult, bundle)
            if (result.hasUnresolvedVariables) {
                log.warn("Unresolved bundle variables: ${result.missingVariables}")
            }
            return result.resolvedText
        }

        return delegateResult
    }

    override fun getValue(element: PsiElement, condition: Condition<in PsiElement>): String {
        // First apply the delegate's substitution
        val delegateResult = delegate.getValue(element, condition)

        // Then resolve any remaining <<VAR>> patterns from our bundle
        if (BundleVariableResolver.hasVariables(delegateResult)) {
            val result = BundleVariableResolver.resolveVariables(delegateResult, bundle)
            if (result.hasUnresolvedVariables) {
                log.warn("Unresolved bundle variables: ${result.missingVariables}")
            }
            return result.resolvedText
        }

        return delegateResult
    }
}
