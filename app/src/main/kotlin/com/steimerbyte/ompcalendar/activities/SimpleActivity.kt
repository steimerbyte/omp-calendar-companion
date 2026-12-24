package com.steimerbyte.ompcalendar.activities

import android.os.Bundle
import android.view.MenuItem
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import com.steimerbyte.ompcalendar.R
import org.fossify.commons.activities.EdgeToEdgeActivity
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.isDynamicTheme
import org.fossify.commons.extensions.isSystemInDarkMode
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.views.MyAppBarLayout

open class SimpleActivity : EdgeToEdgeActivity() {
    private var backCallback: OnBackPressedCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        applyTheme()
        super.onCreate(savedInstanceState)
        registerBackPressedCallback()
    }

    override fun onResume() {
        super.onResume()
        applyTheme()
        updateBackgroundColor(getProperBackgroundColor())
    }

    private fun applyTheme() {
        setTheme(
            when {
                !isDynamicTheme() -> R.style.AppTheme
                isSystemInDarkMode() -> R.style.AppTheme_Omp_System
                else -> R.style.AppTheme_Omp_System_Light
            }
        )
    }

    protected open fun onBackPressedCompat(): Boolean = false

    protected fun performDefaultBack() {
        backCallback?.isEnabled = false
        onBackPressedDispatcher.onBackPressed()
        backCallback?.isEnabled = true
    }

    fun registerBackPressedCallback() {
        backCallback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (onBackPressedCompat()) {
                    return
                }
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback!!)
    }

    fun updateBackgroundColor(color: Int) {
        window.decorView.setBackgroundColor(color)
    }

    fun setupTopAppBar(
        topAppBar: MyAppBarLayout,
        navigationIcon: NavigationIcon = NavigationIcon.None,
        backgroundColor: Int = getProperPrimaryColor(),
    ) {
        val titleColor = backgroundColor.getContrastColor()
        if (navigationIcon != NavigationIcon.None) {
            val iconRes = if (navigationIcon == NavigationIcon.Cross) {
                org.fossify.commons.R.drawable.ic_cross_vector
            } else {
                org.fossify.commons.R.drawable.ic_arrow_left_vector
            }
            ContextCompat.getDrawable(this, iconRes)?.mutate()?.apply {
                setTint(titleColor)
                topAppBar.toolbar?.setNavigationIcon(this)
            }
            topAppBar.toolbar?.setNavigationContentDescription(navigationIcon.accessibilityResId)
        }
        topAppBar.toolbar?.setNavigationOnClickListener {
            hideKeyboard()
            finish()
        }
        updateTopBarColors(topAppBar, backgroundColor)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return if (item.itemId == android.R.id.home) {
            hideKeyboard()
            finish()
            true
        } else {
            super.onOptionsItemSelected(item)
        }
    }
}
