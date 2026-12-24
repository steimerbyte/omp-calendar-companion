package com.steimerbyte.ompcalendar.activities

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databinding.DialogIcsImportBinding
import com.steimerbyte.ompcalendar.extensions.eventsHelper
import com.steimerbyte.ompcalendar.ompweb.OmpErrorKind
import com.steimerbyte.ompcalendar.ompweb.OmpImportReport
import com.steimerbyte.ompcalendar.ompweb.OmpImportResult
import com.steimerbyte.ompcalendar.ompweb.OmpResult
import com.steimerbyte.ompcalendar.ompweb.OmpSession
import com.steimerbyte.ompcalendar.ompweb.ompApi
import org.fossify.commons.extensions.beGone
import org.fossify.commons.extensions.beVisible
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.ensureBackgroundThread
import java.io.ByteArrayOutputStream

class IcsImportActivity : SimpleActivity() {
    private companion object {
        const val MAX_FILE_SIZE = 2 * 1024 * 1024
    }

    private enum class State {
        BUSY_READING, BUSY_CHECKING, BUSY_APPLYING, PREVIEW, APPLIED, ERROR
    }

    private val binding by viewBinding(DialogIcsImportBinding::inflate)

    private var mDialog: AlertDialog? = null
    private var mState = State.BUSY_READING
    private var mFileName = ""
    private var mPendingIcs: String? = null
    private var mResult: OmpImportResult? = null
    private var mErrorTitleRes = R.string.ics_import_error_failed
    private var mErrorDetail: String? = null
    private var mUnauthorized = false

    private val pickFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            startImport(uri)
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            finish()
            return
        }

        val uri = intent?.data
        if (uri != null) {
            startImport(uri)
        } else {
            pickFile.launch(arrayOf("text/calendar", "text/x-vcalendar", "application/ics", "*/*"))
        }
    }

    override fun onDestroy() {
        mDialog?.dismiss()
        mDialog = null
        super.onDestroy()
    }

    private fun startImport(uri: Uri) {
        mFileName = getDisplayName(uri)
        mPendingIcs = null
        ensureDialog()
        setBusy(State.BUSY_READING)

        ensureBackgroundThread {
            val bytes = try {
                readBytesLimited(uri)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isDestroyed || isFinishing) {
                    return@runOnUiThread
                }
                when {
                    bytes == null -> showError(R.string.ics_import_error_read, null, false)
                    bytes.size > MAX_FILE_SIZE -> showError(R.string.ics_import_error_too_large, null, false)
                    else -> {
                        val ics = String(bytes, Charsets.UTF_8)
                        mPendingIcs = ics
                        requestPreview(ics)
                    }
                }
            }
        }
    }

    private fun readBytesLimited(uri: Uri): ByteArray? {
        val input = contentResolver.openInputStream(uri) ?: return null
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) {
                    break
                }
                out.write(buffer, 0, count)
                if (out.size() > MAX_FILE_SIZE) {
                    break
                }
            }
            out.toByteArray()
        }
    }

    private fun getDisplayName(uri: Uri): String {
        try {
            contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) {
                        return name
                    }
                }
            }
        } catch (ignored: Exception) {
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "ICS"
    }

    private fun requestPreview(ics: String) {
        setBusy(State.BUSY_CHECKING)
        ensureBackgroundThread {
            val result = applicationContext.ompApi.importIcs(ics, apply = false)
            runOnUiThread {
                if (isDestroyed || isFinishing) {
                    return@runOnUiThread
                }
                when (result) {
                    is OmpResult.Ok -> {
                        mResult = result.value
                        mUnauthorized = false
                        mErrorDetail = null
                        mState = State.PREVIEW
                        renderState()
                    }

                    is OmpResult.Failure -> showFailure(result)
                }
            }
        }
    }

    private fun applyImport() {
        if (mState != State.PREVIEW) {
            return
        }
        val ics = mPendingIcs ?: return
        if ((mResult?.report?.imported ?: 0) <= 0) {
            return
        }

        setBusy(State.BUSY_APPLYING)
        ensureBackgroundThread {
            val result = applicationContext.ompApi.importIcs(ics, apply = true)
            runOnUiThread {
                if (isDestroyed || isFinishing) {
                    return@runOnUiThread
                }
                when (result) {
                    is OmpResult.Ok -> {
                        mResult = result.value
                        mUnauthorized = false
                        mErrorDetail = null
                        mState = State.APPLIED
                        renderState()
                    }

                    is OmpResult.Failure -> showFailure(result)
                }
            }
        }
    }

    private fun showFailure(failure: OmpResult.Failure) {
        val titleRes = when (failure.kind) {
            OmpErrorKind.UNAUTHORIZED -> R.string.ics_import_error_unauthorized
            OmpErrorKind.FORBIDDEN -> R.string.ics_import_error_forbidden
            OmpErrorKind.BAD_REQUEST -> R.string.ics_import_error_bad_request
            OmpErrorKind.TOO_LARGE -> R.string.ics_import_error_too_large
            OmpErrorKind.NETWORK -> R.string.ics_import_error_network
            OmpErrorKind.NOT_FOUND, OmpErrorKind.SERVER -> R.string.ics_import_error_failed
        }
        showError(titleRes, failure.message, failure.kind == OmpErrorKind.UNAUTHORIZED)
    }

    private fun showError(titleRes: Int, detail: String?, unauthorized: Boolean) {
        mResult = null
        mErrorTitleRes = titleRes
        mErrorDetail = detail?.trim()?.takeIf { it.isNotEmpty() }
        mUnauthorized = unauthorized
        mState = State.ERROR
        renderState()
    }

    private fun setBusy(state: State) {
        mResult = null
        mUnauthorized = false
        mErrorDetail = null
        mState = state
        renderState()
    }

    private fun ensureDialog() {
        if (mDialog != null) {
            return
        }
        binding.icsImportFileName.text = mFileName
        getAlertDialogBuilder()
            .setNegativeButton(R.string.ics_import_close, null)
            .setPositiveButton(R.string.ics_import_apply, null)
            .apply {
                setupDialogStuff(binding.root, this, R.string.ics_import) { alertDialog ->
                    mDialog = alertDialog
                    alertDialog.setCancelable(false)
                    alertDialog.setCanceledOnTouchOutside(false)
                    alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                        onClosePressed()
                    }
                    alertDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        applyImport()
                    }
                    renderState()
                }
            }
    }

    private fun renderState() {
        val dialog = mDialog ?: return
        binding.icsImportFileName.text = mFileName
        binding.icsImportFileName.beVisibleIf(mFileName.isNotEmpty())
        binding.icsImportErrorTitle.beGone()
        binding.icsImportErrorDetail.beGone()

        when (mState) {
            State.BUSY_READING -> {
                binding.icsImportSummary.beVisible()
                binding.icsImportSummary.setText(R.string.ics_import_busy_reading)
                hideReportDetails()
            }

            State.BUSY_CHECKING -> {
                binding.icsImportSummary.beVisible()
                binding.icsImportSummary.setText(R.string.ics_import_busy_checking)
                hideReportDetails()
            }

            State.BUSY_APPLYING -> {
                binding.icsImportSummary.beVisible()
                binding.icsImportSummary.setText(R.string.ics_import_busy_applying)
                hideReportDetails()
            }

            State.PREVIEW -> {
                val report = mResult?.report ?: return
                binding.icsImportSummary.beVisible()
                binding.icsImportSummary.text = if (report.imported > 0) {
                    resources.getQuantityString(
                        R.plurals.ics_import_preview_count,
                        report.imported,
                        report.imported
                    )
                } else {
                    getString(R.string.ics_import_no_events)
                }
                renderReportDetails(report)
            }

            State.APPLIED -> {
                val report = mResult?.report ?: return
                binding.icsImportSummary.beVisible()
                binding.icsImportSummary.text = if (report.imported > 0) {
                    resources.getQuantityString(
                        R.plurals.ics_import_done_count,
                        report.imported,
                        report.imported
                    )
                } else {
                    getString(R.string.ics_import_done_none)
                }
                renderReportDetails(report)
            }

            State.ERROR -> {
                binding.icsImportSummary.beGone()
                hideReportDetails()
                binding.icsImportErrorTitle.beVisible()
                binding.icsImportErrorTitle.setText(mErrorTitleRes)
                val detail = mErrorDetail
                binding.icsImportErrorDetail.beVisibleIf(!detail.isNullOrEmpty())
                if (!detail.isNullOrEmpty()) {
                    binding.icsImportErrorDetail.text = shorten(detail, 400)
                }
            }
        }

        val negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
        val positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        val busy = mState == State.BUSY_READING || mState == State.BUSY_CHECKING ||
                mState == State.BUSY_APPLYING
        val canApply = mState == State.PREVIEW && (mResult?.report?.imported ?: 0) > 0

        negative.isEnabled = !busy
        negative.setText(
            if (mState == State.PREVIEW || busy) R.string.ics_import_cancel else R.string.ics_import_close
        )
        positive.isEnabled = !busy && canApply
        positive.visibility = if (canApply) View.VISIBLE else View.GONE
    }

    private fun hideReportDetails() {
        binding.icsImportSkippedLabel.beGone()
        binding.icsImportSkipped.beGone()
        binding.icsImportIgnoredLabel.beGone()
        binding.icsImportIgnored.beGone()
        binding.icsImportWarningsLabel.beGone()
        binding.icsImportWarnings.beGone()
        binding.icsImportUnexpanded.beGone()
    }

    private fun renderReportDetails(report: OmpImportReport) {
        val skipped = report.skipped
        binding.icsImportSkippedLabel.beVisibleIf(skipped.isNotEmpty())
        binding.icsImportSkipped.beVisibleIf(skipped.isNotEmpty())
        if (skipped.isNotEmpty()) {
            binding.icsImportSkippedLabel.text = resources.getQuantityString(
                R.plurals.ics_import_skipped_title,
                skipped.size,
                skipped.size
            )
            binding.icsImportSkipped.text = skipped.joinToString("\n") { item ->
                val reason = when (item.reason) {
                    "no-start-date" -> getString(R.string.ics_import_skipped_reason_no_start_date)
                    "duplicate" -> getString(R.string.ics_import_skipped_reason_duplicate)
                    "unexpanded-recurrence" -> getString(R.string.ics_import_skipped_reason_unexpanded_recurrence)
                    "invalid-event" -> getString(R.string.ics_import_skipped_reason_invalid_event)
                    else -> item.reason
                }
                val detail = shorten(item.detail, 160)
                if (detail.isEmpty()) "• $reason" else "• $reason: $detail"
            }
        }

        val ignored = report.ignored
        val ignoredItems = arrayListOf<Pair<Int, Int>>()
        fun addIgnored(count: Int, labelRes: Int) {
            if (count > 0) {
                ignoredItems.add(labelRes to count)
            }
        }
        addIgnored(ignored.alarms, R.string.ics_import_ignored_alarms)
        addIgnored(ignored.attendees, R.string.ics_import_ignored_attendees)
        addIgnored(ignored.categories, R.string.ics_import_ignored_categories)
        addIgnored(ignored.organizers, R.string.ics_import_ignored_organizers)
        addIgnored(ignored.urls, R.string.ics_import_ignored_urls)
        addIgnored(ignored.statuses, R.string.ics_import_ignored_statuses)
        addIgnored(ignored.transparencies, R.string.ics_import_ignored_transparencies)
        addIgnored(ignored.timezones, R.string.ics_import_ignored_timezones)
        addIgnored(ignored.otherComponents, R.string.ics_import_ignored_other_components)
        binding.icsImportIgnoredLabel.beVisibleIf(ignoredItems.isNotEmpty())
        binding.icsImportIgnored.beVisibleIf(ignoredItems.isNotEmpty())
        if (ignoredItems.isNotEmpty()) {
            binding.icsImportIgnored.text = ignoredItems.joinToString("\n") { (labelRes, count) ->
                "• ${getString(labelRes)}: $count"
            }
        }

        val warnings = report.warnings
        binding.icsImportWarningsLabel.beVisibleIf(warnings.isNotEmpty())
        binding.icsImportWarnings.beVisibleIf(warnings.isNotEmpty())
        if (warnings.isNotEmpty()) {
            binding.icsImportWarnings.text = warnings.joinToString("\n") { warning ->
                "• ${shorten(warning, 200)}"
            }
        }

        val unexpanded = report.unexpandedRecurrences
        binding.icsImportUnexpanded.beVisibleIf(unexpanded > 0)
        if (unexpanded > 0) {
            binding.icsImportUnexpanded.text = resources.getQuantityString(
                R.plurals.ics_import_unexpanded_count,
                unexpanded,
                unexpanded
            )
        }
    }

    private fun shorten(text: String, maxLength: Int): String {
        val clean = text.trim().replace(Regex("\\s+"), " ")
        return if (clean.length <= maxLength) {
            clean
        } else {
            clean.take(maxLength - 1).trimEnd() + "…"
        }
    }

    private fun onClosePressed() {
        val imported = mResult?.report?.imported ?: 0
        if (mState == State.APPLIED && imported > 0) {
            mDialog?.dismiss()
            mDialog = null
            toast(R.string.syncing)
            eventsHelper.syncFromServer { success ->
                runOnUiThread {
                    if (!success) {
                        toast(R.string.omp_sync_failed)
                    }
                    finish()
                }
            }
            return
        }

        mDialog?.dismiss()
        mDialog = null
        if (mUnauthorized) {
            OmpSession.handleUnauthorized(this)
        }
        finish()
    }
}
