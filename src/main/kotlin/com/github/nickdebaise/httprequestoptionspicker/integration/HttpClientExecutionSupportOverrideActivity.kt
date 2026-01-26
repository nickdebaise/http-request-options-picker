package com.github.nickdebaise.httprequestoptionspicker.integration

import com.intellij.httpClient.execution.common.RequestExecutionSupport
import com.intellij.httpClient.execution.impl.HttpRequestRunSupport
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.StartupActivity
import com.intellij.openapi.util.IntellijInternalApi
import kotlin.OptIn

/**
 * Removes the default HttpRequestRunSupport so our bundle-aware support is the only HTTP executor.
 */
class HttpClientExecutionSupportOverrideActivity : StartupActivity.DumbAware {

    private val log = logger<HttpClientExecutionSupportOverrideActivity>()

    @OptIn(IntellijInternalApi::class)
    override fun runActivity(project: Project) {
        val ep = RequestExecutionSupport.All.EP_NAME.point
        val before = ep.extensionList.count { it is HttpRequestRunSupport }
        ep.unregisterExtension(HttpRequestRunSupport::class.java)
        val after = ep.extensionList.count { it is HttpRequestRunSupport }
        if (before > 0 && after == 0) {
            log.info("Replaced default HttpRequestRunSupport with bundle-aware execution support")
        }
    }
}
