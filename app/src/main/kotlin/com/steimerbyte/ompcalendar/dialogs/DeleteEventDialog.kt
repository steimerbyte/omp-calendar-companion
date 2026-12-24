package com.steimerbyte.ompcalendar.dialogs

import android.app.Activity
import androidx.appcompat.app.AlertDialog
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databinding.DialogDeleteEventBinding
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.viewBinding

class DeleteEventDialog(val activity: Activity, eventCount: Int, val callback: () -> Unit) {
    private val binding by activity.viewBinding(DialogDeleteEventBinding::inflate)

    init {
        binding.deleteEventMessage.text = activity.resources.getQuantityString(
            R.plurals.delete_events_confirmation,
            eventCount,
            eventCount
        )

        activity.getAlertDialogBuilder()
            .setPositiveButton(R.string.delete_event_confirm) { _, _ -> callback() }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, R.string.delete_event) { alertDialog ->
                    alertDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setTextColor(activity.resources.getColor(R.color.red_text))
                }
            }
    }
}
