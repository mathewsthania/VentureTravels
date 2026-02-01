package com.example.venturetravels.fragments

import android.content.Intent
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.airbnb.lottie.LottieAnimationView
import com.example.venturetravels.R
import com.example.venturetravels.TripNotificationScheduler
import com.example.venturetravels.model.ItineraryRequest
import com.example.venturetravels.repo.DayItem
import com.example.venturetravels.repo.DayPlan
import com.example.venturetravels.repo.OpenAIRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class PlanItineraryFragment : Fragment() {

    // Views
    private lateinit var tvDestinationName: TextView
    private lateinit var tvDateRange: TextView
    private lateinit var tvTripLength: TextView
    private lateinit var rvDayPlanner: RecyclerView
    private lateinit var btnShare: View
    private lateinit var btnBack: ImageView
    private lateinit var lottieLoading: LottieAnimationView

    private lateinit var adapter: DayPlannerAdapter

    // AI
    private val ai by lazy { OpenAIRepository() }

    // Firestore
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var tripDocId: String? = null

    // Args
    private var argDestination: String = ""
    private var argHolidayType: String = ""
    private var argStartDate: String? = null  // yyyy-MM-dd
    private var argEndDate: String? = null    // yyyy-MM-dd
    private var argCurrency: String = "R"
    private var argBudget: Long? = null       // read as Int from args, converted to Long here
    private var argDays: Int = 0              // explicit override if provided
    private var argIgnoreWeather: Boolean = false  // skip weather for far-future trips

    private val apiDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val prettyDayFmt = SimpleDateFormat("d MMMM", Locale.getDefault()) // "1 June"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_plan_itinerary, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind views
        btnBack           = view.findViewById(R.id.imageView11)
        tvDestinationName = view.findViewById(R.id.tvDestinationName)
        tvDateRange       = view.findViewById(R.id.tvStartDate)
        tvTripLength      = view.findViewById(R.id.tvTripLength)
        rvDayPlanner      = view.findViewById(R.id.rvDayPlanner)
        btnShare          = view.findViewById(R.id.btnShare)
        lottieLoading     = view.findViewById(R.id.lottieItineraryLoading)

        // RecyclerView
        adapter = DayPlannerAdapter(
            onAddItem = { day ->
                showAddItemDialog(day) { newItem ->
                    val pos = adapter.indexOfDay(day.index)
                    if (pos >= 0) {
                        val updated = day.copy(items = day.items + newItem)
                        adapter.updateDay(pos, updated)
                        saveDayToFirestore(updated)
                    }
                }
            }
        )
        rvDayPlanner.layoutManager = LinearLayoutManager(requireContext())
        rvDayPlanner.adapter = adapter

        // Back & Share
        btnBack.setOnClickListener { activity?.onBackPressedDispatcher?.onBackPressed() }
        btnShare.setOnClickListener { shareItinerary() }

        // Read args (set by PlanTripFragment)
        argDestination   = arguments?.getString("destination").orEmpty()
        argHolidayType   = arguments?.getString("holidayType").orEmpty()
        argStartDate     = arguments?.getString("startDate")
        argEndDate       = arguments?.getString("endDate")
        argCurrency      = arguments?.getString("currency") ?: "R"
        val budgetInt    = arguments?.getInt("budget", -1) ?: -1
        argBudget        = if (budgetInt >= 0) budgetInt.toLong() else null
        argDays          = arguments?.getInt("days", 0) ?: 0
        argIgnoreWeather = arguments?.getBoolean("ignoreWeather", false) ?: false

        if (argDays <= 0 && !argStartDate.isNullOrBlank() && !argEndDate.isNullOrBlank()) {
            argDays = computeDays(argStartDate!!, argEndDate!!)
        }

        // Header
        tvDestinationName.text = argDestination.ifBlank { "Trip" }
        tvDateRange.text = makeDateRange(argStartDate, argEndDate)
        tvTripLength.text = "Preparing trip…"

        // Explain why weather is skipped, if applicable
        if (argIgnoreWeather) {
            Toast.makeText(
                requireContext(),
                "Weather forecasts are skipped for this trip because it’s more than 3 weeks away.",
                Toast.LENGTH_LONG
            ).show()
        }

        // Build request for AI & persist the plan
        val req = ItineraryRequest(
            destination = argDestination,
            holidayType = argHolidayType,
            startDate = argStartDate,
            endDate = argEndDate,
            currency = argCurrency,
            budget = argBudget
        )

        viewLifecycleOwner.lifecycleScope.launch {
            setLoading(true)
            val result = withContext(Dispatchers.IO) { ai.generateDayPlans(req, argDays) }
            setLoading(false)

            result.onSuccess { payload ->
                val total = payload.days_total
                tvTripLength.text = "$total DAY TRIP"
                adapter.submit(payload.days, argStartDate)
                saveWholeTripToFirestore(total, payload.days)
            }.onFailure {
                tvTripLength.text = "TRIP PLAN"
                adapter.submit(emptyList(), argStartDate)
            }
        }
    }



    private fun ensureTripShellIfNeeded(onReady: (String) -> Unit) {
        val uid = auth.currentUser?.uid ?: run {
            Toast.makeText(requireContext(), "Please sign in to save.", Toast.LENGTH_SHORT).show()
            return
        }
        val existing = tripDocId
        if (existing != null) {
            onReady(existing)
            return
        }
        val ref = db.collection("users").document(uid).collection("itineraries").document()
        tripDocId = ref.id
        val meta = mapOf(
            "destination" to argDestination,
            "holidayType" to argHolidayType,
            "startDate" to argStartDate,
            "endDate" to argEndDate,
            "currency" to argCurrency,
            "budget" to argBudget,
            "days_total" to 0,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(meta, SetOptions.merge())
            .addOnSuccessListener { onReady(ref.id) }
            .addOnFailureListener {
                Toast.makeText(
                    requireContext(),
                    "Could not prepare trip to save.",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun saveWholeTripToFirestore(totalDays: Int, days: List<DayPlan>) {
        val uid = auth.currentUser?.uid ?: return
        val tripsCol = db.collection("users").document(uid).collection("itineraries")

        val ref = tripDocId?.let { tripsCol.document(it) } ?: tripsCol.document().also {
            tripDocId = it.id
        }

        val meta = mapOf(
            "destination" to argDestination,
            "holidayType" to argHolidayType,
            "startDate" to argStartDate,
            "endDate" to argEndDate,
            "currency" to argCurrency,
            "budget" to argBudget,
            "days_total" to totalDays,
            "updatedAt" to FieldValue.serverTimestamp()
        )

        ref.set(meta, SetOptions.merge())
            .addOnFailureListener { }

        val daysCol = ref.collection("days")
        days.forEach { day ->
            val items = day.items.map {
                mapOf(
                    "time" to it.time,
                    "title" to it.title,
                    "details" to (it.details ?: "")
                )
            }
            val dayMap = mapOf(
                "index" to day.index,
                "date" to (day.date ?: ""),
                "items" to items,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            daysCol.document("day_${day.index}")
                .set(dayMap, SetOptions.merge())
        }


        // Schedule trip reminder notification
        if (!argStartDate.isNullOrBlank()) {
            try {
                val startDateMillis = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    .parse(argStartDate!!)?.time ?: return

                TripNotificationScheduler.scheduleTripReminder(
                    context = requireContext(),
                    tripName = argDestination.ifBlank { "Your Trip" },
                    departureDate = startDateMillis
                )

                Log.d("PlanItinerary", "Trip reminder scheduled for $argDestination")
            } catch (e: Exception) {
                Log.e("PlanItinerary", "Failed to schedule trip reminder", e)
            }
        }

    }

    private fun saveDayToFirestore(day: DayPlan) {
        val uid = auth.currentUser?.uid ?: return
        val id = tripDocId ?: return
        val dayRef = db.collection("users")
            .document(uid)
            .collection("itineraries")
            .document(id)
            .collection("days")
            .document("day_${day.index}")

        val items = day.items.map {
            mapOf("time" to it.time, "title" to it.title, "details" to (it.details ?: ""))
        }
        val data = mapOf(
            "index" to day.index,
            "date" to (day.date ?: ""),
            "items" to items,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        dayRef.set(data, SetOptions.merge())
    }

    // ---------- UI helpers ----------
    private fun showAddItemDialog(day: DayPlan, onAdd: (DayItem) -> Unit) {
        val ctx = requireContext()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 16, 32, 0)
        }
        val etTime = EditText(ctx).apply { hint = "Time (e.g. 09:00)"; maxLines = 1 }
        val etTitle = EditText(ctx).apply { hint = "Title (required)"; maxLines = 1 }
        val etDetails = EditText(ctx).apply { hint = "Details (optional)"; minLines = 2 }
        container.addView(etTime)
        container.addView(etTitle)
        container.addView(etDetails)

        androidx.appcompat.app.AlertDialog.Builder(ctx)
            .setTitle("Add activity to Day ${day.index}")
            .setView(container)
            .setPositiveButton("Add") { _, _ ->
                val title = etTitle.text?.toString()?.trim().orEmpty()
                if (title.isNotEmpty()) {
                    val item = DayItem(
                        time = etTime.text?.toString()?.trim().orEmpty(),
                        title = title,
                        details = etDetails.text?.toString()?.trim().orEmpty()
                    )
                    onAdd(item)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun setLoading(isLoading: Boolean) {
        rvDayPlanner.alpha = if (isLoading) 0.4f else 1f
        btnShare.isEnabled = !isLoading

        lottieLoading.isVisible = isLoading
        if (isLoading) {
            lottieLoading.playAnimation()
        } else {
            lottieLoading.cancelAnimation()
        }
    }

    private fun computeDays(start: String, end: String): Int =
        runCatching {
            val s = apiDateFmt.parse(start)!!.time
            val e = apiDateFmt.parse(end)!!.time
            val diff = ((e - s) / (24L * 60 * 60 * 1000)) + 1L
            diff.toInt().coerceAtLeast(1)
        }.getOrDefault(1)

    private fun makeDateRange(start: String?, end: String?): String {
        if (start.isNullOrBlank() || end.isNullOrBlank()) return ""
        return runCatching {
            val s = apiDateFmt.parse(start)!!
            val e = apiDateFmt.parse(end)!!
            val left  = SimpleDateFormat("dd MMMM", Locale.getDefault()).format(s)
            val right = SimpleDateFormat("dd MMMM", Locale.getDefault()).format(e)
            "$left - $right"
        }.getOrDefault("$start - $end")
    }

    // ---------- SHARE ITINERARY ----------
    private fun buildShareDateLabel(day: DayPlan, startDate: String?): String {
        return try {
            when {
                !day.date.isNullOrBlank() -> {
                    val d = apiDateFmt.parse(day.date!!)
                    val cal = Calendar.getInstance().apply { time = d!! }
                    val weekday = SimpleDateFormat("EEEE", Locale.getDefault())
                        .format(cal.time)
                    val pretty = prettyDayFmt.format(cal.time)
                    "$weekday, $pretty"
                }
                !startDate.isNullOrBlank() -> {
                    val base = apiDateFmt.parse(startDate)
                    val cal = Calendar.getInstance().apply {
                        time = base!!
                        add(Calendar.DAY_OF_YEAR, (day.index - 1).coerceAtLeast(0))
                    }
                    val weekday = SimpleDateFormat("EEEE", Locale.getDefault())
                        .format(cal.time)
                    val pretty = prettyDayFmt.format(cal.time)
                    "$weekday, $pretty"
                }
                else -> ""
            }
        } catch (e: Exception) {
            ""
        }
    }

    private fun shareItinerary() {
        val days = adapter.getDays()
        if (days.isEmpty()) {
            Toast.makeText(requireContext(), "Generate an itinerary first.", Toast.LENGTH_SHORT).show()
            return
        }

        val dest = tvDestinationName.text?.toString()?.ifBlank { "My Trip" } ?: "My Trip"
        val dateRange = tvDateRange.text?.toString()?.trim().orEmpty()
        val tripLen = tvTripLength.text?.toString()?.trim().orEmpty()

        val sb = StringBuilder()

        // Header
        sb.append(dest).append("\n")
        if (dateRange.isNotBlank()) sb.append(dateRange).append("\n")
        if (tripLen.isNotBlank()) sb.append(tripLen).append("\n")
        if (argBudget != null) {
            sb.append("Budget: ").append(argCurrency).append(argBudget).append("\n")
        }
        if (argHolidayType.isNotBlank()) {
            sb.append("Trip type: ").append(argHolidayType).append("\n")
        }
        sb.append("\n")

        // Days and activities
        days.sortedBy { it.index }.forEach { day ->
            sb.append("Day ${day.index}")
            val dateLabel = buildShareDateLabel(day, argStartDate)
            if (dateLabel.isNotBlank()) {
                sb.append(" - ").append(dateLabel)
            }
            sb.append("\n")

            if (day.items.isEmpty()) {
                sb.append("  (No activities yet)\n\n")
            } else {
                day.items.forEach { item ->
                    sb.append(" • ")
                    if (item.time.isNotBlank()) {
                        sb.append(item.time).append(" | ")
                    }
                    sb.append(item.title)
                    if (!item.details.isNullOrBlank()) {
                        sb.append(" — ").append(item.details)
                    }
                    sb.append("\n")
                }
                sb.append("\n")
            }
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "My ${dest} itinerary")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        startActivity(Intent.createChooser(shareIntent, "Share itinerary via"))
    }

    // ------------------------ Adapter ------------------------
    private inner class DayPlannerAdapter(
        private val onAddItem: (DayPlan) -> Unit
    ) : RecyclerView.Adapter<DayPlannerAdapter.DayVH>() {

        private val days: MutableList<DayPlan> = mutableListOf()
        private var startDate: String? = null

        fun submit(newDays: List<DayPlan>, startDate: String?) {
            days.clear()
            days.addAll(newDays.sortedBy { it.index })
            this.startDate = startDate
            notifyDataSetChanged()
        }

        fun indexOfDay(index: Int): Int = days.indexOfFirst { it.index == index }

        fun updateDay(position: Int, updated: DayPlan) {
            if (position in days.indices) {
                days[position] = updated
                notifyItemChanged(position)
            }
        }

        // Expose a snapshot for sharing
        fun getDays(): List<DayPlan> = days.toList()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.day_planner_item, parent, false)
            return DayVH(v)
        }

        override fun onBindViewHolder(holder: DayVH, position: Int) {
            holder.bind(days[position], startDate)
        }

        override fun getItemCount(): Int = days.size

        inner class DayVH(v: View) : RecyclerView.ViewHolder(v) {
            private val tvHeader: TextView = v.findViewById(R.id.dayHeader)
            private val container: LinearLayout = v.findViewById(R.id.itineraryContainer)
            private val btnAdd: View = v.findViewById(R.id.btnAddItem)

            fun bind(day: DayPlan, startDate: String?) {
                tvHeader.text = buildHeader(day, startDate)
                container.removeAllViews()
                day.items.forEach { container.addView(makeRow(container, it)) }

                btnAdd.isVisible = true
                btnAdd.setOnClickListener { onAddItem(day) }
            }

            private fun makeRow(parent: ViewGroup, item: DayItem): View {
                return TextView(parent.context).apply {
                    val sb = SpannableStringBuilder()
                    sb.append("\u2022  ")
                    if (item.time.isNotBlank()) {
                        sb.append(item.time).append("  |  ")
                    }
                    sb.append(item.title)
                    item.details?.takeIf { it.isNotBlank() }?.let {
                        sb.append("\n    ").append(it)
                    }
                    text = sb
                    textSize = 14f
                }
            }

            private fun buildHeader(day: DayPlan, startDate: String?): String {
                val datePart = when {
                    !day.date.isNullOrBlank() -> {
                        runCatching {
                            val d = apiDateFmt.parse(day.date!!)
                            val cal = Calendar.getInstance().apply { time = d!! }
                            val weekday = SimpleDateFormat("EEEE", Locale.getDefault())
                                .format(cal.time).uppercase(Locale.getDefault())
                            val pretty = prettyDayFmt.format(cal.time)
                                .uppercase(Locale.getDefault())
                            "$weekday, $pretty"
                        }.getOrElse { "" }
                    }
                    !startDate.isNullOrBlank() -> {
                        runCatching {
                            val base = apiDateFmt.parse(startDate!!)
                            val cal = Calendar.getInstance().apply {
                                time = base!!
                                add(Calendar.DAY_OF_YEAR, (day.index - 1).coerceAtLeast(0))
                            }
                            val weekday = SimpleDateFormat("EEEE", Locale.getDefault())
                                .format(cal.time).uppercase(Locale.getDefault())
                            val pretty = prettyDayFmt.format(cal.time)
                                .uppercase(Locale.getDefault())
                            "$weekday, $pretty"
                        }.getOrElse { "" }
                    }
                    else -> ""
                }
                return if (datePart.isNotBlank())
                    "Day ${day.index}  -->  $datePart"
                else
                    "Day ${day.index}"
            }
        }
    }
}
