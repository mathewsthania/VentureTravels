package com.example.venturetravels

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.core.view.MenuHost
import androidx.core.view.MenuProvider
import androidx.lifecycle.Lifecycle
import com.example.venturetravels.i18n.LanguageManager
import com.example.venturetravels.i18n.LanguageUi

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        // Apply saved locale before any UI inflates
        LanguageManager.applySavedLanguage(this)

        // Auto-inject the Language menu into all ComponentActivity screens
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                if (activity is ComponentActivity && activity is MenuHost) {
                    (activity as MenuHost).addMenuProvider(object : MenuProvider {
                        override fun onCreateMenu(menu: android.view.Menu, inflater: android.view.MenuInflater) {
                            inflater.inflate(R.menu.menu_language, menu)
                        }
                        override fun onMenuItemSelected(item: android.view.MenuItem): Boolean {
                            return if (item.itemId == R.id.action_language) {
                                LanguageUi.show(activity)
                                true
                            } else false
                        }
                    }, activity, Lifecycle.State.RESUMED)
                }
            }
            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }
}