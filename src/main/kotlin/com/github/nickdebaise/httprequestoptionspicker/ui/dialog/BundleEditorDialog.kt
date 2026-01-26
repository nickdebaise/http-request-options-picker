package com.github.nickdebaise.httprequestoptionspicker.ui.dialog

import com.github.nickdebaise.httprequestoptionspicker.HttpBundleMessages
import com.github.nickdebaise.httprequestoptionspicker.model.ParameterBundle
import com.github.nickdebaise.httprequestoptionspicker.service.EnvironmentService
import com.github.nickdebaise.httprequestoptionspicker.storage.BundleStorageManager
import com.github.nickdebaise.httprequestoptionspicker.ui.components.ParameterTableModel
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.openapi.ui.ValidationInfo
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.dsl.builder.*
import com.intellij.ui.table.JBTable
import java.awt.Dimension
import javax.swing.JComponent
import javax.swing.JComboBox
import javax.swing.JTextField
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

/**
 * Dialog for creating and editing parameter bundles
 */
class BundleEditorDialog(
    private val project: Project,
    private val existingBundle: ParameterBundle? = null,
    private val prefilledVariables: Set<String> = emptySet(),
    private val httpFile: VirtualFile? = null
) : DialogWrapper(project) {

    private val environmentService = project.service<EnvironmentService>()
    private val storageManager = project.service<BundleStorageManager>()

    private var selectedEnvironment: String = ""
    private lateinit var environmentCombo: JComboBox<String>
    private lateinit var nameField: JTextField
    private lateinit var descriptionField: JTextField
    private val tableModel = ParameterTableModel()
    private val table = JBTable(tableModel)

    init {
        title = if (existingBundle == null) {
            HttpBundleMessages.message("bundle.editor.title")
        } else {
            "Edit HTTP Parameter Bundle"
        }

        // Initialize with existing bundle or prefilled variables
        if (existingBundle != null) {
            selectedEnvironment = existingBundle.environment
            tableModel.setData(existingBundle.params)
        } else if (prefilledVariables.isNotEmpty()) {
            prefilledVariables.forEach { variable ->
                tableModel.addRow(variable, "")
            }
        }

        init()
        installValidationListeners()
        validateAndUpdate()
    }

    override fun createCenterPanel(): JComponent {
        return panel {
            row {
                label(HttpBundleMessages.message("bundle.editor.environment.label"))
                    .widthGroup("labels")

                val environments = environmentService.getAvailableEnvironments(httpFile)
                val selectedIndex = if (existingBundle != null) {
                    environments.indexOf(existingBundle.environment).coerceAtLeast(0)
                } else {
                    0
                }

                comboBox(environments)
                    .bindItem(
                        { selectedEnvironment.ifEmpty { environments.getOrNull(selectedIndex) } },
                        { selectedEnvironment = it ?: "" }
                    )
                    .enabled(existingBundle == null) // Don't allow changing environment when editing
                    .focused()
                    .applyToComponent {
                        environmentCombo = this
                        if (selectedEnvironment.isEmpty() && environments.isNotEmpty()) {
                            selectedEnvironment = environments[selectedIndex]
                        }
                    }
            }

            row {
                label(HttpBundleMessages.message("bundle.editor.name.label"))
                    .widthGroup("labels")

                textField()
                    .columns(30)
                    .applyToComponent {
                        nameField = this
                        text = existingBundle?.name ?: ""
                    }
                    .enabled(existingBundle == null) // Don't allow changing name when editing
            }

            row {
                label(HttpBundleMessages.message("bundle.editor.description.label"))
                    .widthGroup("labels")

                textField()
                    .columns(30)
                    .applyToComponent {
                        descriptionField = this
                        text = existingBundle?.description ?: ""
                    }
            }

            row {
                label(HttpBundleMessages.message("bundle.editor.parameters.label"))
                    .widthGroup("labels")
                    .align(AlignY.TOP)

                cell(createParameterTablePanel())
                    .align(Align.FILL)
            }.resizableRow()

            row {
                label("")
                    .widthGroup("labels")

                button("Add Parameter") {
                    tableModel.addRow()
                }

                button("Remove Selected") {
                    val selectedRow = table.selectedRow
                    if (selectedRow >= 0) {
                        tableModel.removeRow(selectedRow)
                    }
                }
            }
        }
    }

    private fun createParameterTablePanel(): JComponent {
        table.setShowGrid(true)
        table.setPreferredScrollableViewportSize(Dimension(500, 200))
        return JBScrollPane(table)
    }

    private fun installValidationListeners() {
        val documentListener = object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = validateAndUpdate()
            override fun removeUpdate(e: DocumentEvent) = validateAndUpdate()
            override fun changedUpdate(e: DocumentEvent) = validateAndUpdate()
        }

        nameField.document.addDocumentListener(documentListener)
        descriptionField.document.addDocumentListener(documentListener)
        environmentCombo.addActionListener { validateAndUpdate() }
        tableModel.addTableModelListener { validateAndUpdate() }
    }

    private fun validateAndUpdate() {
        val errors = performValidateAll()
        setErrorInfoAll(errors)
        setOKActionEnabled(errors.isEmpty())
    }

    override fun doValidate(): ValidationInfo? {
        // Validate environment
        if (selectedEnvironment.isEmpty()) {
            return ValidationInfo(
                HttpBundleMessages.message("bundle.editor.validation.environment.required")
            )
        }

        // Validate name
        val name = nameField.text.trim()
        if (name.isEmpty()) {
            return ValidationInfo(
                HttpBundleMessages.message("bundle.editor.validation.name.required"),
                nameField
            )
        }

        // Check for duplicate name (only when creating new bundle)
        if (existingBundle == null && storageManager.bundleExists(selectedEnvironment, name)) {
            return ValidationInfo(
                HttpBundleMessages.message("bundle.editor.validation.name.duplicate"),
                nameField
            )
        }

        // Validate parameters
        val params = tableModel.toMap()
        for ((key, _) in params) {
            if (key.isBlank()) {
                return ValidationInfo(
                    HttpBundleMessages.message("bundle.editor.validation.parameter.key.empty")
                )
            }
        }

        // Check for duplicate keys
        if (tableModel.hasDuplicateKeys()) {
            val duplicates = tableModel.getDuplicateKeys()
            return ValidationInfo(
                HttpBundleMessages.message(
                    "bundle.editor.validation.parameter.key.duplicate",
                    duplicates.first()
                )
            )
        }

        return null
    }

    /**
     * Gets the created/edited bundle
     */
    fun getBundle(): ParameterBundle {
        return ParameterBundle(
            environment = selectedEnvironment,
            name = nameField.text.trim(),
            description = descriptionField.text.trim(),
            params = tableModel.toMap()
        )
    }
}
