package com.github.nickdebaise.httprequestoptionspicker.util

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import java.util.regex.Pattern

/**
 * Utility class for working with HTTP request files
 */
object HttpRequestUtil {

    private val HTTP_METHOD_PATTERN = Pattern.compile("^(GET|POST|PUT|DELETE|PATCH|HEAD|OPTIONS|TRACE|CONNECT)\\s+", Pattern.MULTILINE)
    private val VARIABLE_PATTERN = Pattern.compile("<<([A-Z_][A-Z0-9_]*)>>")

    /**
     * Represents an HTTP request location in a file
     */
    data class HttpRequest(
        val startOffset: Int,
        val endOffset: Int,
        val lineNumber: Int,
        val method: String,
        val variables: Set<String>
    )

    /**
     * Finds all HTTP requests in a PSI file
     */
    fun findHttpRequests(psiFile: PsiFile): List<HttpRequest> {
        val text = psiFile.text
        val requests = mutableListOf<HttpRequest>()
        val lines = text.lines()

        var currentLineNumber = 0
        var currentOffset = 0

        for (line in lines) {
            val matcher = HTTP_METHOD_PATTERN.matcher(line)
            if (matcher.find()) {
                // Found an HTTP method at the start of the line
                val method = matcher.group(1)
                val startOffset = currentOffset

                // Find the end of this request (next request or end of file)
                val endOffset = findRequestEnd(text, currentOffset)

                // Extract variables in this request
                val requestText = text.substring(startOffset, endOffset)
                val variables = extractVariables(requestText)

                requests.add(
                    HttpRequest(
                        startOffset = startOffset,
                        endOffset = endOffset,
                        lineNumber = currentLineNumber,
                        method = method,
                        variables = variables
                    )
                )
            }

            currentOffset += line.length + 1 // +1 for newline
            currentLineNumber++
        }

        return requests
    }

    /**
     * Finds the end offset of a request starting at startOffset
     */
    private fun findRequestEnd(text: String, startOffset: Int): Int {
        val remainingText = text.substring(startOffset)

        // Find the next ### separator or next HTTP method
        val separatorIndex = remainingText.indexOf("\n###")
        val nextMethodMatcher = HTTP_METHOD_PATTERN.matcher(remainingText.substring(1))
        val nextMethodIndex = if (nextMethodMatcher.find()) {
            nextMethodMatcher.start() + 1
        } else {
            -1
        }

        return when {
            separatorIndex >= 0 && (nextMethodIndex < 0 || separatorIndex < nextMethodIndex) -> {
                startOffset + separatorIndex
            }
            nextMethodIndex >= 0 -> {
                startOffset + nextMethodIndex
            }
            else -> text.length
        }
    }

    /**
     * Extracts all <<VAR>> variables from text
     */
    private fun extractVariables(text: String): Set<String> {
        val variables = mutableSetOf<String>()
        val matcher = VARIABLE_PATTERN.matcher(text)

        while (matcher.find()) {
            variables.add(matcher.group(1))
        }

        return variables
    }

    /**
     * Checks if a file is an HTTP request file
     */
    fun isHttpRequestFile(psiFile: PsiFile): Boolean {
        return psiFile.name.endsWith(".http") || psiFile.name.endsWith(".rest")
    }

    /**
     * Gets the line number for a given offset in text
     */
    fun getLineNumber(text: String, offset: Int): Int {
        return text.substring(0, offset.coerceAtMost(text.length)).count { it == '\n' }
    }
}
