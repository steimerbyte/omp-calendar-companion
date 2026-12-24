package com.steimerbyte.ompcalendar.activities

import android.content.Intent
import android.os.Bundle
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databinding.ActivitySettingsBinding
import com.steimerbyte.ompcalendar.extensions.eventsHelper
import com.steimerbyte.ompcalendar.ompweb.OmpSession
import com.steimerbyte.ompcalendar.ompweb.ompApi
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.ensureBackgroundThread

class SettingsActivity : SimpleActivity() {
    private val binding by viewBinding(ActivitySettingsBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)

        setupEdgeToEdge(padBottomSystem = listOf(binding.settingsNestedScrollview))
        setupMaterialScrollListener(
            scrollingView = binding.settingsNestedScrollview,
            topAppBar = binding.settingsAppbar
        )

        binding.settingsSyncHolder.setOnClickListener { syncNow() }
        binding.settingsChangeConnectionHolder.setOnClickListener { signOutAndLogin() }
        binding.settingsLogoutHolder.setOnClickListener { signOutAndLogin() }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar(topAppBar = binding.settingsAppbar, navigationIcon = NavigationIcon.Arrow)
        setupInfoItems()
    }

    private fun setupInfoItems() {
        binding.settingsServerUrl.text = OmpSession.baseUrl(this)
        binding.settingsUsername.text = OmpSession.username(this)
        binding.settingsAboutVersion.text =
            getString(R.string.omp_about_version, com.steimerbyte.ompcalendar.BuildConfig.VERSION_NAME)

        updateTextColors(binding.settingsHolder)
        arrayOf(
            binding.settingsOmpWebSectionLabel,
            binding.settingsAboutSectionLabel
        ).forEach {
            it.setTextColor(getProperPrimaryColor())
        }
    }

    private fun syncNow() {
        toast(R.string.syncing)
        eventsHelper.syncFromServer { success ->
            runOnUiThread {
                toast(if (success) R.string.omp_sync_success else R.string.omp_sync_failed)
            }
        }
    }

    private fun signOutAndLogin() {
        ensureBackgroundThread {
            applicationContext.ompApi.logout()
            runOnUiThread {
                OmpSession.clearSession(this)
                startActivity(Intent(this, LoginActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
                finish()
            }
        }
    }
}
