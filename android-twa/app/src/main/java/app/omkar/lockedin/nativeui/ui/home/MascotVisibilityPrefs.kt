package app.omkar.lockedin.nativeui.ui.home

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import androidx.core.content.edit

/** Persisted visibility of the global mascot overlay. */
object MascotVisibilityPrefs {
    private const val PREFS_NAME = "lockedin_companion_prefs"
    private const val KEY_VISIBLE = "mascot_visible"
    private val _visibleFlow = MutableStateFlow<Boolean?>(null)
    val visibleFlow: StateFlow<Boolean?> = _visibleFlow.asStateFlow()

    fun isVisible(context: Context): Boolean {
        _visibleFlow.value?.let { return it }
        val value = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_VISIBLE, true)
        _visibleFlow.value = value
        return value
    }

    fun setVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_VISIBLE, visible) }
        _visibleFlow.value = visible
    }
}
