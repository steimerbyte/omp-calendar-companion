package com.steimerbyte.ompcalendar.dialogs

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databinding.DialogHexColorPickerBinding
import com.steimerbyte.ompcalendar.ompweb.OmpColors
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getContrastColor
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperPrimaryColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.onSeekBarChangeListener
import org.fossify.commons.extensions.onTextChangeListener
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.viewBinding
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

class HexColorPickerDialog(
    private val activity: Activity,
    initialColor: Int,
    private val onColorSelected: (Int) -> Unit
) {
    companion object {
        private const val OPAQUE = 0xFF000000.toInt()
        private const val RANDOM_COLOR_BOUND = 0x1000000
        private const val PREVIEW_CORNER_RADIUS_DP = 16f
        private const val BORDER_ALPHA = 0x40000000
    }

    private val binding by activity.viewBinding(DialogHexColorPickerBinding::inflate)
    private val density = activity.resources.displayMetrics.density
    private val textColor = activity.getProperTextColor()
    private val borderColor = (textColor and 0x00FFFFFF) or BORDER_ALPHA
    private val previewBackground = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = PREVIEW_CORNER_RADIUS_DP * density
        setStroke((density).roundToInt().coerceAtLeast(1), borderColor)
    }

    private var selectedColor = (initialColor and 0xFFFFFF) or OPAQUE
    private var updatingUi = false
    private var positiveButton: Button? = null

    init {
        binding.ompColorPreviewPanel.background = previewBackground
        setupSwatches()
        val initialHex = formatHex(selectedColor)
        binding.ompColorHexInput.setText(initialHex)
        binding.ompColorHexInput.setSelection(initialHex.length)
        binding.ompColorPicker.setColor(selectedColor)
        applyPreview(selectedColor)
        syncSliders(selectedColor)
        setupSliders()
        binding.ompColorPicker.onColorChanged = { color ->
            applyColor(color, syncHexInput = true, syncPicker = false)
            setValid(true)
        }
        setupHexInput()
        showDialog()
    }

    private fun showDialog() {
        activity.getAlertDialogBuilder()
            .setPositiveButton(R.string.omp_color_apply) { _, _ ->
                onColorSelected(selectedColor)
            }
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                activity.setupDialogStuff(binding.root, this, R.string.omp_color_picker_title) {
                    positiveButton = it.getButton(AlertDialog.BUTTON_POSITIVE)
                    resetThemeColors()
                    setValid(true)
                }
            }
    }

    private fun setupSwatches() {
        val presets = listOf(
            Triple(binding.ompColorPresetAccent, binding.ompColorPresetAccentSwatch, OmpColors.ACCENT),
            Triple(binding.ompColorPresetSuccess, binding.ompColorPresetSuccessSwatch, OmpColors.SUCCESS),
            Triple(binding.ompColorPresetWarning, binding.ompColorPresetWarningSwatch, OmpColors.WARNING),
            Triple(binding.ompColorPresetDanger, binding.ompColorPresetDangerSwatch, OmpColors.DANGER),
            Triple(binding.ompColorPresetViolet, binding.ompColorPresetVioletSwatch, OmpColors.VIOLET)
        )
        presets.forEach { (target, swatch, color) ->
            swatch.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke((1.5f * density).roundToInt().coerceAtLeast(1), borderColor)
            }
            target.setOnClickListener {
                applyColor(color, syncHexInput = true, syncPicker = true)
                setValid(true)
            }
        }

        val primaryColor = activity.getProperPrimaryColor()
        binding.ompColorRandom.background = GradientDrawable().apply {
            cornerRadius = 22f * density
            setColor(primaryColor)
        }
        binding.ompColorRandom.setTextColor(primaryColor.getContrastColor())
        binding.ompColorRandom.setOnClickListener {
            val randomColor = Random.nextInt(RANDOM_COLOR_BOUND) or OPAQUE
            applyColor(randomColor, syncHexInput = true, syncPicker = true)
            setValid(true)
        }
    }

    private fun setupSliders() {
        val bars = listOf(
            binding.ompColorRedSeek,
            binding.ompColorGreenSeek,
            binding.ompColorBlueSeek
        )
        bars.forEach { bar ->
            bar.onSeekBarChangeListener {
                if (!updatingUi) {
                    updateFromSliders()
                }
            }
        }
    }

    private fun setupHexInput() {
        binding.ompColorHexInput.onTextChangeListener { text ->
            if (updatingUi) return@onTextChangeListener
            val parsed = OmpColors.parseHexInput(text)
            if (parsed == null) {
                setValid(false)
            } else {
                applyColor(parsed, syncHexInput = false, syncPicker = true)
                setValid(true)
            }
        }
    }

    private fun updateFromSliders() {
        val color = OmpColors.rgbToArgb(
            binding.ompColorRedSeek.progress,
            binding.ompColorGreenSeek.progress,
            binding.ompColorBlueSeek.progress
        )
        applyColor(color, syncHexInput = true, syncPicker = true)
        setValid(true)
    }

    private fun applyColor(color: Int, syncHexInput: Boolean, syncPicker: Boolean) {
        selectedColor = (color and 0xFFFFFF) or OPAQUE
        if (syncPicker) {
            binding.ompColorPicker.setColor(selectedColor)
        }
        applyPreview(selectedColor)
        syncSliders(selectedColor)
        if (syncHexInput) {
            syncHexField(selectedColor)
        }
    }

    private fun applyPreview(color: Int) {
        previewBackground.setColor(color)
        binding.ompColorPreviewText.setTextColor(OmpColors.contrastTextColor(color))
        binding.ompColorHexOutput.text = formatHex(color)
    }

    private fun syncSliders(color: Int) {
        val (red, green, blue) = OmpColors.argbToRgb(color)
        updatingUi = true
        try {
            if (binding.ompColorRedSeek.progress != red) {
                binding.ompColorRedSeek.progress = red
            }
            if (binding.ompColorGreenSeek.progress != green) {
                binding.ompColorGreenSeek.progress = green
            }
            if (binding.ompColorBlueSeek.progress != blue) {
                binding.ompColorBlueSeek.progress = blue
            }
        } finally {
            updatingUi = false
        }
        binding.ompColorRedValue.text = red.toString()
        binding.ompColorGreenValue.text = green.toString()
        binding.ompColorBlueValue.text = blue.toString()
    }

    private fun syncHexField(color: Int) {
        val hex = formatHex(color)
        updatingUi = true
        try {
            binding.ompColorHexInput.setText(hex)
            binding.ompColorHexInput.setSelection(hex.length)
        } finally {
            updatingUi = false
        }
    }

    private fun resetThemeColors() {
        binding.ompColorHexError.setTextColor(activity.resources.getColor(R.color.red_text))
        applyPreview(selectedColor)
    }

    private fun setValid(valid: Boolean) {
        binding.ompColorHexError.beVisibleIf(!valid)
        positiveButton?.isEnabled = valid
    }

    private fun formatHex(color: Int): String = OmpColors.toHex(color).uppercase(Locale.US)
}
