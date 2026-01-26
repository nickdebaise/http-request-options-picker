package com.github.nickdebaise.httprequestoptionspicker.ui

import com.github.nickdebaise.httprequestoptionspicker.integration.BundleStateManager
import com.github.nickdebaise.httprequestoptionspicker.integration.BundleVariableResolver
import com.github.nickdebaise.httprequestoptionspicker.model.ParameterBundle
import com.github.nickdebaise.httprequestoptionspicker.storage.BundleStorageManager
import com.github.nickdebaise.httprequestoptionspicker.ui.dialog.BundleEditorDialog
import com.github.nickdebaise.httprequestoptionspicker.util.HttpRequestUtil
import com.intellij.codeInsight.hints.*
import com.intellij.codeInsight.hints.presentation.InlayPresentation
import com.intellij.codeInsight.hints.presentation.MouseButton
import com.intellij.codeInsight.hints.presentation.PresentationFactory
import com.intellij.codeInsight.hints.presentation.SequencePresentation
import com.intellij.lang.Language
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.logger
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.impl.EditorImpl
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.PopupStep
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.PsiManager
import java.awt.event.MouseEvent
import javax.swing.JComponent

@Suppress("UnstableApiUsage")
class BundleInlayHintsProvider : InlayHintsProvider<NoSettings> {

    private val log = logger<BundleInlayHintsProvider>()

    override val key: SettingsKey<NoSettings> = SettingsKey("http.bundle.hints")

    override val name: String = "HTTP Bundle Parameters"

    override val previewText: String = "GET https://{{server}}/users/<<USER_ID>>"

    override val group: InlayGroup = InlayGroup.OTHER_GROUP

    override fun createSettings(): NoSettings = NoSettings()

    override fun createConfigurable(settings: NoSettings): ImmediateConfigurable {
        return object : ImmediateConfigurable {
            override fun createComponent(listener: ChangeListener): javax.swing.JComponent {
                return javax.swing.JPanel() // No settings UI needed
            }
        }
    }

    override fun isLanguageSupported(language: Language): Boolean {
        // Support any language for now - we'll filter by file extension in getCollectorFor
        return true
    }

    override fun getCollectorFor(
        file: PsiFile,
        editor: Editor,
        settings: NoSettings,
        sink: InlayHintsSink
    ): InlayHintsCollector? {
        // Only provide hints for .http files
        if (!HttpRequestUtil.isHttpRequestFile(file)) {
            return null
        }

        return BundleInlayCollector(editor)
    }

    private class BundleInlayCollector(private val editor: Editor) : FactoryInlayHintsCollector(editor) {

        private val log = logger<BundleInlayCollector>()

        override fun collect(element: PsiElement, editor: Editor, sink: InlayHintsSink): Boolean {
            // Process only the PsiFile root once.
            if (element !is PsiFile) return true

            val file = element
            val project = file.project

            val storageManager = project.service<BundleStorageManager>()
            val stateManager = project.service<BundleStateManager>()

            // Find all HTTP requests with variables
            val requests = HttpRequestUtil.findHttpRequests(file)

            for (request in requests) {
                if (request.variables.isEmpty()) {
                    continue
                }

                // Get all available bundles
                val allBundles = storageManager.loadBundles()

                // Filter to compatible bundles
                val compatibleBundles = allBundles.filter { bundle ->
                    request.variables.all { variable -> bundle.params.containsKey(variable) }
                }

                // Get currently selected bundle
                val selectedBundleId = stateManager.getSelectedBundle(
                    file.virtualFile.path,
                    request.lineNumber
                )

                val selectedBundle = allBundles.find { it.getId() == selectedBundleId }

                // Get the request text for resolving
                val requestText = file.text.substring(request.startOffset, request.endOffset)

                // Create the inlay presentation
                val presentation = createBundlePresentation(
                    project,
                    editor,
                    file,
                    request,
                    requestText,
                    selectedBundle,
                    allBundles,
                    compatibleBundles,
                    stateManager
                )

                val document = editor.document
                val lineIndex = if (document.lineCount > 0) {
                    request.lineNumber.coerceIn(0, document.lineCount - 1)
                } else {
                    0
                }
                val lineStartOffset = document.getLineStartOffset(lineIndex)

                // Add the inlay hint as a block element above the request line
                sink.addBlockElement(
                    offset = lineStartOffset,
                    relatesToPrecedingText = false,
                    showAbove = true,
                    priority = 0,
                    presentation = presentation
                )
            }

            return true
        }

        private fun createBundlePresentation(
            project: Project,
            editor: Editor,
            file: PsiFile,
            request: HttpRequestUtil.HttpRequest,
            requestText: String,
            selectedBundle: ParameterBundle?,
            allBundles: List<ParameterBundle>,
            compatibleBundles: List<ParameterBundle>,
            stateManager: BundleStateManager
        ): InlayPresentation {
            val factory = factory

            val basePresentation = if (selectedBundle != null) {
                // Resolve the request text to show the actual URL that will be sent
                val resolvedResult = BundleVariableResolver.resolveVariables(requestText, selectedBundle)
                val requestLine = resolvedResult.resolvedText.lines().firstOrNull() ?: ""

                // Extract just the URL part (after the HTTP method)
                val urlPart = requestLine.substringAfter(" ").trim()

                // Show selected bundle with resolved URL
                val paramPreview = selectedBundle.params.entries.take(2).joinToString(", ") { (k, v) -> "$k: $v" }
                val moreIndicator = if (selectedBundle.params.size > 2) "..." else ""

                val bundleText = factory.smallText("📦 ${selectedBundle.environment} / ${selectedBundle.name} | $paramPreview$moreIndicator  ")
                val editButton = factory.smallText("[Edit]")
                val changeButton = factory.smallText("[Change]")
                val spacer = factory.smallText(" ")

                // Add resolved URL display with arrow indicator
                val resolvedUrlText = factory.smallText("  → $urlPart")

                val clickableEditButton = factory.onClick(editButton, MouseButton.Left) { _, _ ->
                    openBundleEditor(
                        project,
                        editor,
                        file,
                        request,
                        selectedBundle,
                        stateManager,
                        updateSelection = true
                    )
                }

                val clickableChangeButton = factory.onClick(changeButton, MouseButton.Left) { _, _ ->
                    showBundleSelectionPopup(
                        project,
                        editor,
                        file,
                        request,
                        allBundles,
                        compatibleBundles,
                        stateManager
                    )
                }

                SequencePresentation(listOf(bundleText, clickableEditButton, spacer, clickableChangeButton, resolvedUrlText))
            } else {
                // Show warning with "Select Bundle" button
                val text = factory.smallText("⚠ Variables: ${request.variables.joinToString(", ")}  ")
                val button = factory.smallText("[Select Bundle]")

                val clickableButton = factory.onClick(button, MouseButton.Left) { event, _ ->
                    showBundleSelectionPopup(
                        project,
                        editor,
                        file,
                        request,
                        allBundles,
                        compatibleBundles,
                        stateManager
                    )
                }

                SequencePresentation(listOf(text, clickableButton))
            }

            // Add vertical padding (space above and below)
            return factory.container(
                basePresentation,
                padding = InlayPresentationFactory.Padding(top = 3, bottom = 3, left = 0, right = 0)
            )
        }

        private fun showBundleSelectionPopup(
            project: Project,
            editor: Editor,
            file: PsiFile,
            request: HttpRequestUtil.HttpRequest,
            allBundles: List<ParameterBundle>,
            compatibleBundles: List<ParameterBundle>,
            stateManager: BundleStateManager
        ) {
            val options = mutableListOf<String>()
            options.add("➕ Create New Bundle...")
            if (allBundles.isNotEmpty()) {
                options.add("✏️ Edit Existing Bundle...")
            }

            if (compatibleBundles.isNotEmpty()) {
                options.add("---") // Separator
                compatibleBundles.forEach { bundle ->
                    val preview = bundle.params.entries.take(2).joinToString(", ") { "${it.key}: ${it.value}" }
                    options.add("${bundle.environment} / ${bundle.name} | $preview")
                }
            }

            val popup = JBPopupFactory.getInstance().createListPopup(
                object : BaseListPopupStep<String>("Select Parameter Bundle", options) {
                    override fun onChosen(selectedValue: String, finalChoice: Boolean): PopupStep<*>? {
                        if (selectedValue == "➕ Create New Bundle...") {
                            // Open bundle creation dialog
                            ApplicationManager.getApplication().invokeLater {
                                val dialog = BundleEditorDialog(
                                    project,
                                    existingBundle = null,
                                    prefilledVariables = request.variables,
                                    httpFile = file.virtualFile
                                )
                                if (dialog.showAndGet()) {
                                    val newBundle = dialog.getBundle()
                                    project.service<BundleStorageManager>().addBundle(newBundle)

                                    // Select the new bundle
                                    stateManager.setSelectedBundle(
                                        file.virtualFile.path,
                                        request.lineNumber,
                                        newBundle.getId()
                                    )

                                    // Refresh inlays
                                    refreshInlays(project, editor)
                                }
                            }
                        } else if (selectedValue == "✏️ Edit Existing Bundle...") {
                            showBundleEditPopup(project, editor, file, request, allBundles, stateManager)
                        } else if (selectedValue != "---") {
                            // Select existing bundle
                            val selectedBundle = compatibleBundles.find { bundle ->
                                selectedValue.startsWith("${bundle.environment} / ${bundle.name}")
                            }
                            if (selectedBundle != null) {
                                stateManager.setSelectedBundle(
                                    file.virtualFile.path,
                                    request.lineNumber,
                                    selectedBundle.getId()
                                )

                                // Refresh inlays
                                refreshInlays(project, editor)
                            }
                        }
                        return FINAL_CHOICE
                    }

                    override fun isSelectable(value: String): Boolean {
                        return value != "---"
                    }
                }
            )

            popup.showInBestPositionFor(editor)
        }

        private fun showBundleEditPopup(
            project: Project,
            editor: Editor,
            file: PsiFile,
            request: HttpRequestUtil.HttpRequest,
            allBundles: List<ParameterBundle>,
            stateManager: BundleStateManager
        ) {
            if (allBundles.isEmpty()) {
                return
            }

            val popup = JBPopupFactory.getInstance().createListPopup(
                object : BaseListPopupStep<ParameterBundle>("Edit Parameter Bundle", allBundles) {
                    override fun getTextFor(value: ParameterBundle): String {
                        return "${value.environment} / ${value.name}"
                    }

                    override fun onChosen(selectedValue: ParameterBundle, finalChoice: Boolean): PopupStep<*>? {
                        openBundleEditor(
                            project,
                            editor,
                            file,
                            request,
                            selectedValue,
                            stateManager,
                            updateSelection = false
                        )
                        return FINAL_CHOICE
                    }
                }
            )

            popup.showInBestPositionFor(editor)
        }

        private fun openBundleEditor(
            project: Project,
            editor: Editor,
            file: PsiFile,
            request: HttpRequestUtil.HttpRequest,
            bundle: ParameterBundle,
            stateManager: BundleStateManager,
            updateSelection: Boolean
        ) {
            ApplicationManager.getApplication().invokeLater {
                val dialog = BundleEditorDialog(
                    project,
                    existingBundle = bundle,
                    httpFile = file.virtualFile
                )
                if (dialog.showAndGet()) {
                    val updatedBundle = dialog.getBundle()
                    project.service<BundleStorageManager>()
                        .updateBundle(bundle.getId(), updatedBundle)

                    if (updateSelection) {
                        stateManager.setSelectedBundle(
                            file.virtualFile.path,
                            request.lineNumber,
                            updatedBundle.getId()
                        )
                    }

                    refreshInlays(project, editor)
                }
            }
        }

        private fun refreshInlays(project: Project, editor: Editor) {
            ApplicationManager.getApplication().invokeLater {
                // Trigger inlay hints refresh
                if (editor is EditorImpl) {
                    editor.inlayModel.getInlineElementsInRange(0, editor.document.textLength).forEach {
                        it.dispose()
                    }
                }
                // Force PSI cache refresh to trigger hints recomputation
                PsiManager.getInstance(project).dropPsiCaches()
            }
        }
    }
}
