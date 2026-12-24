package com.steimerbyte.ompcalendar.ompweb

import android.content.Context
import com.steimerbyte.ompcalendar.R

object OmpErrors {
    fun localizedMessage(context: Context, kind: OmpErrorKind): String {
        val resId = when (kind) {
            OmpErrorKind.UNAUTHORIZED -> R.string.omp_error_unauthorized
            OmpErrorKind.FORBIDDEN -> R.string.omp_error_forbidden
            OmpErrorKind.BAD_REQUEST -> R.string.omp_error_bad_request
            OmpErrorKind.TOO_LARGE -> R.string.omp_error_too_large
            OmpErrorKind.NOT_FOUND -> R.string.omp_error_not_found
            OmpErrorKind.SERVER -> R.string.omp_error_server
            OmpErrorKind.NETWORK -> R.string.omp_error_network
        }
        return context.getString(resId)
    }

    fun localizedMessage(context: Context, failure: OmpResult.Failure): String {
        val base = localizedMessage(context, failure.kind)
        val detail = failure.message?.trim().orEmpty()
        return if (detail.isEmpty()) base else "$base ($detail)"
    }

    fun validationMessage(context: Context, error: OmpValidationError): String {
        val resId = when (error) {
            OmpValidationError.EMPTY_TITLE -> R.string.omp_validation_empty_title
            OmpValidationError.INVALID_START -> R.string.omp_validation_invalid_start
            OmpValidationError.INVALID_END -> R.string.omp_validation_invalid_end
            OmpValidationError.END_BEFORE_START -> R.string.omp_validation_end_before_start
            OmpValidationError.END_NOT_AFTER_START -> R.string.omp_validation_end_not_after_start
        }
        return context.getString(resId)
    }
}
