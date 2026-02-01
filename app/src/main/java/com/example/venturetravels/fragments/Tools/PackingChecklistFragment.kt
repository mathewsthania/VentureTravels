package com.example.venturetravels.fragments.Tools

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.example.venturetravels.repo.OpenAIRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Firestore row
data class ChecklistEntry(
    val id: String = "",
    val category: String = "",
    val item: String = "",
    val checked: Boolean = false
)

// UI-grouped category
data class ChecklistCategory(
    val name: String,
    val items: MutableList<ChecklistEntry>
)

class PackingChecklistFragment : Fragment() {

    private lateinit var rv: RecyclerView
    private lateinit var adapter: CategoryAdapter

    // Use this pool ONLY for child RecyclerViews (nested lists)
    private val childSharedPool = RecyclerView.RecycledViewPool()

    // AI suggestions
    private lateinit var rvAi: RecyclerView
    private lateinit var aiAdapter: AiPackingSuggestionAdapter
    private val ai by lazy { OpenAIRepository() }
    private var aiLoadedOnce = false

    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }
    private var reg: ListenerRegistration? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_packing_checklist, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Back
        view.findViewById<View?>(R.id.imageView11)?.setOnClickListener {
            findNavController().navigateUp()
        }

        // Add New Category
        (view.findViewById<View?>(R.id.btnAddNew) ?: view.findViewById(R.id.tvCategoryName))
            ?.setOnClickListener {
                findNavController().navigate(R.id.addChecklistCategoryFragment)
            }

        // Parent list (DO NOT attach the child pool to the parent)
        rv = view.findViewById(R.id.rvChecklist)
        rv.layoutManager = LinearLayoutManager(requireContext())
        // ❌ rv.setRecycledViewPool(childSharedPool)  <-- REMOVE this line if you had it
        rv.isNestedScrollingEnabled = false

        adapter = CategoryAdapter(
            childPool = childSharedPool,
            onAddItemInCategory = { cat -> showAddItemDialog(cat) },
            onToggle = { entry, isChecked -> updateChecked(entry, isChecked) },
            onEdit = { entry -> showEditItemDialog(entry) },
            onDelete = { entry -> confirmDelete(entry) }
        )
        rv.adapter = adapter

        // AI list (HORIZONTAL)
        rvAi = view.findViewById(R.id.rvAi)
        rvAi.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        aiAdapter = AiPackingSuggestionAdapter(onAddClick = { s ->
            addItemFromAi(s.name)
            Toast.makeText(
                requireContext(),
                "Added “${s.name}” to AI Essentials",
                Toast.LENGTH_SHORT
            ).show()
        })
        rvAi.adapter = aiAdapter

        // Start Firestore listener (will trigger AI once we know current items)
        startListening()
    }

    override fun onStop() {
        super.onStop()
        reg?.remove()
        reg = null
    }

    // --- Firestore live read, group by category ---------------------------------

    private fun startListening() {
        val uid = auth.currentUser?.uid ?: return
        reg?.remove()
        reg = db.collection("users")
            .document(uid)
            .collection("packingChecklist")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener

                val flat = snap.documents.mapNotNull { d ->
                    val cat = d.getString("category") ?: return@mapNotNull null
                    val item = d.getString("item") ?: return@mapNotNull null
                    val checked = d.getBoolean("checked") ?: false
                    ChecklistEntry(d.id, cat, item, checked)
                }

                val grouped = flat
                    .groupBy { it.category }
                    .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                    .map { (cat, rows) -> ChecklistCategory(cat, rows.toMutableList()) }

                adapter.submit(grouped)

                // Kick off AI only once (after we know current items)
                if (!aiLoadedOnce) {
                    aiLoadedOnce = true
                    val existingItems = flat.map { it.item }
                    loadAiSuggestions(existingItems)
                }
            }
    }

    // --- Firestore mutations -----------------------------------------------------

    private fun addItem(category: String, itemName: String) {
        val uid = auth.currentUser?.uid ?: return
        val doc = mapOf(
            "category" to category,
            "item" to itemName,
            "checked" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )
        db.collection("users").document(uid)
            .collection("packingChecklist")
            .add(doc)
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Add failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun addItemFromAi(itemName: String) {
        addItem(category = "AI Essentials", itemName = itemName)
    }

    private fun updateChecked(entry: ChecklistEntry, isChecked: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .collection("packingChecklist").document(entry.id)
            .update("checked", isChecked)
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Update failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun updateItem(entryId: String, newItem: String, newCat: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .collection("packingChecklist").document(entryId)
            .update(mapOf("item" to newItem, "category" to newCat))
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Save failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun deleteItem(entry: ChecklistEntry) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .collection("packingChecklist").document(entry.id)
            .delete()
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Delete failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    // --- Dialogs ----------------------------------------------------------------

    private fun showAddItemDialog(category: String) {
        val et = EditText(requireContext()).apply { hint = getString(R.string.hint_new_item) }
        val pad = (16 * resources.displayMetrics.density).toInt()
        et.setPadding(pad, pad, pad, pad)

        AlertDialog.Builder(requireContext())
            .setTitle(getString(R.string.add_item_to, category))
            .setView(et)
            .setPositiveButton(R.string.add) { d, _ ->
                val name = et.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.enter_an_item, Toast.LENGTH_SHORT).show()
                } else {
                    addItem(category, name)
                }
                d.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showEditItemDialog(entry: ChecklistEntry) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        val etItem = EditText(requireContext()).apply {
            hint = getString(R.string.item)
            setText(entry.item)
        }
        val etCat = EditText(requireContext()).apply {
            hint = getString(R.string.category)
            setText(entry.category)
        }
        container.addView(etItem)
        container.addView(etCat)

        AlertDialog.Builder(requireContext())
            .setTitle(R.string.edit_checklist_item)
            .setView(container)
            .setPositiveButton(R.string.save) { d, _ ->
                val newItem = etItem.text.toString().trim()
                val newCat = etCat.text.toString().trim()
                if (newItem.isEmpty() || newCat.isEmpty()) {
                    Toast.makeText(requireContext(), R.string.both_required, Toast.LENGTH_SHORT).show()
                } else {
                    updateItem(entry.id, newItem, newCat)
                }
                d.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(entry: ChecklistEntry) {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.delete_item)
            .setMessage(getString(R.string.remove_item_from_checklist, entry.item))
            .setPositiveButton(R.string.delete) { d, _ ->
                deleteItem(entry)
                d.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // --- Parent adapter: category row -------------------------------------------

    private class CategoryAdapter(
        private val childPool: RecyclerView.RecycledViewPool,
        private val onAddItemInCategory: (String) -> Unit,
        private val onToggle: (ChecklistEntry, Boolean) -> Unit,
        private val onEdit: (ChecklistEntry) -> Unit,
        private val onDelete: (ChecklistEntry) -> Unit
    ) : RecyclerView.Adapter<CategoryAdapter.CatVH>() {

        companion object {
            private const val VIEW_TYPE_CATEGORY = 1001
        }

        private var data: List<ChecklistCategory> = emptyList()

        fun submit(newData: List<ChecklistCategory>) {
            data = newData
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int = VIEW_TYPE_CATEGORY

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CatVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.packing_checklist_category_item, parent, false)
            return CatVH(v)
        }

        override fun onBindViewHolder(holder: CatVH, position: Int) {
            val row = data[position]
            holder.tvCategory.text = row.name

            if (holder.childRv.layoutManager == null) {
                holder.childRv.layoutManager =
                    LinearLayoutManager(holder.itemView.context, RecyclerView.VERTICAL, false)
                holder.childRv.setRecycledViewPool(childPool) // share pool among CHILD lists only
                holder.childRv.isNestedScrollingEnabled = false
            }

            val childAdapter = holder.childRv.adapter as? ItemAdapter
                ?: ItemAdapter(onToggle, onEdit, onDelete).also {
                    holder.childRv.adapter = it
                }
            childAdapter.submit(row.items)

            holder.btnAdd.setOnClickListener { onAddItemInCategory(row.name) }
        }

        override fun getItemCount(): Int = data.size

        class CatVH(v: View) : RecyclerView.ViewHolder(v) {
            val tvCategory: TextView = v.findViewById(R.id.tvCategoryName)
            val childRv: RecyclerView = v.findViewById(R.id.rvCategoryItems)
            val btnAdd: ImageView = v.findViewById(R.id.imageView12)
        }
    }

    // --- Child adapter: checklist rows ------------------------------------------

    private class ItemAdapter(
        private val onToggle: (ChecklistEntry, Boolean) -> Unit,
        private val onEdit: (ChecklistEntry) -> Unit,
        private val onDelete: (ChecklistEntry) -> Unit
    ) : RecyclerView.Adapter<ItemAdapter.ItemVH>() {

        companion object {
            private const val VIEW_TYPE_ITEM = 2001
        }

        private var data: List<ChecklistEntry> = emptyList()

        fun submit(newData: List<ChecklistEntry>) {
            data = newData
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int = VIEW_TYPE_ITEM

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemVH {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_checklist_item, parent, false)
            return ItemVH(v)
        }

        override fun onBindViewHolder(holder: ItemVH, position: Int) {
            val row = data[position]
            holder.cb.setOnCheckedChangeListener(null)
            holder.cb.isChecked = row.checked
            holder.label.text = row.item

            holder.cb.setOnCheckedChangeListener { _, isChecked ->
                onToggle(row, isChecked)
            }
            holder.btnEdit.setOnClickListener { onEdit(row) }
            holder.btnDelete.setOnClickListener { onDelete(row) }
        }

        override fun getItemCount(): Int = data.size

        class ItemVH(v: View) : RecyclerView.ViewHolder(v) {
            val cb: CheckBox = v.findViewById(R.id.checklistCheckBox)
            val label: TextView = v.findViewById(R.id.checklistItemName)
            val btnEdit: ImageView = v.findViewById(R.id.btnEdit)
            val btnDelete: ImageView = v.findViewById(R.id.btnDelete)
        }
    }

    // --- AI data (calls LLM; falls back if needed) -------------------------------

    private fun loadAiSuggestions(existingItems: List<String>) {
        viewLifecycleOwner.lifecycleScope.launch {
            val suggestions = withContext(Dispatchers.IO) {
                ai.suggestPackingItems(
                    existingItems = existingItems,
                    destination = null,
                    tripType = null,
                    count = 10
                )
            }

            if (suggestions.isNotEmpty()) {
                aiAdapter.submit(suggestions.map { AiItemSuggestion(it.name, it.reason) })
            } else {
                val fallback = listOf(
                    AiItemSuggestion("Sunscreen SPF50", "UV protection for outdoor trips."),
                    AiItemSuggestion("Travel Adapter", "Charge your devices in any country."),
                    AiItemSuggestion("Power Bank", "Keep your phone alive on long days."),
                    AiItemSuggestion("Water Bottle", "Hydrate and reduce plastic waste.")
                )
                aiAdapter.submit(fallback)
            }
        }
    }
}
