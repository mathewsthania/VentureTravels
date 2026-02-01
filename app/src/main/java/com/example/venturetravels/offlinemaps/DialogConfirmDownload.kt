package com.example.venturetravels.offlinemaps

import android.app.Dialog
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import com.example.venturetravels.R

class DialogConfirmDownload (
    private val city: String,
    private val country: String,
    private val onConfirm: (Boolean) -> Unit
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = Dialog(requireContext())
        val view = LayoutInflater.from(context).inflate(
            R.layout.dialog_confirm_download,
            null
        )

        dialog.setContentView(view)

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        // SET CITY + COUNTRY
        view.findViewById<TextView>(R.id.dialogTitle).text = "Download $city?"
        view.findViewById<TextView>(R.id.dialogMessage).text =
            "Would you like to download $city, $country for offline use?"

        val btnYes = view.findViewById<Button>(R.id.btnYes)
        val btnCancel = view.findViewById<Button>(R.id.btnCancel)

        // YES → download
        btnYes.setOnClickListener {
            onConfirm(true)
            dismiss()
        }

        // CANCEL → do nothing
        btnCancel.setOnClickListener {
            onConfirm(false)
            dismiss()
        }

        return dialog
    }
}
