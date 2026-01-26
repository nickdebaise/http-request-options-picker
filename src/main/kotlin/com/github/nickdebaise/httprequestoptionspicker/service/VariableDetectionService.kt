package com.github.nickdebaise.httprequestoptionspicker.service

import com.intellij.openapi.components.Service
import com.intellij.openapi.project.Project
import com.intellij.psi.PsiFile
import java.util.regex.Pattern

@Service(Service.Level.PROJECT)
class VariableDetectionService(private val project: Project) {

    companion object {
        private val VARIABLE_PATTERN = Pattern.compile("<<([A-Z_][A-Z0-9_]*)>>")
    }

    fun detectVariables(psiFile: PsiFile): Set<String> {
        val text = psiFile.text
        val variables = mutableSetOf<String>()
        val matcher = VARIABLE_PATTERN.matcher(text)

        while (matcher.find()) {
            variables.add(matcher.group(1))
        }

        return variables
    }

    fun detectVariablesInText(text: String): Set<String> {
        val variables = mutableSetOf<String>()
        val matcher = VARIABLE_PATTERN.matcher(text)

        while (matcher.find()) {
            variables.add(matcher.group(1))
        }

        return variables
    }
}
