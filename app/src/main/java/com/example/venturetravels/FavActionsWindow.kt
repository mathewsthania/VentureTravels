package com.example.venturetravels

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.PopupWindow
import com.example.venturetravels.R

class FavActionsWindow(
    private val ctx: Context,
    private val anchor: View, // usually the BottomNavigationView or the heart item view
    private val onPlanTrip: () -> Unit,
    private val onGuide: () -> Unit
) {

    private var popup: PopupWindow? = null

    fun show() {
        if (popup?.isShowing == true) return

        val content = LayoutInflater.from(ctx).inflate(R.layout.popup_heart_actions, null, false)

        // wire up your two image "buttons"
        content.findViewById<ImageView>(R.id.btnPlan).setOnClickListener {
            dismiss(); onPlanTrip()
        }
        content.findViewById<ImageView>(R.id.btnGuide).setOnClickListener {
            dismiss(); onGuide()
        }

        popup = PopupWindow(content,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            true /* focusable: so back press/outside dismiss works */).apply {

            // visuals
            isOutsideTouchable = true
            elevation = 16f
            setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))

            content.measure(
                View.MeasureSpec.UNSPECIFIED,
                View.MeasureSpec.UNSPECIFIED
            )
            val yOffset = anchor.height + 20  // a little lift above the bar
            showAtLocation(anchor, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, yOffset)
        }
    }

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }
}
