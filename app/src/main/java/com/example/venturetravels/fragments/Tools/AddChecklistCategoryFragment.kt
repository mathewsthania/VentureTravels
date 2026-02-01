package com.example.venturetravels.fragments.Tools

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

class AddChecklistCategoryFragment : Fragment() {

    private var param1: String? = null
    private var param2: String? = null

    private lateinit var etCategory: EditText   // id: editTextText
    private lateinit var etItem: EditText       // id: editTextText2

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            param1 = it.getString(ARG_PARAM1)
            param2 = it.getString(ARG_PARAM2)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_add_checklist_category, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind inputs
        etCategory = view.findViewById(R.id.editTextText)
        etItem     = view.findViewById(R.id.editTextText2)

        // Back arrow
        view.findViewById<View?>(R.id.imageView11)?.setOnClickListener {
            findNavController().navigateUp()
        }

        // "Add" button (pink) — your inner TextView has id tvCategoryName
        val addBtn = view.findViewById<View>(R.id.tvCategoryName)
        addBtn.setOnClickListener { onAddClicked() }
    }

    private fun onAddClicked() {
        val category = etCategory.text?.toString()?.trim().orEmpty()
        val item     = etItem.text?.toString()?.trim().orEmpty()

        if (category.isEmpty()) {
            etCategory.error = "Enter a category"
            return
        }
        if (item.isEmpty()) {
            etItem.error = "Enter an item"
            return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid.isNullOrBlank()) {
            Toast.makeText(requireContext(), "You must be signed in", Toast.LENGTH_SHORT).show()
            return
        }

        val db = FirebaseFirestore.getInstance()
        val doc = db.collection("users")
            .document(uid)
            .collection("packingChecklist")
            .document()

        val data = hashMapOf(
            "category"  to category,
            "item"      to item,
            "createdAt" to FieldValue.serverTimestamp()
        )

        // Optional: disable button while saving
        view?.findViewById<View>(R.id.tvCategoryName)?.isEnabled = false

        doc.set(data).addOnSuccessListener {
            Toast.makeText(requireContext(), "Added to checklist", Toast.LENGTH_SHORT).show()
            findNavController().navigateUp() // go back to PackingChecklistFragment
        }.addOnFailureListener { e ->
            Toast.makeText(requireContext(), "Failed: ${e.message}", Toast.LENGTH_LONG).show()
            view?.findViewById<View>(R.id.tvCategoryName)?.isEnabled = true
        }
    }

    companion object {
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            AddChecklistCategoryFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}
