package com.example.venturetravels.i18n

import android.app.Activity
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.example.venturetravels.R

object LanguageUi {
    fun show(activity: Activity) {
        val labels = arrayOf(
            activity.getString(R.string.language_system),
            activity.getString(R.string.language_english),
            activity.getString(R.string.language_afrikaans),
            activity.getString(R.string.language_french)
        )
        val tags = arrayOf("", "en", "af", "fr")
        AlertDialog.Builder(activity)
            .setTitle(activity.getString(R.string.menu_language))
            .setItems(labels) { d, which ->
                val tag = tags[which]
                LanguageManager.saveLanguage(activity, tag)
                LanguageManager.setLanguage(tag)
                Toast.makeText(activity, activity.getString(R.string.language_updated), Toast.LENGTH_SHORT).show()
                activity.recreate()
                d.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}