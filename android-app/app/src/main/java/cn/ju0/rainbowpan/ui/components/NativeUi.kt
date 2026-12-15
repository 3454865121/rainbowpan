package cn.ju0.rainbowpan.ui.components

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.roundToInt

/** AndroidX native design system: frosted surfaces + spring-pill interactions. */
object NativeUi {
    val ink = Color.rgb(24, 27, 34)
    val muted = Color.rgb(112, 119, 132)
    val faint = Color.rgb(153, 160, 172)
    val blue = Color.rgb(65, 109, 255)
    val cyan = Color.rgb(92, 209, 225)
    val danger = Color.rgb(224, 78, 91)
    val bg = Color.rgb(241, 245, 252)

    fun dp(c: Context, n: Float): Int = (n * c.resources.displayMetrics.density).roundToInt()

    fun rounded(color: Int, radius: Float, strokeColor: Int? = null, strokeDp: Int = 1): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius
            if (strokeColor != null) setStroke(strokeDp, strokeColor)
        }

    fun glass(context: Context, radius: Float = dp(context, 24f).toFloat()): GradientDrawable =
        rounded(Color.argb(225, 255, 255, 255), radius, Color.argb(190, 255, 255, 255))

    fun label(context: Context, text: String, size: Float = 14f, color: Int = ink, bold: Boolean = false): TextView =
        TextView(context).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.CENTER_VERTICAL
            includeFontPadding = false
        }

    fun pill(context: Context, text: String, selected: Boolean = false, primary: Boolean = false,
             onClick: (() -> Unit)? = null): TextView = TextView(context).apply {
        this.text = text
        textSize = 13f
        setTextColor(if (primary || selected) Color.WHITE else ink)
        gravity = Gravity.CENTER
        includeFontPadding = false
        setPadding(dp(context, 17f), dp(context, 10f), dp(context, 17f), dp(context, 10f))
        background = rounded(
            if (primary || selected) blue else Color.argb(185, 255, 255, 255),
            dp(context, 28f).toFloat(),
            if (primary || selected) Color.argb(80, 255, 255, 255) else Color.argb(190, 255, 255, 255)
        )
        elevation = dp(context, 3f).toFloat()
        if (onClick != null) setOnClickListener {
            springScale(this, 0.94f)
            onClick()
        }
        isClickable = onClick != null
    }

    fun button(context: Context, text: String, primary: Boolean = true, onClick: () -> Unit): Button =
        Button(context).apply {
            this.text = text
            isAllCaps = false
            textSize = 14f
            setTextColor(if (primary) Color.WHITE else blue)
            background = rounded(
                if (primary) blue else Color.argb(210, 255, 255, 255),
                dp(context, 18f).toFloat(),
                if (primary) null else Color.argb(220, 255, 255, 255)
            )
            stateListAnimator = null
            elevation = dp(context, 2f).toFloat()
            setOnClickListener {
                springScale(this, 0.96f)
                onClick()
            }
        }

    fun card(context: Context, paddingDp: Int = 16, radiusDp: Int = 24): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(context, paddingDp.toFloat()), dp(context, paddingDp.toFloat()),
            dp(context, paddingDp.toFloat()), dp(context, paddingDp.toFloat()))
        background = glass(context, dp(context, radiusDp.toFloat()).toFloat())
        elevation = dp(context, 4f).toFloat()
        clipToOutline = true
    }

    fun row(context: Context, gravity: Int = Gravity.CENTER_VERTICAL): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
    }

    fun spacer(context: Context, heightDp: Int): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(context, heightDp.toFloat()))
    }

    /** Material spring response to a capsule/card press. */
    fun springScale(view: View, pressedScale: Float = 0.94f) {
        SpringAnimation(view, SpringAnimation.SCALE_X, 1f).apply {
            spring = SpringForce(1f).apply { dampingRatio = 0.48f; stiffness = 540f }
            view.scaleX = pressedScale
            start()
        }
        SpringAnimation(view, SpringAnimation.SCALE_Y, 1f).apply {
            spring = SpringForce(1f).apply { dampingRatio = 0.48f; stiffness = 540f }
            view.scaleY = pressedScale
            start()
        }
    }

    fun applyTopInsets(view: View, baseTopDp: Int = 8) {
        val base = dp(view.context, baseTopDp.toFloat())
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.setPadding(v.paddingLeft, base + top, v.paddingRight, v.paddingBottom)
            insets
        }
        ViewCompat.requestApplyInsets(view)
    }
}
