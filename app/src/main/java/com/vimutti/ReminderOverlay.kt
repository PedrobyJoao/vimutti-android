package com.vimutti

import android.annotation.SuppressLint
import android.content.Context
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/** The reminder's presentation, independent of its timing rules. */
@SuppressLint("ViewConstructor") // Created in code, never from XML.
class ReminderOverlay(context: Context, message: String) :
    FrameLayout(context) {
    private val font = resources.getFont(R.font.dm_sans)
    val messageView = TextView(context).apply {
        text = message
        typeface = font
        gravity = Gravity.CENTER
        setTextColor(context.getColor(R.color.reminder_ink))
        includeFontPadding = false
        setLineSpacing(0f, 1.3f)
    }
    val dismissButton = actionButton(R.string.reminder_dismiss)
    val postponeButton = actionButton(R.string.reminder_postpone)

    fun renderActions(
        postponeSeconds: Long?, canPostpone: Boolean,
        dismissSeconds: Long, canDismiss: Boolean,
    ) {
        postponeButton.visibility = if (postponeSeconds == null) GONE else VISIBLE
        postponeButton.updateLabel(
            postponeSeconds ?: 0, R.string.reminder_postpone, R.string.reminder_postpone_countdown,
        )
        dismissButton.updateLabel(
            dismissSeconds, R.string.reminder_dismiss, R.string.reminder_dismiss_countdown,
        )
        postponeButton.isEnabled = canPostpone
        dismissButton.isEnabled = canDismiss
    }

    private fun Button.updateLabel(seconds: Long, plain: Int, countdown: Int) {
        val action = context.getString(plain)
        val showMinutes = seconds > 60
        val minutes = seconds / 60
        val remainingSeconds = if (showMinutes) seconds % 60 else seconds
        val label = when {
            showMinutes -> context.getString(
                R.string.reminder_long_countdown, action, minutes, remainingSeconds,
            )
            seconds > 0 -> context.getString(countdown, seconds)
            else -> action
        }
        val description = if (seconds > 0) {
            val duration = if (showMinutes) {
                val spokenMinutes = resources.getQuantityString(
                    R.plurals.reminder_countdown_minutes, minutes.toInt(), minutes,
                )
                if (remainingSeconds == 0L) spokenMinutes else context.getString(
                    R.string.reminder_countdown_minutes_and_seconds, spokenMinutes, spokenSeconds(remainingSeconds),
                )
            } else spokenSeconds(seconds)
            context.getString(R.string.reminder_countdown_accessibility, action, duration)
        } else null
        // The service checks more often than the displayed seconds change.
        if (!TextUtils.equals(text, label)) text = label
        if (!TextUtils.equals(contentDescription, description)) contentDescription = description
    }

    private fun spokenSeconds(seconds: Long) =
        resources.getQuantityString(R.plurals.reminder_countdown_seconds, seconds.toInt(), seconds)

    private fun actionButton(label: Int) = Button(context).apply {
        setText(label)
        typeface = font
        textSize = ReminderConfig.DISMISS_TEXT_SP
        isAllCaps = false
        isEnabled = false
        gravity = Gravity.CENTER
        minWidth = 0
        minimumWidth = 0
        minHeight = dp(48)
        minimumHeight = dp(48)
        setPadding(dp(20), dp(12), dp(20), dp(12))
        backgroundTintList = null
        setBackgroundResource(R.drawable.reminder_button)
        setTextColor(context.getColorStateList(
            R.color.reminder_button_text,
        ))
        stateListAnimator = null
    }
    private val messageScroll = ScrollView(context).apply {
        isFillViewport = true
        isVerticalScrollBarEnabled = false
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(messageView, LinearLayout.LayoutParams(-1, -2))
        })
    }
    private val actions = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(postponeButton, LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(8)
        })
        addView(dismissButton, LinearLayout.LayoutParams(-1, -2))
    }
    private val actionScroll = ScrollView(context).apply {
        addView(actions)
    }

    init {
        setBackgroundResource(R.drawable.reminder_background)
        isClickable = true
        isFocusableInTouchMode = true
        addView(messageScroll, LayoutParams(-1, -1, Gravity.CENTER))
        addView(actionScroll, LayoutParams(
            -2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        ))
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = (MeasureSpec.getSize(widthSpec) -
            paddingLeft - paddingRight).coerceAtLeast(0)
        val height = (MeasureSpec.getSize(heightSpec) -
            paddingTop - paddingBottom).coerceAtLeast(0)
        val side = maxOf(dp(24), (width * 0.08f).roundToInt())
            .coerceAtMost(width / 4)
        val textWidth = width - side * 2

        val actionParams = actionScroll.layoutParams as LayoutParams
        actionParams.width = minOf(textWidth, dp(320))
        // Keep the standard padding on wider buttons, but give large labels
        // more room to wrap in narrow, inset windows.
        val labelPadding = minOf(dp(20), actionParams.width / 12)
        postponeButton.setLabelPadding(labelPadding)
        dismissButton.setLabelPadding(labelPadding)
        actions.measure(
            MeasureSpec.makeMeasureSpec(actionParams.width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED),
        )
        // Make room for the natural button heights (including wrapped text).
        // Only in exceptionally short windows do the controls need to scroll too.
        val messageMinimum = (height - actions.measuredHeight).coerceIn(dp(24), dp(48))
            .coerceAtMost(height / 3)
        actionParams.height = minOf(actions.measuredHeight, height - messageMinimum)
        val spare = height - messageMinimum - actionParams.height
        val gap = minOf(dp(24), spare / 2)
        actionParams.bottomMargin = minOf(
            maxOf(dp(24), (height * 0.06f).roundToInt()), spare - gap,
        )
        val footerSpace = actionParams.height + actionParams.bottomMargin + gap
        val centeredHeight = height - footerSpace * 2
        val scrollParams = messageScroll.layoutParams as LayoutParams
        scrollParams.leftMargin = side
        scrollParams.rightMargin = side
        // Reserve equal space above and below, so the footer never
        // shifts the message away from the screen's true center.
        // On short screens, prioritize readable, scrollable content.
        scrollParams.height = if (centeredHeight >= dp(96)) {
            scrollParams.gravity = Gravity.CENTER
            centeredHeight
        } else {
            scrollParams.gravity = Gravity.TOP
            (height - footerSpace).coerceAtLeast(0)
        }
        fitMessage(textWidth)
        super.onMeasure(widthSpec, heightSpec)
    }

    private fun Button.setLabelPadding(horizontal: Int) {
        if (paddingLeft != horizontal || paddingRight != horizontal) {
            setPadding(horizontal, paddingTop, horizontal, paddingBottom)
        }
    }

    private fun fitMessage(width: Int) {
        val metrics = resources.displayMetrics
        val baseSp = (width / metrics.density * 0.08f)
            .coerceIn(24f, ReminderConfig.MESSAGE_MAX_TEXT_SP)
        val minSp = maxOf(
            ReminderConfig.MESSAGE_MIN_TEXT_SP, baseSp * 0.60f,
        )
        val paint = TextPaint(messageView.paint).apply {
            textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, baseSp, metrics,
            )
        }
        val longestLine = messageView.text.split('\n').maxOf {
            paint.measureText(it)
        }
        val scale = if (longestLine > 0) width / longestLine else 1f
        val size = (baseSp * scale).coerceIn(minSp, baseSp)
        // SP preserves system font scaling. Long messages wrap and
        // can scroll rather than shrinking below the readable floor.
        val pixels = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size, metrics)
        if (messageView.textSize != pixels) messageView.setTextSize(TypedValue.COMPLEX_UNIT_PX, pixels)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).roundToInt()
}
