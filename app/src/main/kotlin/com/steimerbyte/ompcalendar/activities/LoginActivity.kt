package com.steimerbyte.ompcalendar.activities

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databinding.ActivityLoginBinding
import com.steimerbyte.ompcalendar.helpers.DAY_CODE
import com.steimerbyte.ompcalendar.helpers.EVENT_ID
import com.steimerbyte.ompcalendar.helpers.EVENT_OCCURRENCE_TS
import com.steimerbyte.ompcalendar.helpers.IS_TASK
import com.steimerbyte.ompcalendar.helpers.LAST_VIEW
import com.steimerbyte.ompcalendar.helpers.VIEW_TO_OPEN
import com.steimerbyte.ompcalendar.ompweb.OmpColors
import com.steimerbyte.ompcalendar.ompweb.OmpErrors
import com.steimerbyte.ompcalendar.ompweb.OmpLocalCalendar
import com.steimerbyte.ompcalendar.ompweb.OmpResult
import com.steimerbyte.ompcalendar.ompweb.OmpSession
import com.steimerbyte.ompcalendar.ompweb.OmpUrl
import com.steimerbyte.ompcalendar.ompweb.ompApi
import org.fossify.commons.extensions.adjustAlpha
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.helpers.ensureBackgroundThread

class LoginActivity : SimpleActivity() {
    private lateinit var binding: ActivityLoginBinding
    private var loggingIn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setupUi()
    }

    private fun setupUi() {
        val primary = getProperPrimaryColor()
        val accent = getColor(R.color.omp_primary_text)
        val textColor = getProperTextColor()
        binding.loginRoot.setBackgroundColor(getProperBackgroundColor())
        binding.loginTitle.setTextColor(textColor)
        binding.loginSubtitle.setTextColor(textColor.adjustAlpha(0.7f))
        listOf(binding.loginUrl, binding.loginUsername, binding.loginPassword).forEach { field ->
            field.setTextColor(textColor)
            field.backgroundTintList = ColorStateList.valueOf(accent)
        }
        binding.loginError.setTextColor(OmpColors.DANGER)
        binding.loginHttpWarning.setTextColor(OmpColors.WARNING)
        binding.loginSubmit.backgroundTintList = ColorStateList.valueOf(primary)
        binding.loginSubmit.setTextColor(primary.getContrastColor())
        binding.loginProgress.indeterminateTintList = ColorStateList.valueOf(accent)

        binding.loginUrl.setText(OmpSession.baseUrl(this))
        binding.loginUsername.setText(OmpSession.username(this))

        intent.getStringExtra(OmpSession.EXTRA_MESSAGE)?.takeIf { it.isNotBlank() }?.let {
            showError(it)
        }
        updateHttpWarning(binding.loginUrl.text?.toString().orEmpty())
        binding.loginUrl.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                updateHttpWarning(s?.toString().orEmpty())
            }
        })
        binding.loginPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitLogin()
                true
            } else {
                false
            }
        }
        binding.loginSubmit.setOnClickListener { submitLogin() }
    }

    private fun updateHttpWarning(url: String) {
        binding.loginHttpWarning.visibility =
            if (OmpUrl.isInsecure(url)) View.VISIBLE else View.GONE
    }

    private fun submitLogin() {
        if (loggingIn) return
        val rawUrl = binding.loginUrl.text?.toString().orEmpty()
        val validation = OmpUrl.validateBaseUrl(rawUrl)
        if (validation != null) {
            showError(validation)
            return
        }
        val username = binding.loginUsername.text?.toString().orEmpty().trim()
        val password = binding.loginPassword.text?.toString().orEmpty()
        hideError()
        setLoading(true)
        val appContext = applicationContext
        ensureBackgroundThread {
            val result = appContext.ompApi.login(rawUrl, username, password)
            if (result is OmpResult.Ok<*>) {
                OmpLocalCalendar.ensure(appContext)
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                setLoading(false)
                when (result) {
                    is OmpResult.Ok<*> -> {
                        val mainIntent = Intent(this, MainActivity::class.java)
                        copyForwardedExtras(mainIntent)
                        startActivity(mainIntent)
                        finish()
                    }
                    is OmpResult.Failure -> {
                        val message = result.message?.takeIf { it.isNotBlank() }
                            ?: OmpErrors.localizedMessage(this, result.kind)
                        showError(message)
                    }
                }
            }
        }
    }

    private fun copyForwardedExtras(target: Intent) {
        if (intent.extras?.containsKey(DAY_CODE) == true) {
            target.putExtra(DAY_CODE, intent.getStringExtra(DAY_CODE))
            target.putExtra(VIEW_TO_OPEN, intent.getIntExtra(VIEW_TO_OPEN, LAST_VIEW))
        }
        if (intent.extras?.containsKey(EVENT_ID) == true) {
            target.putExtra(EVENT_ID, intent.getLongExtra(EVENT_ID, 0L))
            target.putExtra(EVENT_OCCURRENCE_TS, intent.getLongExtra(EVENT_OCCURRENCE_TS, 0L))
            target.putExtra(IS_TASK, intent.getBooleanExtra(IS_TASK, false))
        }
    }

    private fun setLoading(loading: Boolean) {
        loggingIn = loading
        binding.loginSubmit.isEnabled = !loading
        binding.loginUrl.isEnabled = !loading
        binding.loginUsername.isEnabled = !loading
        binding.loginPassword.isEnabled = !loading
        binding.loginProgress.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun showError(message: String) {
        binding.loginError.text = message
        binding.loginError.visibility = View.VISIBLE
    }

    private fun hideError() {
        binding.loginError.text = ""
        binding.loginError.visibility = View.GONE
    }
}
