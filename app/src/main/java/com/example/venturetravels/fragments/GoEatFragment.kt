package com.example.venturetravels.fragments

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.repo.PlacesRepository
import com.example.venturetravels.repo.UiPlace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class GoEatFragment : Fragment() {

    private lateinit var repo: PlacesRepository
    private var area: String = "Paris"

    // UI
    private lateinit var rv: RecyclerView
    private lateinit var progress: View
    private lateinit var empty: View
    private lateinit var cityTv: TextView

    private val adapter = PlaceAdapter()
    private var job: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        area = savedInstanceState?.getString(ARG_AREA)
            ?: arguments?.getString(ARG_AREA)
                    ?: "Paris"
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString(ARG_AREA, area)
        super.onSaveInstanceState(outState)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_go_eat, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        repo = PlacesRepository(requireContext().applicationContext)

        rv = view.findViewById(R.id.rvGoEatList)
        progress = view.findViewById(R.id.progressGoEat)
        empty = view.findViewById(R.id.emptyGoEat)
        cityTv = view.findViewById(R.id.textCity)

        view.findViewById<View>(R.id.btnBack)?.setOnClickListener {
            parentFragmentManager.popBackStack()
        }

        cityTv.text = area

        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        fetchRestaurants()
    }

    private fun fetchRestaurants() {
        progress.isVisible = true
        empty.isVisible = false
        adapter.submit(emptyList())

        job?.cancel()
        job = CoroutineScope(Dispatchers.Main).launch {
            try {
                val items = withContext(Dispatchers.IO) {
                    repo.searchExplore("restaurants in $area", pageSize = 30)
                }
                adapter.submit(items)
                empty.isVisible = items.isEmpty()
            } catch (e: Exception) {
                e.printStackTrace()
                empty.isVisible = true
            } finally {
                progress.isVisible = false
            }
        }
    }

    // Adapter that matches current UiPlace (description only)
    private class PlaceAdapter : RecyclerView.Adapter<PlaceAdapter.VH>() {
        private var data: List<UiPlace> = emptyList()

        fun submit(list: List<UiPlace>) {
            val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
                override fun getOldListSize() = data.size
                override fun getNewListSize() = list.size
                override fun areItemsTheSame(o: Int, n: Int) = data[o].id == list[n].id
                override fun areContentsTheSame(o: Int, n: Int) = data[o] == list[n]
            })
            data = list
            diff.dispatchUpdatesTo(this)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = LayoutInflater.from(parent.context)
                // Use the layout name you created
                .inflate(R.layout.item_place_card_go_eat, parent, false)
            return VH(v)
        }

        override fun getItemCount() = data.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = data[position]

            // Title
            holder.title.text = item.title

            // Image
            if (item.photoUrl.isNullOrBlank()) {
                holder.img.setImageResource(R.drawable.placeholder_image)
            } else {
                Glide.with(holder.img.context)
                    .load(item.photoUrl)
                    .placeholder(R.drawable.placeholder_image)
                    .centerCrop()
                    .into(holder.img)
            }

            // Description (now only UiPlace.description)
            val desc = item.description?.takeIf { it.isNotBlank() } ?: ""
            holder.desc.text = desc
            holder.desc.isGone = desc.isBlank()

            // Address
            val addr = item.address.orEmpty()
            holder.address.text = addr
            holder.address.isGone = addr.isBlank()

            // Rating (0..5). Fill & tint stars.
            val rating = item.rating
            if (rating != null) {
                val fiveStar = rating.toFloat().coerceIn(0f, 5f)
                holder.ratingBar.rating = fiveStar
                holder.ratingText.text = String.format("%.1f", rating)

                val ctx = holder.ratingBar.context
                val filled = ContextCompat.getColorStateList(ctx, R.color.pink_500)
                val bg = ContextCompat.getColorStateList(ctx, R.color.pink_200)
                holder.ratingBar.progressTintList = filled
                holder.ratingBar.secondaryProgressTintList = filled
                holder.ratingBar.backgroundTintList = bg

                holder.ratingGroup.isVisible = true
            } else {
                holder.ratingGroup.isVisible = false
            }
        }

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val img: ImageView = v.findViewById(R.id.ivPlaceImage)
            val title: TextView = v.findViewById(R.id.tvPlaceTitle)
            val desc: TextView = v.findViewById(R.id.tvPlaceDesc)
            val address: TextView = v.findViewById(R.id.tvPlaceAddress)
            val ratingBar: RatingBar = v.findViewById(R.id.ratingBar)
            val ratingText: TextView = v.findViewById(R.id.tvRatingValue)
            val ratingGroup: View = v.findViewById(R.id.groupRating)
        }
    }

    companion object {
        private const val ARG_AREA = "arg_area"
        fun newInstance(area: String) = GoEatFragment().apply {
            arguments = Bundle().apply { putString(ARG_AREA, area) }
        }
    }
}
