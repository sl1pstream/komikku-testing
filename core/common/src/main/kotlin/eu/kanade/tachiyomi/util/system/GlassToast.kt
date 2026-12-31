package eu.kanade.tachiyomi.util.system

import android.widget.Toast
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Dispatcher for glass-themed toasts.
 *
 * When [enabled] is true, [Context.toast] routes toast requests through [show]
 * instead of creating a system toast.
 */
object GlassToast {
    var enabled = false

    private val _flow = MutableSharedFlow<Pair<String, Int>>(extraBufferCapacity = 1)
    val flow: SharedFlow<Pair<String, Int>> = _flow.asSharedFlow()

    fun show(text: String?, duration: Int) {
        if (text == null) return
        val d = if (duration == Toast.LENGTH_LONG) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        try {
            _flow.tryEmit(text to d)
        } catch (e: Exception) {
        }
    }
}
