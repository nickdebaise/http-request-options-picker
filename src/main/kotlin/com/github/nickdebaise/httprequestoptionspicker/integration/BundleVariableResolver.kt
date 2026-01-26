package com.github.nickdebaise.httprequestoptionspicker.integration

import com.github.nickdebaise.httprequestoptionspicker.model.ParameterBundle
import com.intellij.openapi.diagnostic.logger
import java.util.regex.Pattern

/**
 * Resolves <<VAR>> variables in HTTP request text with bundle values
 */
object BundleVariableResolver {

    private val log = logger<BundleVariableResolver>()
    private val VARIABLE_PATTERN = Pattern.compile("<<([A-Z_][A-Z0-9_]*)>>")

    /**
     * Substitutes all <<VAR>> variables in the request text with values from the bundle
     *
     * @param requestText The HTTP request text containing <<VAR>> variables
     * @param bundle The parameter bundle containing variable values
     * @return The request text with variables substituted
     */
    fun resolveVariables(requestText: String, bundle: ParameterBundle): ResolveResult {
        val missingVariables = mutableSetOf<String>()
        val resolvedVariables = mutableMapOf<String, String>()

        val result = StringBuilder()
        val matcher = VARIABLE_PATTERN.matcher(requestText)
        var lastEnd = 0

        while (matcher.find()) {
            val variableName = matcher.group(1)
            val value = bundle.params[variableName]

            // Append text before the variable
            result.append(requestText.substring(lastEnd, matcher.start()))

            if (value != null) {
                // Replace variable with its value
                result.append(value)
                resolvedVariables[variableName] = value
            } else {
                // Variable not found in bundle, keep it as is
                result.append(matcher.group(0))
                missingVariables.add(variableName)
                log.warn("Variable '$variableName' not found in bundle '${bundle.getId()}'")
            }

            lastEnd = matcher.end()
        }

        // Append remaining text
        result.append(requestText.substring(lastEnd))

        return ResolveResult(
            resolvedText = result.toString(),
            resolvedVariables = resolvedVariables,
            missingVariables = missingVariables
        )
    }

    /**
     * Checks if request text contains any <<VAR>> variables
     */
    fun hasVariables(requestText: String): Boolean {
        return VARIABLE_PATTERN.matcher(requestText).find()
    }

    /**
     * Extracts all variable names from request text
     */
    fun extractVariableNames(requestText: String): Set<String> {
        val variables = mutableSetOf<String>()
        val matcher = VARIABLE_PATTERN.matcher(requestText)

        while (matcher.find()) {
            variables.add(matcher.group(1))
        }

        return variables
    }

    /**
     * Result of variable resolution
     */
    data class ResolveResult(
        val resolvedText: String,
        val resolvedVariables: Map<String, String>,
        val missingVariables: Set<String>
    ) {
        val hasUnresolvedVariables: Boolean
            get() = missingVariables.isNotEmpty()

        val isFullyResolved: Boolean
            get() = missingVariables.isEmpty()
    }
}
