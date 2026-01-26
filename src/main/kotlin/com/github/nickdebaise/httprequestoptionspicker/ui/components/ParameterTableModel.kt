package com.github.nickdebaise.httprequestoptionspicker.ui.components

import javax.swing.table.AbstractTableModel

/**
 * Table model for editing parameter key-value pairs
 */
class ParameterTableModel(initialParams: Map<String, String> = emptyMap()) : AbstractTableModel() {

    private val data: MutableList<ParameterRow> = initialParams.map {
        ParameterRow(it.key, it.value)
    }.toMutableList()

    override fun getRowCount(): Int = data.size

    override fun getColumnCount(): Int = 2

    override fun getColumnName(column: Int): String {
        return when (column) {
            0 -> "Key"
            1 -> "Value"
            else -> ""
        }
    }

    override fun getValueAt(rowIndex: Int, columnIndex: Int): Any {
        val row = data[rowIndex]
        return when (columnIndex) {
            0 -> row.key
            1 -> row.value
            else -> ""
        }
    }

    override fun setValueAt(value: Any?, rowIndex: Int, columnIndex: Int) {
        if (value == null) return

        val row = data[rowIndex]
        when (columnIndex) {
            0 -> row.key = value.toString()
            1 -> row.value = value.toString()
        }
        fireTableCellUpdated(rowIndex, columnIndex)
    }

    override fun isCellEditable(rowIndex: Int, columnIndex: Int): Boolean = true

    /**
     * Adds a new empty row
     */
    fun addRow() {
        data.add(ParameterRow("", ""))
        fireTableRowsInserted(data.size - 1, data.size - 1)
    }

    /**
     * Adds a row with specific key and value
     */
    fun addRow(key: String, value: String = "") {
        data.add(ParameterRow(key, value))
        fireTableRowsInserted(data.size - 1, data.size - 1)
    }

    /**
     * Removes a row at the specified index
     */
    fun removeRow(rowIndex: Int) {
        if (rowIndex >= 0 && rowIndex < data.size) {
            data.removeAt(rowIndex)
            fireTableRowsDeleted(rowIndex, rowIndex)
        }
    }

    /**
     * Removes all rows
     */
    fun clearAll() {
        val size = data.size
        if (size > 0) {
            data.clear()
            fireTableRowsDeleted(0, size - 1)
        }
    }

    /**
     * Sets the table data from a map
     */
    fun setData(params: Map<String, String>) {
        clearAll()
        params.forEach { (key, value) ->
            data.add(ParameterRow(key, value))
        }
        if (data.isNotEmpty()) {
            fireTableRowsInserted(0, data.size - 1)
        }
    }

    /**
     * Exports the table data as a map
     */
    fun toMap(): Map<String, String> {
        return data
            .filter { it.key.isNotBlank() } // Filter out empty keys
            .associate { it.key to it.value }
    }

    /**
     * Gets all keys in the table
     */
    fun getKeys(): List<String> {
        return data.map { it.key }
    }

    /**
     * Checks if a key exists (case-sensitive)
     */
    fun hasKey(key: String): Boolean {
        return data.any { it.key == key }
    }

    /**
     * Checks if there are any duplicate keys
     */
    fun hasDuplicateKeys(): Boolean {
        val keys = data.map { it.key }.filter { it.isNotBlank() }
        return keys.size != keys.distinct().size
    }

    /**
     * Gets the list of duplicate keys
     */
    fun getDuplicateKeys(): Set<String> {
        val keys = data.map { it.key }.filter { it.isNotBlank() }
        return keys.groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    }

    private data class ParameterRow(
        var key: String,
        var value: String
    )
}
