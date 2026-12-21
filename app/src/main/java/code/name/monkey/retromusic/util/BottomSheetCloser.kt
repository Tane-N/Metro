package code.name.monkey.retromusic.util

import android.view.View
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_COLLAPSED
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN
import com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_SETTLING

/**
 * Tells whether a bottom sheet should be closed by a back press. [BottomSheetBehavior] reports
 * [STATE_SETTLING] both when opening and when closing, so the direction is tracked here to let
 * back presses through to whatever is beneath a sheet that is already on its way out.
 */
class BottomSheetCloser(
    private val behavior: BottomSheetBehavior<*>,
    private val onOpenChanged: () -> Unit = {},
) : BottomSheetCallback() {

    private var isClosing = false
    private var lastTop = 0

    private val isClosed: Boolean
        get() = behavior.state == STATE_COLLAPSED || behavior.state == STATE_HIDDEN

    /** True unless the sheet is closed or closing. */
    val isOpen: Boolean
        get() = !isClosing && !isClosed

    init {
        behavior.addBottomSheetCallback(this)
    }

    fun close() {
        // A sheet that is already closed reports no state change that would reset this
        if (!isClosed) isClosing = true
        behavior.state = STATE_COLLAPSED
        onOpenChanged()
    }

    fun release() = behavior.removeBottomSheetCallback(this)

    override fun onSlide(bottomSheet: View, slideOffset: Float) {
        // Compare positions, as slideOffset also changes when the peek height does
        val top = bottomSheet.top
        if (behavior.state == STATE_SETTLING && top != lastTop) {
            val closing = top > lastTop
            if (closing != isClosing) {
                isClosing = closing
                onOpenChanged()
            }
        }
        lastTop = top
    }

    override fun onStateChanged(bottomSheet: View, newState: Int) {
        if (newState == STATE_SETTLING) lastTop = bottomSheet.top else isClosing = false
        onOpenChanged()
    }
}
