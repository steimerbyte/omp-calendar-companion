package com.steimerbyte.ompcalendar.activities

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.MaterialTimePicker.INPUT_MODE_CLOCK
import com.google.android.material.timepicker.TimeFormat
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.databinding.ActivityEventBinding
import com.steimerbyte.ompcalendar.databinding.DialogEventColorBinding
import com.steimerbyte.ompcalendar.databinding.DialogEventColorHexBinding
import com.steimerbyte.ompcalendar.databinding.ItemColorChoiceBinding
import com.steimerbyte.ompcalendar.extensions.config
import com.steimerbyte.ompcalendar.extensions.eventsDB
import com.steimerbyte.ompcalendar.extensions.eventsHelper
import com.steimerbyte.ompcalendar.extensions.getNewEventTimestampFromCode
import com.steimerbyte.ompcalendar.extensions.seconds
import com.steimerbyte.ompcalendar.helpers.END_TS
import com.steimerbyte.ompcalendar.helpers.EVENT
import com.steimerbyte.ompcalendar.helpers.EVENT_COLOR
import com.steimerbyte.ompcalendar.helpers.EVENT_ID
import com.steimerbyte.ompcalendar.helpers.EVENT_OCCURRENCE_TS
import com.steimerbyte.ompcalendar.helpers.FLAG_ALL_DAY
import com.steimerbyte.ompcalendar.helpers.Formatter
import com.steimerbyte.ompcalendar.helpers.IS_NEW_EVENT
import com.steimerbyte.ompcalendar.helpers.LOCAL_CALENDAR_ID
import com.steimerbyte.ompcalendar.helpers.NEW_EVENT_SET_HOUR_DURATION
import com.steimerbyte.ompcalendar.helpers.NEW_EVENT_START_TS
import com.steimerbyte.ompcalendar.helpers.ORIGINAL_END_TS
import com.steimerbyte.ompcalendar.helpers.ORIGINAL_START_TS
import com.steimerbyte.ompcalendar.helpers.REMINDER_OFF
import com.steimerbyte.ompcalendar.helpers.SOURCE_OMP_CALENDAR
import com.steimerbyte.ompcalendar.helpers.START_TS
import com.steimerbyte.ompcalendar.helpers.TYPE_EVENT
import com.steimerbyte.ompcalendar.models.Event
import com.steimerbyte.ompcalendar.ompweb.OmpColors
import org.fossify.commons.dialogs.ConfirmationAdvancedDialog
import org.fossify.commons.extensions.addBitIf
import org.fossify.commons.extensions.beGoneIf
import org.fossify.commons.extensions.beVisibleIf
import org.fossify.commons.extensions.getAlertDialogBuilder
import org.fossify.commons.extensions.getDatePickerDialogTheme
import org.fossify.commons.helpers.getJavaDayOfWeekFromISO
import org.fossify.commons.extensions.getProperBackgroundColor
import org.fossify.commons.extensions.getProperTextColor
import org.fossify.commons.extensions.getTimePickerDialogTheme
import org.fossify.commons.extensions.hideKeyboard
import org.fossify.commons.extensions.isDynamicTheme
import org.fossify.commons.extensions.onTextChangeListener
import org.fossify.commons.extensions.setFillWithStroke
import org.fossify.commons.extensions.setupDialogStuff
import org.fossify.commons.extensions.toast
import org.fossify.commons.extensions.updateTextColors
import org.fossify.commons.extensions.viewBinding
import org.fossify.commons.helpers.NavigationIcon
import org.fossify.commons.helpers.SAVE_DISCARD_PROMPT_INTERVAL
import org.fossify.commons.helpers.ensureBackgroundThread
import org.joda.time.DateTime
import org.joda.time.DateTimeZone

class EventActivity : SimpleActivity() {
    companion object {
        private const val STATE_ALL_DAY = "state_all_day"
        private const val STATE_CONVERTED = "state_converted"
    }

    private var mIsAllDayEvent = false
    private var mEventOccurrenceTS = 0L
    private var mLastSavePromptTS = 0L
    private var mOriginalStartTS = 0L
    private var mOriginalEndTS = 0L
    private var mIsNewEvent = true
    private var mEventColor = 0
    private var mConvertedFromOriginalAllDay = false

    private lateinit var mEventStartDateTime: DateTime
    private lateinit var mEventEndDateTime: DateTime
    private lateinit var mEvent: Event

    private val binding by viewBinding(ActivityEventBinding::inflate)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupOptionsMenu()
        refreshMenuItems()

        setupEdgeToEdge(padBottomImeAndSystem = listOf(binding.eventNestedScrollview))
        setupMaterialScrollListener(binding.eventNestedScrollview, binding.eventAppbar)

        val eventId = intent.getLongExtra(EVENT_ID, 0L)
        ensureBackgroundThread {
            val event = eventsDB.getEventWithId(eventId)
            runOnUiThread {
                if (isDestroyed || isFinishing) {
                    return@runOnUiThread
                }
                if (eventId != 0L && event == null) {
                    hideKeyboard()
                    finish()
                    return@runOnUiThread
                }
                gotEvent(savedInstanceState, event)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        setupTopAppBar()
    }

    private fun setupTopAppBar() {
        setupTopAppBar(binding.eventAppbar, NavigationIcon.Arrow)
        binding.eventToolbar.setNavigationOnClickListener {
            maybeShowUnsavedChangesDialog {
                hideKeyboard()
                finish()
            }
        }
    }

    override fun onBackPressedCompat(): Boolean {
        maybeShowUnsavedChangesDialog {
            performDefaultBack()
        }
        return true
    }

    private fun maybeShowUnsavedChangesDialog(discard: () -> Unit) {
        val now = System.currentTimeMillis()
        if (now - mLastSavePromptTS > SAVE_DISCARD_PROMPT_INTERVAL && isEventChanged()) {
            mLastSavePromptTS = now
            ConfirmationAdvancedDialog(
                activity = this,
                message = "",
                messageId = org.fossify.commons.R.string.save_before_closing,
                positive = org.fossify.commons.R.string.save,
                negative = org.fossify.commons.R.string.discard
            ) {
                if (it) {
                    saveCurrentEvent()
                } else {
                    discard()
                }
            }
        } else {
            discard()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (!::mEvent.isInitialized) {
            return
        }

        outState.apply {
            putSerializable(EVENT, mEvent)
            putLong(START_TS, mEventStartDateTime.seconds())
            putLong(END_TS, mEventEndDateTime.seconds())
            putInt(EVENT_COLOR, mEventColor)
            putBoolean(IS_NEW_EVENT, mIsNewEvent)
            putLong(ORIGINAL_START_TS, mOriginalStartTS)
            putLong(ORIGINAL_END_TS, mOriginalEndTS)
            putBoolean(STATE_ALL_DAY, mIsAllDayEvent)
            putBoolean(STATE_CONVERTED, mConvertedFromOriginalAllDay)
        }
    }

    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        if (!savedInstanceState.containsKey(START_TS)) {
            hideKeyboard()
            finish()
            return
        }

        savedInstanceState.apply {
            @Suppress("DEPRECATION")
            mEvent = getSerializable(EVENT) as Event
            mEventStartDateTime = Formatter.getDateTimeFromTS(getLong(START_TS))
            mEventEndDateTime = Formatter.getDateTimeFromTS(getLong(END_TS))
            mEventColor = getInt(EVENT_COLOR)
            mIsNewEvent = getBoolean(IS_NEW_EVENT)
            mOriginalStartTS = getLong(ORIGINAL_START_TS)
            mOriginalEndTS = getLong(ORIGINAL_END_TS)
            mIsAllDayEvent = getBoolean(STATE_ALL_DAY, mEvent.getIsAllDay())
            mConvertedFromOriginalAllDay = getBoolean(STATE_CONVERTED)
        }

        binding.eventAllDay.isChecked = mIsAllDayEvent
        binding.eventAllDay.jumpDrawablesToCurrentState()
        updateTexts()
        updateEventColorCircle()
        updateActionBarTitle()
        refreshMenuItems()
    }

    private fun gotEvent(savedInstanceState: Bundle?, event: Event?) = binding.apply {
        if (savedInstanceState == null || !::mEvent.isInitialized) {
            if (event != null) {
                mEvent = event
                mEventOccurrenceTS = intent.getLongExtra(EVENT_OCCURRENCE_TS, 0L)
                if (savedInstanceState == null) {
                    setupEditEvent()
                }
            } else {
                mEvent = Event(null)
                if (savedInstanceState == null) {
                    setupNewEvent()
                }
            }
            if (savedInstanceState == null) {
                updateTexts()
            }
        }

        eventAllDay.isChecked = mIsAllDayEvent
        eventAllDay.jumpDrawablesToCurrentState()

        eventStartDate.setOnClickListener { setupStartDate() }
        eventStartTime.setOnClickListener { setupStartTime() }
        eventEndDate.setOnClickListener { setupEndDate() }
        eventEndTime.setOnClickListener { setupEndTime() }

        eventAllDayHolder.setOnClickListener { eventAllDay.toggle() }
        eventAllDay.setOnCheckedChangeListener { _, isChecked -> toggleAllDay(isChecked) }
        eventColorHolder.setOnClickListener { showEventColorDialog() }

        updateTextColors(eventNestedScrollview)
        updateEventColorCircle()
        updateActionBarTitle()
        refreshMenuItems()
    }

    private fun refreshMenuItems() {
        if (::mEvent.isInitialized) {
            binding.eventToolbar.menu.findItem(R.id.delete).isVisible = mEvent.id != null
        }
    }

    private fun setupOptionsMenu() {
        binding.eventToolbar.setOnMenuItemClickListener { menuItem ->
            if (!::mEvent.isInitialized) {
                return@setOnMenuItemClickListener true
            }

            when (menuItem.itemId) {
                R.id.save -> saveCurrentEvent()
                R.id.delete -> deleteEvent()
                else -> return@setOnMenuItemClickListener false
            }
            return@setOnMenuItemClickListener true
        }
    }

    private fun getStartEndTimes(): Pair<Long, Long> {
        return if (mIsAllDayEvent) {
            val newStartTS = mEventStartDateTime.withTimeAtStartOfDay().seconds()
            val newEndTS = mEventEndDateTime.withTimeAtStartOfDay().withHourOfDay(12).seconds()
            Pair(newStartTS, newEndTS)
        } else {
            Pair(mEventStartDateTime.seconds(), mEventEndDateTime.seconds())
        }
    }

    private fun normalizedColor(color: Int) = if (color == 0) OmpColors.ACCENT else color

    private fun isEventChanged(): Boolean {
        if (!::mEvent.isInitialized) {
            return false
        }

        val (newStartTS, newEndTS) = getStartEndTimes()
        return binding.eventTitle.text.toString() != mEvent.title ||
                binding.eventLocation.text.toString() != mEvent.location ||
                binding.eventDescription.text.toString() != mEvent.description ||
                mIsAllDayEvent != mEvent.getIsAllDay() ||
                normalizedColor(mEventColor) != normalizedColor(mEvent.color) ||
                mOriginalStartTS != newStartTS ||
                mOriginalEndTS != newEndTS
    }

    private fun updateTexts() {
        updateStartTexts()
        updateEndTexts()
        updateTimeVisibility()
    }

    private fun updateTimeVisibility() {
        binding.eventStartTime.beGoneIf(mIsAllDayEvent)
        binding.eventEndTime.beGoneIf(mIsAllDayEvent)
    }

    private fun setupEditEvent() {
        mIsNewEvent = false
        val realStart = if (mEventOccurrenceTS == 0L) mEvent.startTS else mEventOccurrenceTS
        val duration = mEvent.endTS - mEvent.startTS
        mOriginalStartTS = realStart
        mOriginalEndTS = realStart + duration

        mEventStartDateTime = Formatter.getDateTimeFromTS(realStart)
        mEventEndDateTime = Formatter.getDateTimeFromTS(realStart + duration)
        mEventColor = normalizedColor(mEvent.color)
        mIsAllDayEvent = mEvent.getIsAllDay()

        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        binding.eventToolbar.title = getString(R.string.edit_event)
        binding.eventTitle.setText(mEvent.title)
        binding.eventLocation.setText(mEvent.location)
        binding.eventDescription.setText(mEvent.description)
    }

    private fun setupNewEvent() {
        mIsNewEvent = true
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        binding.eventTitle.requestFocus()
        binding.eventToolbar.title = getString(R.string.new_event)
        mEventColor = OmpColors.ACCENT
        mIsAllDayEvent = false

        if (intent.action == Intent.ACTION_EDIT || intent.action == Intent.ACTION_INSERT) {
            val startTS = intent.getLongExtra("beginTime", System.currentTimeMillis()) / 1000L
            mEventStartDateTime = Formatter.getDateTimeFromTS(startTS)

            val endTS = intent.getLongExtra("endTime", System.currentTimeMillis()) / 1000L
            mEventEndDateTime = Formatter.getDateTimeFromTS(endTS)

            if (intent.getBooleanExtra("allDay", false)) {
                mEvent.flags = mEvent.flags or FLAG_ALL_DAY
                mIsAllDayEvent = true
            }

            intent.getStringExtra("title")?.let { binding.eventTitle.setText(it) }
            intent.getStringExtra("eventLocation")?.let { binding.eventLocation.setText(it) }
            intent.getStringExtra("description")?.let { binding.eventDescription.setText(it) }
        } else {
            val startTS = intent.getLongExtra(NEW_EVENT_START_TS, 0L)
            val dateTime = Formatter.getDateTimeFromTS(startTS)
            mEventStartDateTime = dateTime

            val addMinutes = if (intent.getBooleanExtra(NEW_EVENT_SET_HOUR_DURATION, false)) {
                // if an event is created at 23:00 on the weekly view, make it end
                // on 23:59 by default to avoid spanning across multiple days
                if (mEventStartDateTime.hourOfDay == 23) 59 else 60
            } else {
                config.defaultDuration
            }
            mEventEndDateTime = mEventStartDateTime.plusMinutes(addMinutes)
        }
        addDefValuesToNewEvent()
    }

    private fun addDefValuesToNewEvent() {
        val (newStartTS, newEndTS) = getStartEndTimes()
        mEvent.apply {
            startTS = newStartTS
            endTS = newEndTS
            title = binding.eventTitle.text.toString()
            location = binding.eventLocation.text.toString()
            description = binding.eventDescription.text.toString()
            reminder1Minutes = REMINDER_OFF
            reminder2Minutes = REMINDER_OFF
            reminder3Minutes = REMINDER_OFF
            repeatInterval = 0
            calendarId = LOCAL_CALENDAR_ID
            type = TYPE_EVENT
            source = SOURCE_OMP_CALENDAR
            importId = ""
            timeZone = DateTimeZone.getDefault().id
            color = normalizedColor(mEventColor)
            flags = flags.addBitIf(mIsAllDayEvent, FLAG_ALL_DAY)
        }
        mOriginalStartTS = mEvent.startTS
        mOriginalEndTS = mEvent.endTS
    }

    private fun showEventColorDialog() {
        val dialogBinding = DialogEventColorBinding.inflate(layoutInflater)
        val currentColor = normalizedColor(mEventColor)
        val backgroundColor = getProperBackgroundColor()
        dialogBinding.eventColorCurrent.setFillWithStroke(currentColor, backgroundColor)

        var dialog: AlertDialog? = null
        val labels = listOf(
            R.string.event_color_accent,
            R.string.event_color_success,
            R.string.event_color_warning,
            R.string.event_color_danger,
            R.string.event_color_violet
        )
        val presets = OmpColors.PRESETS
        labels.forEachIndexed { index, labelId ->
            val color = presets.getOrNull(index) ?: return@forEachIndexed
            val itemBinding = ItemColorChoiceBinding.inflate(
                layoutInflater,
                dialogBinding.eventColorChoices,
                false
            )
            itemBinding.colorChoiceLabel.setText(labelId)
            itemBinding.colorChoiceDot.setFillWithStroke(color, backgroundColor)
            itemBinding.colorChoiceHolder.setOnClickListener {
                mEventColor = color
                updateEventColorCircle()
                dialog?.dismiss()
            }
            dialogBinding.eventColorChoices.addView(itemBinding.root)
        }

        val customBinding = ItemColorChoiceBinding.inflate(
            layoutInflater,
            dialogBinding.eventColorChoices,
            false
        )
        customBinding.colorChoiceLabel.setText(R.string.event_color_custom)
        customBinding.colorChoiceDot.setFillWithStroke(currentColor, backgroundColor)
        customBinding.colorChoiceHolder.setOnClickListener {
            dialog?.dismiss()
            showCustomEventColorDialog()
        }
        dialogBinding.eventColorChoices.addView(customBinding.root)

        getAlertDialogBuilder()
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                setupDialogStuff(dialogBinding.root, this, R.string.event_color) { alertDialog ->
                    dialog = alertDialog
                }
            }
    }

    private fun showCustomEventColorDialog() {
        val hexBinding = DialogEventColorHexBinding.inflate(layoutInflater)
        val currentColor = normalizedColor(mEventColor)
        val backgroundColor = getProperBackgroundColor()
        val textColor = getProperTextColor()
        val initialHex = OmpColors.toHex(currentColor).lowercase()
        hexBinding.eventColorHexInput.setText(initialHex)
        hexBinding.eventColorHexInput.setSelection(initialHex.length)

        getAlertDialogBuilder()
            .setPositiveButton(org.fossify.commons.R.string.ok, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .apply {
                setupDialogStuff(hexBinding.root, this, R.string.event_color_hex_title) { alertDialog ->
                    val okButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    fun validate() {
                        val parsed = OmpColors.parseHex(hexBinding.eventColorHexInput.text.toString())
                        val valid = parsed != null
                        hexBinding.eventColorHexError.beVisibleIf(!valid)
                        if (parsed != null) {
                            hexBinding.eventColorHexPreview.setFillWithStroke(parsed, backgroundColor)
                        } else {
                            hexBinding.eventColorHexPreview.setFillWithStroke(backgroundColor, textColor)
                        }
                        okButton?.isEnabled = valid
                    }

                    hexBinding.eventColorHexInput.onTextChangeListener {
                        validate()
                    }
                    validate()

                    okButton?.setOnClickListener {
                        val parsed = OmpColors.parseHex(
                            hexBinding.eventColorHexInput.text.toString()
                        ) ?: return@setOnClickListener
                        mEventColor = parsed
                        updateEventColorCircle()
                        alertDialog.dismiss()
                    }
                }
            }
    }

    private fun updateEventColorCircle() {
        binding.eventColor.setFillWithStroke(
            normalizedColor(mEventColor),
            getProperBackgroundColor()
        )
    }

    private fun resetTime() {
        if (!mIsAllDayEvent && mEventEndDateTime.isBefore(mEventStartDateTime) &&
            mEventStartDateTime.dayOfMonth() == mEventEndDateTime.dayOfMonth() &&
            mEventStartDateTime.monthOfYear() == mEventEndDateTime.monthOfYear()
        ) {
            mEventEndDateTime = mEventEndDateTime.withTime(
                mEventStartDateTime.hourOfDay,
                mEventStartDateTime.minuteOfHour,
                mEventStartDateTime.secondOfMinute,
                0
            )
            updateEndTimeText()
            checkStartEndValidity()
        }
    }

    private fun toggleAllDay(isAllDay: Boolean) {
        hideKeyboard()

        // when converting from all-day to timed for the first time,
        // set default start time and duration to avoid spanning into next day
        if (!isAllDay && mEvent.getIsAllDay() && !mConvertedFromOriginalAllDay) {
            val defaultStartTS =
                getNewEventTimestampFromCode(Formatter.getDayCodeFromDateTime(mEventStartDateTime))
            val defaultStartTime = Formatter.getDateTimeFromTS(defaultStartTS)
            val defaultDurationMinutes = config.defaultDuration
            val endTime = defaultStartTime.plusMinutes(defaultDurationMinutes)

            mEventStartDateTime = mEventStartDateTime.withTime(
                defaultStartTime.hourOfDay,
                defaultStartTime.minuteOfHour,
                0,
                0
            )
            mEventEndDateTime = mEventEndDateTime.withTime(
                endTime.hourOfDay,
                endTime.minuteOfHour,
                0,
                0
            )

            mConvertedFromOriginalAllDay = true
            updateStartTexts()
            updateEndTexts()
        }

        mIsAllDayEvent = isAllDay
        updateTimeVisibility()
        resetTime()
    }

    private fun deleteEvent() {
        val eventId = mEvent.id ?: return
        val title = mEvent.title.ifEmpty { binding.eventTitle.text.toString() }
        val dialog = getAlertDialogBuilder()
            .setTitle(R.string.delete_event)
            .setMessage(getString(R.string.delete_event_confirmation, title))
            .setPositiveButton(R.string.delete_event_confirm, null)
            .setNegativeButton(org.fossify.commons.R.string.cancel, null)
            .show()

        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.apply {
            setTextColor(resources.getColor(R.color.red_text))
            setOnClickListener {
                dialog.dismiss()
                ensureBackgroundThread {
                    val deleted = eventsHelper.deleteEventWithResult(eventId)
                    runOnUiThread {
                        if (deleted) {
                            hideKeyboard()
                            finish()
                        } else {
                            toast(R.string.event_delete_failed)
                        }
                    }
                }
            }
        }
    }

    private fun saveCurrentEvent() {
        val newTitle = binding.eventTitle.text.toString().trim()
        if (newTitle.isEmpty()) {
            toast(R.string.title_empty)
            binding.eventTitle.requestFocus()
            return
        }

        if (mIsAllDayEvent) {
            val startDay = mEventStartDateTime.withTimeAtStartOfDay()
            val endDay = mEventEndDateTime.withTimeAtStartOfDay()
            if (endDay.isBefore(startDay)) {
                toast(R.string.end_before_start)
                return
            }
        }

        val (newStartTS, newEndTS) = getStartEndTimes()
        if (!mIsAllDayEvent && newEndTS <= newStartTS) {
            toast(R.string.end_before_start)
            return
        }

        val newColor = normalizedColor(mEventColor)
        mEvent.apply {
            startTS = newStartTS
            endTS = newEndTS
            title = newTitle
            location = binding.eventLocation.text.toString()
            description = binding.eventDescription.text.toString()
            reminder1Minutes = REMINDER_OFF
            reminder2Minutes = REMINDER_OFF
            reminder3Minutes = REMINDER_OFF
            repeatInterval = 0
            repeatRule = 0
            repeatLimit = 0L
            repetitionExceptions = emptyList()
            attendees = emptyList()
            calendarId = LOCAL_CALENDAR_ID
            type = TYPE_EVENT
            source = SOURCE_OMP_CALENDAR
            importId = if (id == null) "" else importId
            timeZone = DateTimeZone.getDefault().id
            flags = flags.addBitIf(mIsAllDayEvent, FLAG_ALL_DAY)
            color = newColor
            lastUpdated = System.currentTimeMillis()
        }

        if (mEvent.id == null) {
            ensureBackgroundThread {
                eventsHelper.insertEvent(mEvent, addToCalDAV = false, showToasts = true) {
                    runOnUiThread {
                        hideKeyboard()
                        finish()
                    }
                }
            }
        } else {
            ensureBackgroundThread {
                eventsHelper.updateEvent(mEvent, updateAtCalDAV = false, showToasts = true) {
                    runOnUiThread {
                        hideKeyboard()
                        finish()
                    }
                }
            }
        }
    }

    private fun updateStartTexts() {
        updateStartDateText()
        updateStartTimeText()
    }

    private fun updateStartDateText() {
        binding.eventStartDate.text = Formatter.getDate(this, mEventStartDateTime)
        checkStartEndValidity()
    }

    private fun updateStartTimeText() {
        binding.eventStartTime.text = Formatter.getTime(this, mEventStartDateTime)
        checkStartEndValidity()
    }

    private fun updateEndTexts() {
        updateEndDateText()
        updateEndTimeText()
    }

    private fun updateEndDateText() {
        binding.eventEndDate.text = Formatter.getDate(this, mEventEndDateTime)
        checkStartEndValidity()
    }

    private fun updateEndTimeText() {
        binding.eventEndTime.text = Formatter.getTime(this, mEventEndDateTime)
        checkStartEndValidity()
    }

    private fun checkStartEndValidity() {
        val invalid = if (mIsAllDayEvent) {
            mEventEndDateTime.withTimeAtStartOfDay()
                .isBefore(mEventStartDateTime.withTimeAtStartOfDay())
        } else {
            !mEventEndDateTime.isAfter(mEventStartDateTime)
        }
        val textColor = if (invalid) {
            resources.getColor(R.color.red_text)
        } else {
            getProperTextColor()
        }

        binding.eventEndDate.setTextColor(textColor)
        binding.eventEndTime.setTextColor(textColor)
    }

    private fun setupStartDate() {
        hideKeyboard()
        val datePicker = DatePickerDialog(
            this,
            getDatePickerDialogTheme(),
            startDateSetListener,
            mEventStartDateTime.year,
            mEventStartDateTime.monthOfYear - 1,
            mEventStartDateTime.dayOfMonth
        )

        datePicker.datePicker.firstDayOfWeek = getJavaDayOfWeekFromISO(config.firstDayOfWeek)
        datePicker.show()
    }

    private fun setupStartTime() {
        hideKeyboard()
        if (isDynamicTheme()) {
            val timeFormat = if (config.use24HourFormat) {
                TimeFormat.CLOCK_24H
            } else {
                TimeFormat.CLOCK_12H
            }

            val timePicker = MaterialTimePicker.Builder()
                .setTimeFormat(timeFormat)
                .setHour(mEventStartDateTime.hourOfDay)
                .setMinute(mEventStartDateTime.minuteOfHour)
                .setInputMode(INPUT_MODE_CLOCK)
                .build()

            timePicker.addOnPositiveButtonClickListener {
                timeSet(timePicker.hour, timePicker.minute, true)
            }

            timePicker.show(supportFragmentManager, "")
        } else {
            TimePickerDialog(
                this,
                getTimePickerDialogTheme(),
                startTimeSetListener,
                mEventStartDateTime.hourOfDay,
                mEventStartDateTime.minuteOfHour,
                config.use24HourFormat
            ).show()
        }
    }

    private fun setupEndDate() {
        hideKeyboard()
        val datePicker = DatePickerDialog(
            this,
            getDatePickerDialogTheme(),
            endDateSetListener,
            mEventEndDateTime.year,
            mEventEndDateTime.monthOfYear - 1,
            mEventEndDateTime.dayOfMonth
        )

        datePicker.datePicker.firstDayOfWeek = getJavaDayOfWeekFromISO(config.firstDayOfWeek)
        datePicker.show()
    }

    private fun setupEndTime() {
        hideKeyboard()
        if (isDynamicTheme()) {
            val timeFormat = if (config.use24HourFormat) {
                TimeFormat.CLOCK_24H
            } else {
                TimeFormat.CLOCK_12H
            }

            val timePicker = MaterialTimePicker.Builder()
                .setTimeFormat(timeFormat)
                .setHour(mEventEndDateTime.hourOfDay)
                .setMinute(mEventEndDateTime.minuteOfHour)
                .setInputMode(INPUT_MODE_CLOCK)
                .build()

            timePicker.addOnPositiveButtonClickListener {
                timeSet(timePicker.hour, timePicker.minute, false)
            }

            timePicker.show(supportFragmentManager, "")
        } else {
            TimePickerDialog(
                this,
                getTimePickerDialogTheme(),
                endTimeSetListener,
                mEventEndDateTime.hourOfDay,
                mEventEndDateTime.minuteOfHour,
                config.use24HourFormat
            ).show()
        }
    }

    private val startDateSetListener =
        DatePickerDialog.OnDateSetListener { _, year, monthOfYear, dayOfMonth ->
            dateSet(year, monthOfYear, dayOfMonth, true)
        }

    private val startTimeSetListener =
        TimePickerDialog.OnTimeSetListener { _, hourOfDay, minute ->
            timeSet(hourOfDay, minute, true)
        }

    private val endDateSetListener =
        DatePickerDialog.OnDateSetListener { _, year, monthOfYear, dayOfMonth ->
            dateSet(year, monthOfYear, dayOfMonth, false)
        }

    private val endTimeSetListener = TimePickerDialog.OnTimeSetListener { _, hourOfDay, minute ->
        timeSet(hourOfDay, minute, false)
    }

    private fun dateSet(year: Int, month: Int, day: Int, isStart: Boolean) {
        if (isStart) {
            val diff = mEventEndDateTime.seconds() - mEventStartDateTime.seconds()

            mEventStartDateTime = mEventStartDateTime.withDate(year, month + 1, day)
            updateStartDateText()

            mEventEndDateTime = mEventStartDateTime.plusSeconds(diff.toInt())
            updateEndTexts()
        } else {
            mEventEndDateTime = mEventEndDateTime.withDate(year, month + 1, day)
            updateEndDateText()
        }
    }

    private fun timeSet(hours: Int, minutes: Int, isStart: Boolean) {
        try {
            if (isStart) {
                val diff = mEventEndDateTime.seconds() - mEventStartDateTime.seconds()

                mEventStartDateTime =
                    mEventStartDateTime.withHourOfDay(hours).withMinuteOfHour(minutes)
                updateStartTimeText()

                mEventEndDateTime = mEventStartDateTime.plusSeconds(diff.toInt())
                updateEndTexts()
            } else {
                mEventEndDateTime = mEventEndDateTime.withHourOfDay(hours).withMinuteOfHour(minutes)
                updateEndTimeText()
            }
        } catch (e: Exception) {
            timeSet(hours + 1, minutes, isStart)
        }
    }

    private fun updateActionBarTitle() {
        binding.eventToolbar.title = if (mIsNewEvent) {
            getString(R.string.new_event)
        } else {
            getString(R.string.edit_event)
        }
    }
}
