package com.github.nickdebaise.httprequestoptionspicker.model

data class ParameterBundle(
    val environment: String,
    val name: String,
    val description: String,
    val params: Map<String, String>
) {
    fun getId(): String = "$environment:$name"
}

data class BundleStorage(
    val bundles: List<ParameterBundle> = emptyList()
)
