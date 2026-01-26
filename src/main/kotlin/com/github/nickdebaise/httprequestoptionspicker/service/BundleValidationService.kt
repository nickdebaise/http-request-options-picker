package com.github.nickdebaise.httprequestoptionspicker.service

import com.github.nickdebaise.httprequestoptionspicker.model.ParameterBundle
import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project

@Service(Service.Level.PROJECT)
class BundleValidationService(private val project: Project) {

    fun validateBundle(bundle: ParameterBundle, requiredVariables: Set<String>): ValidationResult {
        val missing = requiredVariables - bundle.params.keys
        val isValid = missing.isEmpty()
        return ValidationResult(isValid, missing)
    }

    fun findMissingVariables(bundle: ParameterBundle, requiredVariables: Set<String>): Set<String> {
        return requiredVariables - bundle.params.keys
    }

    data class ValidationResult(
        val isValid: Boolean,
        val missingVariables: Set<String>
    )
}
