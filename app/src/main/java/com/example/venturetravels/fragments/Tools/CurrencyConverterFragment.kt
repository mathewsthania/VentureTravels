package com.example.venturetravels.fragments.Tools

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.ParsePosition
import java.util.Locale
import kotlin.math.abs

class CurrencyConverterFragment : Fragment() {

    // Inputs / outputs
    private lateinit var etAmountInput: EditText
    private lateinit var tvResultAmount: TextView
    private lateinit var btnSwap: FrameLayout

    // From / To selectors
    private lateinit var tvFromCode: TextView
    private lateinit var tvFromName: TextView
    private lateinit var tvFromSymbol: TextView
    private lateinit var ivFromDot: ImageView

    private lateinit var tvToCode: TextView
    private lateinit var tvToName: TextView
    private lateinit var tvToSymbol: TextView
    private lateinit var ivToDot: ImageView

    // Exchange rate label (top-right of "Exchange rate" row)
    private lateinit var tvExchangeRateValue: TextView

    // Preset rows
    private lateinit var rowEurUsd: LinearLayout
    private lateinit var rowUsdJpy: LinearLayout
    private lateinit var rowGbpUsd: LinearLayout

    // Optional: back arrow in header
    private var backArrow: ImageView? = null

    // Exchange API
    private val apiUrl = "https://api.apilayer.com/exchangerates_data/convert"
    private val apiKey = "KLC4r9hzxmZEPpjSjiipeK92mv9CsCCo"

    // State
    private var fromCode: String = "ZAR"
    private var toCode: String = "GBP"

    // Currency picker list
    private val currencies = listOf("ZAR", "USD", "EUR", "GBP", "JPY")

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val v = inflater.inflate(R.layout.fragment_currency_converter, container, false)

        // Bind views
        etAmountInput  = v.findViewById(R.id.etAmountinput)
        tvResultAmount = v.findViewById(R.id.tvResultAmount)
        btnSwap        = v.findViewById(R.id.btnSwapCurrencies)

        tvFromCode   = v.findViewById(R.id.tvSelectedFromCurrency)
        tvFromName   = v.findViewById(R.id.tvFromCurrencyName)
        tvFromSymbol = v.findViewById(R.id.tvFromCurrencySymbol)
        ivFromDot    = v.findViewById(R.id.ivSelectedFromCurrency)

        tvToCode   = v.findViewById(R.id.tvSelectedToCurrency)
        tvToName   = v.findViewById(R.id.tvToCurrencyName)
        tvToSymbol = v.findViewById(R.id.tvToCurrencySymbol)
        ivToDot    = v.findViewById(R.id.ivSelectedToCurrency)

        tvExchangeRateValue = v.findViewById(R.id.tvExchangeRateValue)

        rowEurUsd = v.findViewById(R.id.rowEurUsd)
        rowUsdJpy = v.findViewById(R.id.rowUsdJpy)
        rowGbpUsd = v.findViewById(R.id.rowGbpUsd)

        backArrow = v.findViewById(R.id.imageView11)
        backArrow?.setOnClickListener { findNavController().navigateUp() }

        // Initialize UI
        applyCurrencyUI()
        refreshExchangeLabel()

        // Tap codes to pick currencies
        tvFromCode.setOnClickListener { showCurrencyPicker(isFrom = true) }
        tvToCode.setOnClickListener   { showCurrencyPicker(isFrom = false) }

        // Swap
        btnSwap.setOnClickListener {
            val tmp = fromCode
            fromCode = toCode
            toCode = tmp
            applyCurrencyUI()
            tryConvertOrRefreshLabel()
        }

        // Convert on IME done
        etAmountInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                tryConvertOrRefreshLabel()
                true
            } else false
        }

        // Live updates as user types
        etAmountInput.doAfterTextChanged {
            tryConvertOrRefreshLabel()
        }

        // Presets
        rowEurUsd.setOnClickListener { selectPreset("EUR", "USD") }
        rowUsdJpy.setOnClickListener { selectPreset("USD", "JPY") }
        rowGbpUsd.setOnClickListener { selectPreset("GBP", "USD") }

        return v
    }

    // --- Preset selection ----------------------------------------------------

    private fun selectPreset(from: String, to: String) {
        fromCode = from
        toCode = to
        applyCurrencyUI()
        tryConvertOrRefreshLabel()
    }

    // Try to convert if user typed an amount; otherwise refresh the per-unit label
    private fun tryConvertOrRefreshLabel() {
        val raw = etAmountInput.text?.toString().orEmpty()
        val amount = parseLocalizedDouble(raw)
        if (amount != null && amount > 0.0) {
            convertCurrency(fromCode, toCode, amount)
        } else {
            refreshExchangeLabel()
            tvResultAmount.text = "—"
        }
    }

    // --- Currency picking ----------------------------------------------------

    private fun showCurrencyPicker(isFrom: Boolean) {
        AlertDialog.Builder(requireContext())
            .setTitle(if (isFrom) "Choose FROM currency" else "Choose TO currency")
            .setItems(currencies.toTypedArray()) { dialog, which ->
                if (isFrom) fromCode = currencies[which] else toCode = currencies[which]
                applyCurrencyUI()
                tryConvertOrRefreshLabel()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun applyCurrencyUI() {
        tvFromCode.text = fromCode
        tvFromSymbol.text = symbolFor(fromCode)
        tvFromName.text = displayNameFor(fromCode)

        tvToCode.text = toCode
        tvToSymbol.text = symbolFor(toCode)
        tvToName.text = displayNameFor(toCode)
    }

    // --- Exchange label (1 FROM = X TO) -------------------------------------

    private fun refreshExchangeLabel() {
        // If same currency, it's 1 = 1
        if (fromCode.equals(toCode, ignoreCase = true)) {
            tvExchangeRateValue.text = "1 $fromCode = 1.00 $toCode"
            return
        }
        fetchRate(fromCode, toCode) { rateOrNull ->
            tvExchangeRateValue.text = if (rateOrNull != null)
                "1 $fromCode = ${formatAmount(rateOrNull)} $toCode"
            else
                "—"
        }
    }

    private fun fetchRate(from: String, to: String, cb: (Double?) -> Unit) {
        setEnabled(false)
        viewLifecycleOwner.lifecycleScope.launch {
            val rate = withContext(Dispatchers.IO) {
                runCatching {
                    val url = URL("$apiUrl?from=$from&to=$to&amount=1")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        setRequestProperty("apikey", apiKey)
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    conn.inputStream.use { stream ->
                        val body = stream.bufferedReader().readText()
                        val json = JSONObject(body)
                        if (json.optBoolean("success", false)) {
                            json.optDouble("result", Double.NaN) // amount=1 => result IS the rate
                        } else Double.NaN
                    }
                }.getOrElse { Double.NaN }
            }
            setEnabled(true)
            cb(if (!rate.isNaN()) rate else null)
        }
    }

    // --- Conversion ----------------------------------------------------------

    private fun convertCurrency(from: String, to: String, amount: Double) {
        if (from.equals(to, ignoreCase = true)) {
            tvResultAmount.text = formatAmount(amount)
            tvExchangeRateValue.text = "1 $from = 1.00 $to"
            return
        }
        setEnabled(false)
        viewLifecycleOwner.lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val url = URL("$apiUrl?from=$from&to=$to&amount=$amount")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        setRequestProperty("apikey", apiKey)
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    conn.inputStream.use { stream ->
                        val body = stream.bufferedReader().readText()
                        val json = JSONObject(body)
                        if (json.optBoolean("success", false)) {
                            json.optDouble("result", Double.NaN)
                        } else Double.NaN
                    }
                }.getOrElse { Double.NaN }
            }
            setEnabled(true)

            if (!result.isNaN()) {
                tvResultAmount.text = formatAmount(result)

                // Per-unit rate is just result / amount (using the already parsed amount)
                val perUnit = if (amount > 0.0) result / amount else Double.NaN
                if (!perUnit.isNaN()) {
                    tvExchangeRateValue.text = "1 $from = ${formatAmount(perUnit)} $to"
                } else {
                    refreshExchangeLabel()
                }
            } else {
                Toast.makeText(requireContext(), "Conversion failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setEnabled(enabled: Boolean) {
        // Keep EditText always enabled
        etAmountInput.isEnabled = true
        btnSwap.isEnabled = enabled
        tvFromCode.isEnabled = enabled
        tvToCode.isEnabled = enabled
        rowEurUsd.isEnabled = enabled
        rowUsdJpy.isEnabled = enabled
        rowGbpUsd.isEnabled = enabled
    }

    // --- Helpers -------------------------------------------------------------

    fun symbolFor(code: String): String = when (code.uppercase()) {
        "USD" -> "$"
        "EUR" -> "€"
        "GBP" -> "£"
        "JPY" -> "¥"
        "ZAR" -> "R"
        else  -> "¤"
    }

    fun displayNameFor(code: String): String = when (code.uppercase()) {
        "USD" -> "United States Dollar"
        "EUR" -> "Euro"
        "GBP" -> "British Pound"
        "JPY" -> "Japanese Yen"
        "ZAR" -> "South African Rand"
        else  -> code
    }

    /** Locale-aware formatter: always 2 fraction digits, uses user's locale for separators. */
    private fun formatAmount(value: Double): String {
        if (abs(value) < 1e-12) return "0.00"
        val nf = NumberFormat.getNumberInstance().apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
            isGroupingUsed = true
        }
        return nf.format(value)
    }


    private fun parseLocalizedDouble(rawInput: String, locale: Locale = Locale.getDefault()): Double? {
        val s = rawInput.trim().replace("[\\u00A0\\s']".toRegex(), "")
        if (s.isEmpty()) return null

        // 1) Try locale-aware parse
        val nf = NumberFormat.getNumberInstance(locale)
        val pp = ParsePosition(0)
        val parsed = nf.parse(s, pp)
        if (parsed != null && pp.index == s.length) {
            return parsed.toDouble()
        }

        // 2) Fallbacks
        // A) only commas → treat comma as decimal separator
        if (s.contains(',') && !s.contains('.')) {
            return s.replace(',', '.').toDoubleOrNull()
        }
        // B) both comma and dot → assume comma is thousands separator, strip commas
        if (s.contains(',') && s.contains('.')) {
            return s.replace(",", "").toDoubleOrNull()
        }
        // C) plain dot-decimal or integers
        return s.toDoubleOrNull()
    }
}