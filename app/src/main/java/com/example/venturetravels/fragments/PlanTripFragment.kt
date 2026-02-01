package com.example.venturetravels.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R
import com.google.android.material.datepicker.MaterialDatePicker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max

class PlanTripFragment : Fragment() {

    private lateinit var spinnerHolidayType: Spinner
    private lateinit var tvStartDate: TextView
    private lateinit var tvEndDate: TextView
    private lateinit var etWhereTo: EditText
    private lateinit var etBudget: EditText
    private lateinit var btnStartPlanning: View
    private lateinit var btnBack: ImageView

    private val calStart: Calendar = Calendar.getInstance()
    private val calEnd: Calendar = Calendar.getInstance()
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_plan_trip, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind views (IDs from fragment_plan_trip.xml)
        spinnerHolidayType = view.findViewById(R.id.HolidayType)
        tvStartDate = view.findViewById(R.id.StartDate)
        tvEndDate = view.findViewById(R.id.EndDate)
        etWhereTo = view.findViewById(R.id.whereto)
        etBudget = view.findViewById(R.id.Budget)
        btnStartPlanning = view.findViewById(R.id.StartPlanning)
        btnBack = view.findViewById(R.id.imageView7)

        // Back arrow
        btnBack.setOnClickListener {
            activity?.onBackPressedDispatcher?.onBackPressed()
        }

        // Holiday type spinner
        val holidayTypes = listOf(
            "Beach",
            "City Break",
            "Camping",
            "Villa",
            "Farm",
            "Adventure"
        )
        spinnerHolidayType.adapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            holidayTypes
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        // Date pickers
        tvStartDate.setOnClickListener { showDatePicker(isStart = true) }
        tvEndDate.setOnClickListener { showDatePicker(isStart = false) }

        // Start button
        btnStartPlanning.setOnClickListener {
            val destination = etWhereTo.text?.toString()?.trim().orEmpty()
            val budgetText = etBudget.text?.toString()?.replace(" ", "")?.trim().orEmpty()
            val startText = tvStartDate.text?.toString()?.trim().orEmpty()
            val endText = tvEndDate.text?.toString()?.trim().orEmpty()
            val holiday = spinnerHolidayType.selectedItem?.toString().orEmpty()

            // Basic validation
            if (destination.isEmpty()) {
                toast("Please enter a destination.")
                return@setOnClickListener
            }

            if (budgetText.isNotEmpty() && budgetText.toIntOrNull() == null) {
                toast("Please enter a numeric budget (e.g., 30000).")
                return@setOnClickListener
            }

            if (startText.isNotEmpty() && endText.isNotEmpty()) {
                val startOk = runCatching { dateFmt.parse(startText)!! }.getOrNull()
                val endOk = runCatching { dateFmt.parse(endText)!! }.getOrNull()
                if (startOk != null && endOk != null && startOk.after(endOk)) {
                    toast("Start date cannot be after end date.")
                    return@setOnClickListener
                }
            }

            // ---------- NEW: OPTION 1 – flag far-future trips ----------
            var ignoreWeather = false

            if (startText.isNotEmpty()) {
                val startDate = runCatching { dateFmt.parse(startText)!! }.getOrNull()
                if (startDate != null) {
                    val now = Calendar.getInstance()
                    val diffMillis = startDate.time - now.timeInMillis
                    val diffDaysAhead = TimeUnit.MILLISECONDS.toDays(diffMillis)

                    // If trip start is more than 21 days in the future,
                    // we still use the dates for the itinerary, but we tell
                    // later screens to skip weather.
                    if (diffDaysAhead > 21) {
                        ignoreWeather = true
                        toast(
                            "Weather forecasts are only reliable for trips close to today. " +
                                    "We’ll still plan your trip, but we’ll skip date-specific weather."
                        )
                    }
                }
            }
            // -------------------------------------------------------

            val days = computeDaysOrZero(startText, endText)

            val args = bundleOf(
                "destination" to destination,
                "holidayType" to holiday,
                "startDate" to startText,   // ✅ dates are still passed through
                "endDate" to endText,
                "currency" to "R",
                "days" to days,
                "ignoreWeather" to ignoreWeather   // 🔴 NEW FLAG
            ).apply {
                budgetText.toIntOrNull()?.let { putInt("budget", it) }
            }

            findNavController().navigate(R.id.planItineraryFragment, args)
        }
    }

    private fun showDatePicker(isStart: Boolean) {
        val builder = MaterialDatePicker.Builder.datePicker()
            .setTheme(R.style.CustomCalendarTheme)
            .setTitleText(if (isStart) "Select Start Date" else "Select End Date")

        val picker = builder.build()

        picker.addOnPositiveButtonClickListener { selection ->
            val cal = Calendar.getInstance().apply { timeInMillis = selection }
            val formatted = dateFmt.format(cal.time)

            if (isStart) {
                tvStartDate.text = formatted
                calStart.time = cal.time
            } else {
                tvEndDate.text = formatted
                calEnd.time = cal.time
            }
        }

        picker.show(parentFragmentManager, if (isStart) "START_DATE" else "END_DATE")
    }

    private fun computeDaysOrZero(start: String?, end: String?): Int {
        if (start.isNullOrBlank() || end.isNullOrBlank()) return 0
        return runCatching {
            val s = dateFmt.parse(start)!!.time
            val e = dateFmt.parse(end)!!.time
            val diffDays = max(0L, (e - s) / (24L * 60 * 60 * 1000)) + 1L
            diffDays.toInt()
        }.getOrDefault(0)
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
}
