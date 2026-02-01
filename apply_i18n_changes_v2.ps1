Param(
    [string]$Root = (Get-Location).Path
)

$ErrorActionPreference = "Stop"

function Ensure-Dir($path) {
    if (-not (Test-Path $path)) {
        New-Item -ItemType Directory -Force -Path $path | Out-Null
    }
}

function Write-Utf8($path, $content) {
    Ensure-Dir ([System.IO.Path]::GetDirectoryName($path))
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $utf8NoBom)
    Write-Host ("Wrote {0}" -f $path)
}

function Add-Line-IfMissing($path, $line) {
    $txt = Get-Content -LiteralPath $path -Raw
    if ($txt -notmatch [regex]::Escape($line)) {
        $nl = if ($txt.EndsWith("`n")) { "" } else { "`r`n" }
        $txt = $txt + $nl + $line + "`r`n"
        Set-Content -LiteralPath $path -Value $txt -Encoding UTF8
        Write-Host ("Appended line to {0}: {1}" -f $path, $line)
    } else {
        Write-Host ("Line already present in {0}" -f $path)
    }
}

# ---- Paths ----
$appKt            = Join-Path $Root "app\src\main\java\com\example\venturetravels\App.kt"
$langMgrKt        = Join-Path $Root "app\src\main\java\com\example\venturetravels\i18n\LanguageManager.kt"
$langUiKt         = Join-Path $Root "app\src\main\java\com\example\venturetravels\i18n\LanguageUi.kt"
$menuXml          = Join-Path $Root "app\src\main\res\menu\menu_language.xml"
$localesXml       = Join-Path $Root "app\src\main\res\xml\locales_config.xml"
$strEnXml         = Join-Path $Root "app\src\main\res\values\strings_language.xml"
$strAfXml         = Join-Path $Root "app\src\main\res\values-af\strings_language.xml"
$strFrXml         = Join-Path $Root "app\src\main\res\values-fr\strings_language.xml"
$manifest         = Join-Path $Root "app\src\main\AndroidManifest.xml"
$gradle           = Join-Path $Root "app\build.gradle"
$fragmentKt       = Join-Path $Root "app\src\main\java\com\example\venturetravels\fragments\CurrencyConverterFragment.kt"

# ---- Create new Kotlin files ----
$appKtContent = @'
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
'@
Write-Utf8 $appKt $appKtContent

$langMgrContent = @'
package com.example.venturetravels.i18n

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LanguageManager {
    private const val PREFS = "language_prefs"
    private const val KEY_LANG = "app_language" // "" = follow system; else "en","af","fr",...

    fun applySavedLanguage(context: Context) {
        val tag = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANG, "") ?: ""
        setLanguage(tag)
    }

    /** tag = "" for system default or BCP-47 tag (e.g., "en","af","fr") */
    fun setLanguage(tag: String) {
        val locales = if (tag.isBlank()) LocaleListCompat.getEmptyLocaleList()
        else LocaleListCompat.forLanguageTags(tag)
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun saveLanguage(context: Context, tag: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANG, tag).apply()
    }
}
'@
Write-Utf8 $langMgrKt $langMgrContent

$langUiContent = @'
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
'@
Write-Utf8 $langUiKt $langUiContent

# ---- Resources ----
$menuXmlContent = @'
<?xml version="1.0" encoding="utf-8"?>
<menu xmlns:android="http://schemas.android.com/apk/res/android">
    <item
        android:id="@+id/action_language"
        android:title="@string/menu_language"
        android:showAsAction="never" />
</menu>
'@
Write-Utf8 $menuXml $menuXmlContent

$localesXmlContent = @'
<?xml version="1.0" encoding="utf-8"?>
<locale-config xmlns:android="http://schemas.android.com/apk/res/android">
    <locale android:name="en"/>
    <locale android:name="af"/>
    <locale android:name="fr"/>
</locale-config>
'@
Write-Utf8 $localesXml $localesXmlContent

$strEn = @'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="menu_language">Language</string>
    <string name="language_system">Use device language</string>
    <string name="language_english">English</string>
    <string name="language_afrikaans">Afrikaans</string>
    <string name="language_french">French</string>
    <string name="language_updated">Language updated</string>

    <string name="text_1_from_1_00_to">1 %1$s = 1.00 %2$s</string>
    <string name="text_1_from_formatamount_perunit_to">1 %1$s = %2$s %3$s</string>

    <string name="toast_conversion_failed">Conversion failed</string>
    <string name="toast_plan_trip_destination_missing">Plan Trip destination missing</string>
    <string name="toast_you_must_be_signed_in">You must be signed in</string>
    <string name="toast_added_to_checklist">Added to checklist</string>
    <string name="toast_failed_e_message">Failed: %1$s</string>
</resources>
'@
Write-Utf8 $strEnXml $strEn

$strAf = @'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="menu_language">Taal</string>
    <string name="language_system">Gebruik toestel se taal</string>
    <string name="language_english">Engels</string>
    <string name="language_afrikaans">Afrikaans</string>
    <string name="language_french">Frans</string>
    <string name="language_updated">Taal opgedateer</string>

    <string name="text_1_from_1_00_to">1 %1$s = 1.00 %2$s</string>
    <string name="text_1_from_formatamount_perunit_to">1 %1$s = %2$s %3$s</string>

    <string name="toast_conversion_failed">Omskakeling het misluk</string>
    <string name="toast_plan_trip_destination_missing">Bestemming vir “Plan Trip” ontbreek</string>
    <string name="toast_you_must_be_signed_in">Jy moet aangemeld wees</string>
    <string name="toast_added_to_checklist">By lys gevoeg</string>
    <string name="toast_failed_e_message">Misluk: %1$s</string>
</resources>
'@
Write-Utf8 $strAfXml $strAf

$strFr = @'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="menu_language">Langue</string>
    <string name="language_system">Utiliser la langue de l’appareil</string>
    <string name="language_english">Anglais</string>
    <string name="language_afrikaans">Afrikaans</string>
    <string name="language_french">Français</string>
    <string name="language_updated">Langue mise à jour</string>

    <string name="text_1_from_1_00_to">1 %1$s = 1,00 %2$s</string>
    <string name="text_1_from_formatamount_perunit_to">1 %1$s = %2$s %3$s</string>

    <string name="toast_conversion_failed">Échec de conversion</string>
    <string name="toast_plan_trip_destination_missing">Destination manquante</string>
    <string name="toast_you_must_be_signed_in">Vous devez être connecté</string>
    <string name="toast_added_to_checklist">Ajouté à la liste</string>
    <string name="toast_failed_e_message">Échec : %1$s</string>
</resources>
'@
Write-Utf8 $strFrXml $strFr

# ---- Modify AndroidManifest.xml ----
if (-not (Test-Path $manifest)) { throw "Manifest not found at $manifest" }
$man = Get-Content -LiteralPath $manifest -Raw
$origMan = $man

# Insert android:name=".App" inside <application ...>
if ($man -notmatch 'android:name="\.App"') {
    $man = $man -replace '(<application\b[^>]*?)>', '$1 android:name=".App">'
}

# Insert android:localeConfig="@xml/locales_config"
if ($man -notmatch 'android:localeConfig="@xml/locales_config"') {
    $man = $man -replace '(<application\b[^>]*?)>', '$1 android:localeConfig="@xml/locales_config">'
}

if ($man -ne $origMan) {
    Set-Content -LiteralPath $manifest -Value $man -Encoding UTF8
    Write-Host ("Updated {0}" -f $manifest)
} else {
    Write-Host ("No changes needed in {0}" -f $manifest)
}

# ---- Modify build.gradle ----
if (-not (Test-Path $gradle)) { throw "Gradle file not found at $gradle" }
$gradleText = Get-Content -LiteralPath $gradle -Raw
if ($gradleText -notmatch "androidx\.appcompat:appcompat:1\.7\.0") {
    $gradleText = $gradleText -replace '(implementation\s+''androidx\.core:core-ktx:[^'']+''\s*)', "`$1`r`n    implementation 'androidx.appcompat:appcompat:1.7.0'"
    Set-Content -LiteralPath $gradle -Value $gradleText -Encoding UTF8
    Write-Host ("Added appcompat dependency to {0}" -f $gradle)
} else {
    Write-Host ("appcompat already present in {0}" -f $gradle)
}

# ---- Modify CurrencyConverterFragment.kt ----
if (Test-Path $fragmentKt) {
    $frag = Get-Content -LiteralPath $fragmentKt -Raw
    $changed = $false

    # Replace "1 $fromCode = 1.00 $toCode"
    $frag2 = $frag -replace 'tvExchangeRateValue\.text\s*=\s*"1\s*\$fromCode\s*=\s*1\.00\s*\$toCode"', 'tvExchangeRateValue.text = getString(R.string.text_1_from_1_00_to, fromCode, toCode)'
    if ($frag2 -ne $frag) { $changed = $true; $frag = $frag2 }

    # Replace "1 $fromCode = ${formatAmount(rateOrNull)} $toCode" ternary-like block
    $frag2 = $frag -replace 'tvExchangeRateValue\.text\s*=\s*if\s*\(rateOrNull\s*!=\s*null\)\s*\r?\n\s*"1\s*\$fromCode\s*=\s*\$\{formatAmount\(rateOrNull\)\}\s*\$toCode"\s*\r?\n\s*else\s*\r?\n\s*"—"', 'tvExchangeRateValue.text = if (rateOrNull != null) getString(R.string.text_1_from_formatamount_perunit_to, fromCode, formatAmount(rateOrNull), toCode) else "—"'
    if ($frag2 -ne $frag) { $changed = $true; $frag = $frag2 }

    # Replace per-unit "1 $from = ${formatAmount(perUnit)} $to"
    $frag2 = $frag -replace 'tvExchangeRateValue\.text\s*=\s*"1\s*\$from\s*=\s*\$\{formatAmount\(perUnit\)\}\s*\$to"', 'tvExchangeRateValue.text = getString(R.string.text_1_from_formatamount_perunit_to, from, formatAmount(perUnit), to)'
    if ($frag2 -ne $frag) { $changed = $true; $frag = $frag2 }

    # Replace toast "Conversion failed"
    $frag2 = $frag -replace 'Toast\.makeText\(\s*requireContext\(\),\s*"Conversion failed"\s*,\s*Toast\.LENGTH_SHORT\s*\)\.show\(\)', 'Toast.makeText(requireContext(), getString(R.string.toast_conversion_failed), Toast.LENGTH_SHORT).show()'
    if ($frag2 -ne $frag) { $changed = $true; $frag = $frag2 }

    if ($changed) {
        Set-Content -LiteralPath $fragmentKt -Value $frag -Encoding UTF8
        Write-Host ("Updated {0}" -f $fragmentKt)
    } else {
        Write-Host "No recognizable changes needed in CurrencyConverterFragment (already localized?)"
    }
} else {
    Write-Host ("CurrencyConverterFragment not found at {0} (skipping fragment text replacements)" -f $fragmentKt)
}

Write-Host "`nDone. Now run:"
Write-Host "  git add -A"
Write-Host "  git commit -m 'Add app-wide language switching (EN/AF/FR) and localize currency converter'"
Write-Host "  ./gradlew :app:assembleDebug"
