package com.deep.dive.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.deep.dive.R
import com.deep.dive.agent.AgentSessionSnapshot
import com.deep.dive.core.AgentState

/**
 * Compact native View card displayed near the top of the screen over other apps.
 * Displays the official DeepDive mascot logo before "DeepDive <State>".
 */
class FloatingAgentView(
    context: Context,
    private val onStopClicked: () -> Unit,
    private val onDismissClicked: () -> Unit,
    private val onCancelConfirmationClicked: () -> Unit
) : LinearLayout(context) {

    private val logoView: ImageView
    private val stateText: TextView
    private val detailText: TextView
    private val stopButton: TextView
    private val confirmRow: LinearLayout
    private val confirmText: TextView
    private val cancelConfirmButton: TextView

    init {
        orientation = VERTICAL
        val padH = dp(14)
        val padV = dp(10)
        setPadding(padH, padV, padH, padV)

        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#F2222735"))
            setStroke(dp(1), Color.parseColor("#383D4B"))
        }
        elevation = dp(2).toFloat()

        // Main horizontal row
        val mainRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        // Official DeepDive mascot logo replacing the previous status dot
        logoView = ImageView(context).apply {
            val size = dp(30)
            layoutParams = LayoutParams(size, size).apply {
                marginEnd = dp(10)
            }
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            setImageResource(R.drawable.deepdive_logo)
            contentDescription = "DeepDive logo"
        }

        val textColumn = LinearLayout(context).apply {
            orientation = VERTICAL
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(10)
            }
        }

        val titleRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val interRegular = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.inter_regular)
        val interSemiBold = androidx.core.content.res.ResourcesCompat.getFont(context, R.font.inter_semibold)

        val brandText = TextView(context).apply {
            text = "DeepDive"
            setTextColor(Color.parseColor("#E4E3EA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = interSemiBold ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(6)
            }
        }

        stateText = TextView(context).apply {
            text = "Listening"
            setTextColor(Color.parseColor("#A9A6C5"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = interSemiBold ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        titleRow.addView(brandText)
        titleRow.addView(stateText)

        detailText = TextView(context).apply {
            text = "Ready for voice command"
            setTextColor(Color.parseColor("#A9ACBC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = interRegular
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(2), 0, 0)
        }

        textColumn.addView(titleRow)
        textColumn.addView(detailText)

        stopButton = TextView(context).apply {
            text = "STOP"
            setTextColor(Color.parseColor("#E4E3EA"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = interSemiBold ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor("#342428"))
                setStroke(dp(1), Color.parseColor("#B9858B"))
            }
            setOnClickListener { onStopClicked() }
        }

        val dismissButton = TextView(context).apply {
            text = "×"
            setTextColor(Color.parseColor("#A9ACBC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setPadding(dp(10), dp(2), dp(4), dp(2))
            contentDescription = "Hide floating card without stopping agent"
            setOnClickListener { onDismissClicked() }
        }

        mainRow.addView(logoView)
        mainRow.addView(textColumn)
        mainRow.addView(stopButton)
        mainRow.addView(dismissButton)
        addView(mainRow)

        // Optional 3-second countdown confirmation row
        confirmRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(0, dp(8), 0, 0)
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        }

        confirmText = TextView(context).apply {
            setTextColor(Color.parseColor("#B8A98C"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = interRegular
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }

        cancelConfirmButton = TextView(context).apply {
            text = "CANCEL"
            setTextColor(Color.parseColor("#171A24"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = interSemiBold ?: Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(8).toFloat()
                setColor(Color.parseColor("#B8A98C"))
            }
            setOnClickListener { onCancelConfirmationClicked() }
        }

        confirmRow.addView(confirmText)
        confirmRow.addView(cancelConfirmButton)
        addView(confirmRow)
    }

    fun render(snapshot: AgentSessionSnapshot) {
        val (label, accentHex) = when (snapshot.agentState) {
            AgentState.OFF -> "Off" to "#7F8494"
            AgentState.STARTING -> "Starting" to "#929FC5"
            AgentState.LISTENING -> "Listening" to "#A9A6C5"
            AgentState.PROCESSING -> "Processing" to "#929FC5"
            AgentState.EXECUTING -> "Executing" to "#91A99B"
            AgentState.SPEAKING -> "Speaking" to "#91A99B"
            AgentState.ERROR -> "Error" to "#B9858B"
        }

        stateText.text = label
        stateText.setTextColor(Color.parseColor(accentHex))

        val message = when (snapshot.agentState) {
            AgentState.LISTENING -> when {
                snapshot.partialTranscript.isNotBlank() -> "\"${snapshot.partialTranscript}\""
                snapshot.lastCommand.isNotBlank() -> "\"${snapshot.lastCommand}\""
                else -> "Listening for command..."
            }
            AgentState.PROCESSING -> "Understanding: \"${snapshot.lastCommand}\""
            AgentState.EXECUTING -> snapshot.currentTask.ifBlank { "Executing action..." }
            AgentState.SPEAKING -> snapshot.lastResponse.ifBlank { "Speaking response..." }
            AgentState.ERROR -> snapshot.errorMessage ?: "An error occurred"
            AgentState.STARTING -> "Starting voice session..."
            AgentState.OFF -> "Agent stopped"
        }
        detailText.text = message

        val pending = snapshot.pendingConfirmation
        if (pending != null) {
            confirmRow.visibility = View.VISIBLE
            confirmText.text = "${pending.description} in ${pending.secondsRemaining}s..."
        } else {
            confirmRow.visibility = View.GONE
        }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()
}
