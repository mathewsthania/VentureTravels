package com.example.venturetravels

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import com.example.venturetravels.R
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import kotlin.math.roundToInt

class HeartQuickActions(
    private val context: Context,
    private val bottomNav: BottomNavigationView
) {
    private var popup: PopupWindow? = null

    fun isShowing(): Boolean = popup?.isShowing == true

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }

    fun toggle(onPlanTrip: () -> Unit) {
        if (isShowing()) {
            dismiss()
            return
        }
        show(onPlanTrip)
    }

    private fun show(onPlanTrip: () -> Unit) {
        val view = LayoutInflater.from(context)
            .inflate(R.layout.popup_heart_actions, null, false)

        val btnPlan = view.findViewById<MaterialButton>(R.id.btnPlan)

        val pw = PopupWindow(
            view,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            isOutsideTouchable = true
            setBackgroundDrawable(ColorDrawable(0x00000000))
            elevation = 24f
        }
        popup = pw

        btnPlan.setOnClickListener {
            dismiss()
            onPlanTrip()
        }

        // Position popup above nav bar, centered
        val yOffset = bottomNav.height + dp(8f)
        pw.contentView.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )

        pw.showAtLocation(
            bottomNav,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
            0,
            yOffset
        )
    }

    private fun dp(v: Float): Int =
        (v * context.resources.displayMetrics.density).roundToInt()
}
