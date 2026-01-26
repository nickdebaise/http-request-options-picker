package com.github.nickdebaise.httprequestoptionspicker.integration

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage

@Service(Service.Level.PROJECT)
@State(
    name = "BundleStateManager",
    storages = [Storage("httpBundleState.xml")]
)
class BundleStateManager : PersistentStateComponent<BundleStateManager.State> {

    private var state = State()

    data class State(
        var selectedBundles: MutableMap<String, String> = mutableMapOf()
    )

    override fun getState(): State = state

    override fun loadState(state: State) {
        this.state = state
    }

    fun setSelectedBundle(filePath: String, lineNumber: Int, bundleId: String) {
        val key = "$filePath:$lineNumber"
        state.selectedBundles[key] = bundleId
    }

    fun getSelectedBundle(filePath: String, lineNumber: Int): String? {
        val key = "$filePath:$lineNumber"
        return state.selectedBundles[key]
    }

    fun clearSelection(filePath: String, lineNumber: Int) {
        val key = "$filePath:$lineNumber"
        state.selectedBundles.remove(key)
    }
}
