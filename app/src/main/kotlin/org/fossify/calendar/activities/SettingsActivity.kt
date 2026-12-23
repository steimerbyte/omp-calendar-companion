package org.fossify.calendar.activities

import android.content.Intent
import android.os.Bundle
import org.fossify.calendar.R
import org.fossify.calendar.databinding.ActivitySettingsBinding
import org.fossify.calendar.extensions.eventsHelper
import org.fossify.calendar.ompweb.OmpSession
import org.fossify.calendar.ompweb.ompApi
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
        binding.settingsCustomizeColorsHolder.setOnClickListener { startCustomizationActivity() }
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
            getString(R.string.omp_about_version, org.fossify.calendar.BuildConfig.VERSION_NAME)

        updateTextColors(binding.settingsHolder)
        arrayOf(
            binding.settingsOmpWebSectionLabel,
            binding.settingsAppearanceSectionLabel,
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
