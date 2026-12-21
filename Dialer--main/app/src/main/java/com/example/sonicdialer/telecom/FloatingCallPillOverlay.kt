package com.example.sonicdialer.telecom

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.R
import com.example.sonicdialer.sonicdialer.ui.call.InCallActivity
import com.example.sonicdialer.util.PhoneNumberUtils
import kotlin.math.abs
import kotlin.math.hypot

object DustbinHitboxMath {
  fun isOverDustbin(
    pillCenterX: Float,
    pillCenterY: Float,
    dustbinCenterX: Float,
    dustbinCenterY: Float,
    radiusPx: Float
  ): Boolean {
    if (radiusPx <= 0f) return false
    return hypot(pillCenterX - dustbinCenterX, pillCenterY - dustbinCenterY) <= radiusPx
  }

  fun isOverDustbin(
    pillCenterX: Float,
    pillCenterY: Float,
    screenWidthPx: Int,
    screenHeightPx: Int
  ): Boolean {
    if (screenWidthPx <= 0 || screenHeightPx <= 0) return false
    val dustbinX = screenWidthPx * 0.5f
    val dustbinY = screenHeightPx * 0.86f
    val radius = (screenWidthPx * 0.22f).coerceAtLeast(140f)
    return isOverDustbin(pillCenterX, pillCenterY, dustbinX, dustbinY, radius)
  }
}

/**
 * Lightweight native WindowManager Dynamic Island-style call pill (<1 MB RAM).
 * Dynamically reflects active SonicThemeConfig colors, corner radius, and transparency.
 */
class FloatingCallPillOverlay(
  private val context: Context,
  private val onAnswer: () -> Unit,
  private val onDecline: () -> Unit,
  private val onToggleMute: () -> Unit,
  private val onToggleSpeaker: () -> Unit,
  private val onEndCall: () -> Unit,
  private val onExpandedChanged: (Boolean) -> Unit = {},
  private val onDismissToDustbin: () -> Unit = {}
) {
  private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
  private var containerView: LinearLayout? = null
  private var phoneIconView: ImageView? = null
  private var titleView: TextView? = null
  private var timerView: TextView? = null
  private var statusDot: View? = null
  private var incomingActionsRow: LinearLayout? = null
  private var answerPillView: TextView? = null
  private var declinePillView: TextView? = null
  private var endBtn: TextView? = null
  private var expandedActionsRow: LinearLayout? = null
  private var muteActionBtn: TextView? = null
  private var speakerActionBtn: TextView? = null
  private var fullScreenActionBtn: TextView? = null
  private var layoutParams: WindowManager.LayoutParams? = null
  private var dustbinView: TextView? = null
  private var dustbinLayoutParams: WindowManager.LayoutParams? = null

  private var isExpanded: Boolean = false
  private var currentIsRinging: Boolean = false
  private var currentDeclineColorInt: Int = Color.parseColor("#D32F2F")

  fun update(
    shouldShow: Boolean,
    isRinging: Boolean,
    callerLabel: String,
    statusOrDuration: String,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    desiredExpanded: Boolean = isExpanded,
    pillBgArgb: Long = 0xFF0A0C0EL,
    pillAccentArgb: Long = 0xFF00C853L,
    declineColorArgb: Long = 0xFFD32F2FL,
    cornerRadiusDp: Int = 28,
    alpha: Float = 0.96f
  ) {
    if (!shouldShow || !Settings.canDrawOverlays(context) || windowManager == null) {
      dismiss()
      return
    }

    if (containerView == null) {
      attachOverlay()
    }

    val targetExpanded = if (isRinging) false else desiredExpanded
    if (currentIsRinging != isRinging || isExpanded != targetExpanded) {
      currentIsRinging = isRinging
      isExpanded = targetExpanded
      updateWidthForMode(isRinging)
    }

    val density = context.resources.displayMetrics.density
    val accentColorInt = pillAccentArgb.toInt()
    val declineColorInt = declineColorArgb.toInt()
    currentDeclineColorInt = declineColorInt
    val bgWithAlpha = applyAlpha(pillBgArgb.toInt(), alpha)
    val borderWithAlpha = applyAlpha(Color.WHITE, 0.30f)

    (containerView?.background as? GradientDrawable)?.apply {
      setColor(bgWithAlpha)
      cornerRadius = cornerRadiusDp.coerceIn(12, 36) * density
      setStroke((1.2f * density).toInt().coerceAtLeast(1), borderWithAlpha)
    }
    phoneIconView?.setColorFilter(accentColorInt)

    titleView?.text = if (!isRinging && isMuted) "$callerLabel • Muted" else callerLabel
    timerView?.text = statusOrDuration
    timerView?.setTextColor(if (isRinging) Color.parseColor("#B0BEC5") else accentColorInt)

    (statusDot?.background as? GradientDrawable)?.setColor(
      if (isRinging) Color.parseColor("#FFB300") else accentColorInt
    )

    (answerPillView?.background as? GradientDrawable)?.setColor(accentColorInt)
    (declinePillView?.background as? GradientDrawable)?.setColor(declineColorInt)
    (endBtn?.background as? GradientDrawable)?.setColor(declineColorInt)
    fullScreenActionBtn?.setTextColor(accentColorInt)

    incomingActionsRow?.visibility = if (isRinging) View.VISIBLE else View.GONE
    endBtn?.visibility = if (isRinging) View.GONE else View.VISIBLE
    expandedActionsRow?.visibility = if (!isRinging && isExpanded) View.VISIBLE else View.GONE

    muteActionBtn?.apply {
      text = if (isMuted) "Unmute" else "Mute"
      (background as? GradientDrawable)?.setColor(
        if (isMuted) Color.WHITE else Color.parseColor("#1D2025")
      )
      setTextColor(if (isMuted) Color.BLACK else Color.WHITE)
    }

    speakerActionBtn?.apply {
      text = if (isSpeakerOn) "Speaker On" else "Speaker"
      (background as? GradientDrawable)?.setColor(
        if (isSpeakerOn) Color.WHITE else Color.parseColor("#1D2025")
      )
      setTextColor(if (isSpeakerOn) Color.BLACK else Color.WHITE)
    }
  }

  fun dismiss() {
    isExpanded = false
    currentIsRinging = false
    hideDustbin()
    val view = containerView ?: return
    containerView = null
    phoneIconView = null
    titleView = null
    timerView = null
    statusDot = null
    incomingActionsRow = null
    answerPillView = null
    declinePillView = null
    endBtn = null
    expandedActionsRow = null
    muteActionBtn = null
    speakerActionBtn = null
    fullScreenActionBtn = null
    layoutParams = null
    runCatching { windowManager?.removeViewImmediate(view) }
  }

  private fun applyAlpha(colorInt: Int, alpha: Float): Int {
    val a = (alpha.coerceIn(0.4f, 1.0f) * 255).toInt().coerceIn(0, 255)
    return (colorInt and 0x00FFFFFF) or (a shl 24)
  }

  private fun updateWidthForMode(isRinging: Boolean) {
    val wm = windowManager ?: return
    val view = containerView ?: return
    val params = layoutParams ?: return
    val density = context.resources.displayMetrics.density
    val targetWidth = ((if (isRinging || isExpanded) 326 else 284) * density).toInt()
    if (params.width != targetWidth) {
      params.width = targetWidth
      runCatching { wm.updateViewLayout(view, params) }
    }
  }

  @SuppressLint("ClickableViewAccessibility")
  private fun attachOverlay() {
    val wm = windowManager ?: return
    val density = context.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).toInt()

    val root = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      setPadding(dp(12), dp(8), dp(10), dp(8))
      elevation = dp(12).toFloat()
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#F507090B"))
        cornerRadius = dp(26).toFloat()
        setStroke(dp(1), Color.parseColor("#4400C853"))
      }
    }

    val headerRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      )
    }

    val dot = View(context).apply {
      layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
        marginEnd = dp(8)
      }
      background = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor("#00E676"))
      }
    }
    statusDot = dot
    headerRow.addView(dot)

    val phoneIcon = ImageView(context).apply {
      layoutParams = LinearLayout.LayoutParams(dp(16), dp(16)).apply {
        marginEnd = dp(8)
      }
      setImageResource(R.drawable.ic_call_handset)
      setColorFilter(Color.parseColor("#00E676"))
      contentDescription = "Call indicator"
    }
    phoneIconView = phoneIcon
    headerRow.addView(phoneIcon)

    val textCol = LinearLayout(context).apply {
      orientation = LinearLayout.VERTICAL
      layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }
    val nameTv = TextView(context).apply {
      setTextColor(Color.WHITE)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
      typeface = Typeface.DEFAULT_BOLD
      maxLines = 1
      ellipsize = TextUtils.TruncateAt.END
    }
    val timeTv = TextView(context).apply {
      setTextColor(Color.parseColor("#00E676"))
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
      typeface = Typeface.MONOSPACE
      maxLines = 1
    }
    textCol.addView(nameTv)
    textCol.addView(timeTv)
    headerRow.addView(textCol)

    val incomingRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER_VERTICAL
      visibility = View.GONE
    }
    val declinePill = TextView(context).apply {
      text = "Decline"
      setTextColor(Color.WHITE)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      setPadding(dp(11), dp(8), dp(11), dp(8))
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      ).apply { marginStart = dp(8) }
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#D32F2F"))
        cornerRadius = dp(18).toFloat()
      }
      contentDescription = "Decline Call"
      setOnClickListener { onDecline() }
    }
    val answerPill = TextView(context).apply {
      text = "Answer"
      setTextColor(Color.BLACK)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      setPadding(dp(11), dp(8), dp(11), dp(8))
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      ).apply { marginStart = dp(6) }
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#00C853"))
        cornerRadius = dp(18).toFloat()
      }
      contentDescription = "Answer Call"
      setOnClickListener { onAnswer() }
    }
    declinePillView = declinePill
    answerPillView = answerPill
    incomingRow.addView(declinePill)
    incomingRow.addView(answerPill)
    incomingActionsRow = incomingRow
    headerRow.addView(incomingRow)

    val quickEndBtn = TextView(context).apply {
      text = "End"
      setTextColor(Color.WHITE)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      setPadding(dp(12), dp(8), dp(12), dp(8))
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.WRAP_CONTENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      ).apply { marginStart = dp(8) }
      background = GradientDrawable().apply {
        setColor(Color.parseColor("#D32F2F"))
        cornerRadius = dp(18).toFloat()
      }
      contentDescription = "End Call"
      setOnClickListener { onEndCall() }
    }
    endBtn = quickEndBtn
    headerRow.addView(quickEndBtn)
    root.addView(headerRow)

    val expandedRow = LinearLayout(context).apply {
      orientation = LinearLayout.HORIZONTAL
      gravity = Gravity.CENTER
      visibility = View.GONE
      layoutParams = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
      ).apply { topMargin = dp(10) }
    }

    fun makeActionChip(label: String, bgHex: String, textColor: Int, onClick: () -> Unit): TextView {
      return TextView(context).apply {
        text = label
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(dp(10), dp(8), dp(10), dp(8))
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
          marginStart = dp(3)
          marginEnd = dp(3)
        }
        background = GradientDrawable().apply {
          setColor(Color.parseColor(bgHex))
          cornerRadius = dp(16).toFloat()
        }
        setOnClickListener { onClick() }
      }
    }

    val muteBtn = makeActionChip("Mute", "#1D2025", Color.WHITE) { onToggleMute() }
    val speakerBtn = makeActionChip("Speaker", "#1D2025", Color.WHITE) { onToggleSpeaker() }
    val fullScreenBtn = makeActionChip("Full Screen", "#1D2025", Color.parseColor("#00E676")) {
      openInCallActivity()
    }
    expandedRow.addView(muteBtn)
    expandedRow.addView(speakerBtn)
    expandedRow.addView(fullScreenBtn)
    muteActionBtn = muteBtn
    speakerActionBtn = speakerBtn
    fullScreenActionBtn = fullScreenBtn
    expandedActionsRow = expandedRow
    root.addView(expandedRow)

    val params = WindowManager.LayoutParams(
      dp(284),
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT
    ).apply {
      gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
      y = dp(40)
    }

    var startX = 0
    var startY = 0
    var touchX = 0f
    var touchY = 0f
    var dragged = false
    var hoveredDustbin = false

    root.setOnTouchListener { _, event ->
      val dm = context.resources.displayMetrics
      val screenW = dm.widthPixels.toFloat()
      val screenH = dm.heightPixels.toFloat()
      val dustbinCenterX = screenW / 2f
      val dustbinCenterY = screenH - dp(72).toFloat()
      val hitRadius = dp(78).toFloat()

      when (event.actionMasked) {
        MotionEvent.ACTION_DOWN -> {
          startX = params.x
          startY = params.y
          touchX = event.rawX
          touchY = event.rawY
          dragged = false
          hoveredDustbin = false
          true
        }
        MotionEvent.ACTION_MOVE -> {
          val dx = (event.rawX - touchX).toInt()
          val dy = (event.rawY - touchY).toInt()
          if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
            dragged = true
            params.x = startX + dx
            params.y = (startY + dy).coerceAtLeast(dp(16))
            runCatching { wm.updateViewLayout(root, params) }
            if (!currentIsRinging) {
              showDustbin()
              val over = DustbinHitboxMath.isOverDustbin(
                pillCenterX = event.rawX,
                pillCenterY = event.rawY,
                dustbinCenterX = dustbinCenterX,
                dustbinCenterY = dustbinCenterY,
                radiusPx = hitRadius
              )
              if (over != hoveredDustbin) {
                hoveredDustbin = over
                updateDustbinHighlight(over)
              }
            }
          }
          true
        }
        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
          hideDustbin()
          if (dragged && hoveredDustbin && !currentIsRinging) {
            hoveredDustbin = false
            onDismissToDustbin()
            dismiss()
          } else if (!dragged && event.actionMasked == MotionEvent.ACTION_UP) {
            if (currentIsRinging) {
              openInCallActivity()
            } else {
              isExpanded = !isExpanded
              expandedActionsRow?.visibility = if (isExpanded) View.VISIBLE else View.GONE
              updateWidthForMode(currentIsRinging)
              onExpandedChanged(isExpanded)
            }
          }
          true
        }
        else -> false
      }
    }

    runCatching {
      wm.addView(root, params)
      containerView = root
      titleView = nameTv
      timerView = timeTv
      layoutParams = params
    }
  }

  private fun showDustbin() {
    val wm = windowManager ?: return
    if (dustbinView != null) return
    val density = context.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * density).toInt()

    val tv = TextView(context).apply {
      text = "✕  Hide Pill"
      setTextColor(Color.WHITE)
      setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
      typeface = Typeface.DEFAULT_BOLD
      gravity = Gravity.CENTER
      setPadding(dp(18), dp(12), dp(18), dp(12))
      background = GradientDrawable().apply {
        setColor(applyAlpha(Color.parseColor("#10141A"), 0.88f))
        cornerRadius = dp(28).toFloat()
        setStroke(dp(1), applyAlpha(Color.WHITE, 0.35f))
      }
    }
    val dParams = WindowManager.LayoutParams(
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.WRAP_CONTENT,
      WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
      WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
      PixelFormat.TRANSLUCENT
    ).apply {
      gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
      y = dp(48)
    }
    runCatching {
      wm.addView(tv, dParams)
      dustbinView = tv
      dustbinLayoutParams = dParams
    }
  }

  private fun updateDustbinHighlight(highlighted: Boolean) {
    val tv = dustbinView ?: return
    val bg = tv.background as? GradientDrawable ?: return
    val density = context.resources.displayMetrics.density
    if (highlighted) {
      bg.setColor(applyAlpha(currentDeclineColorInt, 0.94f))
      bg.setStroke((2f * density).toInt().coerceAtLeast(2), Color.WHITE)
      tv.scaleX = 1.08f
      tv.scaleY = 1.08f
      tv.text = "Drop to Hide Pill"
    } else {
      bg.setColor(applyAlpha(Color.parseColor("#10141A"), 0.88f))
      bg.setStroke((1f * density).toInt().coerceAtLeast(1), applyAlpha(Color.WHITE, 0.35f))
      tv.scaleX = 1.0f
      tv.scaleY = 1.0f
      tv.text = "✕  Hide Pill"
    }
  }

  private fun hideDustbin() {
    val view = dustbinView ?: return
    dustbinView = null
    dustbinLayoutParams = null
    runCatching { windowManager?.removeViewImmediate(view) }
  }

  private fun openInCallActivity() {
    val intent = Intent(context, InCallActivity::class.java).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
    runCatching { context.startActivity(intent) }
  }

  companion object {
    fun formatStatusText(state: Int, durationSeconds: Long): String {
      return when (state) {
        android.telecom.Call.STATE_RINGING -> "Incoming call"
        android.telecom.Call.STATE_DIALING,
        android.telecom.Call.STATE_CONNECTING,
        android.telecom.Call.STATE_NEW -> "Calling..."
        android.telecom.Call.STATE_HOLDING -> "On hold"
        android.telecom.Call.STATE_DISCONNECTING -> "Ending..."
        android.telecom.Call.STATE_ACTIVE -> PhoneNumberUtils.formatCallTimer(durationSeconds)
        else -> "Active"
      }
    }
  }
}
