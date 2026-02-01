package com.example.venturetravels.fragments

import android.app.AlertDialog
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.text.SpannableStringBuilder
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.AppCompatButton
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Locale

class DayPlannerFragment : Fragment() {

    // Views
    private lateinit var rvDays: RecyclerView
    private lateinit var btnBack: ImageView
    private lateinit var btnAdd: LinearLayout
    private lateinit var tvTitle: TextView
    private lateinit var adapter: DayPlanAdapter
    private lateinit var emptyState: TextView

    // Firestore
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    // Args
    private var tripId: String = ""
    private var tripTitle: String = "Day Planner"

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_day_planner, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Args passed from ItineraryFragment
        tripId = arguments?.getString("tripId").orEmpty()
        tripTitle = arguments?.getString("tripTitle").orEmpty().ifBlank { "Day Planner" }

        // Bind
        rvDays = view.findViewById(R.id.recyclerViewDays)
        btnBack = view.findViewById(R.id.imageView11)
        btnAdd = view.findViewById(R.id.addButton)
        tvTitle = view.findViewById(R.id.tvDestinationName)

        // Small empty label
        emptyState = TextView(requireContext()).apply {
            text = "No days yet. Tap + to add."
            setTextColor(resources.getColor(R.color.black, null))
            textSize = 14f
            isVisible = false
        }
        (view as ViewGroup).addView(emptyState)

        tvTitle.text = tripTitle

        adapter = DayPlanAdapter(
            onAddActivity = { day, position -> showAddActivityDialog(day, position) }
        )
        rvDays.layoutManager = LinearLayoutManager(requireContext())
        rvDays.adapter = adapter

        btnBack.setOnClickListener { activity?.onBackPressedDispatcher?.onBackPressed() }
        btnAdd.setOnClickListener { addNewDay() }

        if (tripId.isBlank()) {
            toast("Missing trip ID")
            return
        }
        loadDays()
    }

    // ---------------- Firestore ----------------

    private fun loadDays() {
        val uid = auth.currentUser?.uid ?: run { return }
        rvDays.alpha = 0.6f

        db.collection("users")
            .document(uid)
            .collection("itineraries")
            .document(tripId)
            .collection("days")
            .orderBy("index", Query.Direction.ASCENDING)
            .get()
            .addOnSuccessListener { qs ->
                val days = qs.documents.map { d ->
                    val idx = (d.getLong("index") ?: 0L).toInt()
                    val datePretty = d.getString("date").orEmpty()
                    val itemsMap = d.get("items") as? List<Map<String, Any?>> ?: emptyList()
                    val items = itemsMap.map {
                        UiItem(
                            time = (it["time"] as? String).orElse(),
                            title = (it["title"] as? String).orElse(),
                            details = (it["details"] as? String).orElse()
                        )
                    }
                    UiDay(dayNumber = idx, datePretty = datePretty, items = items.toMutableList())
                }.sortedBy { it.dayNumber }

                adapter.submit(days)
                toggleEmpty()
                rvDays.alpha = 1f
            }
            .addOnFailureListener {
                rvDays.alpha = 1f
                toast("Failed to load itinerary")
            }
    }

    private fun addNewDay() {
        val uid = auth.currentUser?.uid ?: return
        val nextIndex = (adapter.items.maxOfOrNull { it.dayNumber } ?: 0) + 1

        val dayRef = db.collection("users").document(uid)
            .collection("itineraries").document(tripId)
            .collection("days").document("day_$nextIndex")

        val payload = mapOf(
            "index" to nextIndex,
            "date" to "",
            "items" to emptyList<Map<String, Any?>>(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        dayRef.set(payload)
            .addOnSuccessListener {
                adapter.insert(UiDay(nextIndex, "", mutableListOf()))
                rvDays.scrollToPosition(adapter.itemCount - 1)
                toggleEmpty()
            }
            .addOnFailureListener { toast("Could not add day") }
    }

    /** Save one activity into a given day. */
    private fun saveActivityToFirestore(
        dayNumber: Int,
        item: UiItem,
        onDone: (Boolean) -> Unit
    ) {
        val uid = auth.currentUser?.uid ?: return
        val dayRef = db.collection("users").document(uid)
            .collection("itineraries").document(tripId)
            .collection("days").document("day_$dayNumber")

        db.runTransaction { tx ->
            val snap = tx.get(dayRef)
            val current = (snap.get("items") as? List<Map<String, Any?>>)?.toMutableList()
                ?: mutableListOf()
            val newMap = mapOf(
                "time" to item.time,
                "title" to item.title,
                "details" to item.details
            )
            current.add(newMap)
            tx.update(dayRef, mapOf("items" to current, "updatedAt" to FieldValue.serverTimestamp()))
            null
        }.addOnSuccessListener { onDone(true) }
            .addOnFailureListener { onDone(false) }
    }

    private fun toggleEmpty() {
        emptyState.isVisible = adapter.itemCount == 0
        rvDays.isVisible = adapter.itemCount > 0
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    // ---------------- UI models ----------------

    data class UiItem(
        val time: String,
        val title: String,
        val details: String
    )

    data class UiDay(
        val dayNumber: Int,
        val datePretty: String,
        val items: MutableList<UiItem>
    )

    // ---------------- Adapter ----------------

    private inner class DayPlanAdapter(
        private val onAddActivity: (UiDay, Int) -> Unit
    ) : RecyclerView.Adapter<DayPlanAdapter.DayVH>() {

        val items: MutableList<UiDay> = mutableListOf()

        fun submit(newItems: List<UiDay>) {
            items.clear()
            items.addAll(newItems)
            notifyDataSetChanged()
        }

        fun insert(newDay: UiDay) {
            items.add(newDay)
            notifyItemInserted(items.lastIndex)
        }

        fun addItemToDay(position: Int, newItem: UiItem) {
            if (position in items.indices) {
                items[position].items.add(newItem)
                notifyItemChanged(position)
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.day_planner_item, parent, false)
            return DayVH(v)
        }

        override fun onBindViewHolder(holder: DayVH, position: Int) {
            holder.bind(items[position])
        }

        override fun getItemCount(): Int = items.size

        inner class DayVH(v: View) : RecyclerView.ViewHolder(v) {
            private val header: TextView = v.findViewById(R.id.dayHeader)
            private val container: LinearLayout = v.findViewById(R.id.itineraryContainer)
            private val btnAddItem: View = v.findViewById(R.id.btnAddItem)

            fun bind(day: UiDay) {
                val datePart = day.datePretty.takeIf { it.isNotBlank() }
                    ?.uppercase(Locale.getDefault())
                    ?: ""
                header.text =
                    if (datePart.isNotBlank()) "Day ${day.dayNumber}   -->  $datePart"
                    else "Day ${day.dayNumber}"

                container.removeAllViews()

                if (day.items.isEmpty()) {
                    val tv = TextView(container.context).apply {
                        text = "REST DAY"
                        textSize = 14f
                    }
                    container.addView(tv)
                } else {
                    day.items.forEach { item ->
                        container.addView(makeRow(container, item))
                    }
                }

                btnAddItem.setOnClickListener {
                    onAddActivity(day, bindingAdapterPosition)
                }
            }

            private fun makeRow(parent: ViewGroup, item: UiItem): View {
                return TextView(parent.context).apply {
                    val sb = SpannableStringBuilder()
                    sb.append("\u2022  ")
                    if (item.time.isNotBlank()) sb.append(item.time).append("\n")
                    val titleLine = " |  ${item.title}"
                    sb.append(titleLine)
                    if (item.details.isNotBlank()) {
                        sb.append("\n    ").append(item.details)
                    }
                    text = sb
                    textSize = 14f
                }
            }
        }
    }

    // ---------------- Dialog to add an activity (uses your layout) ----------------

    private fun showAddActivityDialog(day: UiDay, position: Int) {
        val view = layoutInflater.inflate(R.layout.dialog_add_item, null)

        val etTime = view.findViewById<EditText>(R.id.timeInput)
        val etActivity = view.findViewById<EditText>(R.id.activityInput)
        val btnConfirm = view.findViewById<AppCompatButton>(R.id.btnConfirmTrip)

        // Optional: make time behave like time input
        etTime.inputType = InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .create()

        // Make the fancy background show as intended
        dialog.window?.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))

        btnConfirm.setOnClickListener {
            val time = etTime.text?.toString()?.trim().orEmpty()
            val title = etActivity.text?.toString()?.trim().orEmpty()

            if (title.isEmpty()) {
                etActivity.error = "Activity is required"
                return@setOnClickListener
            }
            if (time.isNotEmpty() && !time.matches(Regex("^([01]\\d|2[0-3]):[0-5]\\d$"))) {
                etTime.error = "Use HH:mm (24h)"
                return@setOnClickListener
            }

            btnConfirm.isEnabled = false
            val newItem = UiItem(time = time, title = title, details = "")

            saveActivityToFirestore(day.dayNumber, newItem) { ok ->
                if (!isAdded) return@saveActivityToFirestore
                btnConfirm.isEnabled = true
                if (ok) {
                    adapter.addItemToDay(position, newItem)
                    rvDays.post { rvDays.smoothScrollToPosition(position) }
                    dialog.dismiss()
                } else {
                    toast("Couldn't save activity")
                }
            }
        }

        dialog.show()
    }

    private fun String?.orElse(): String = this ?: ""
}
