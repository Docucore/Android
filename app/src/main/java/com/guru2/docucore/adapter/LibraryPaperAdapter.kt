package com.guru2.docucore.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.guru2.docucore.databinding.ItemLibraryPaperBinding
import com.guru2.docucore.model.LibraryPaper

class LibraryPaperAdapter(
    private val onPaperClick: (LibraryPaper) -> Unit,
    private val onSaveClick: (LibraryPaper) -> Unit
) : RecyclerView.Adapter<LibraryPaperAdapter.PaperViewHolder>() {

    private val items = mutableListOf<LibraryPaper>()

    private var isSavedTab = false

    fun submitList(
        newItems: List<LibraryPaper>,
        isSavedTab: Boolean
    ) {
        this.isSavedTab = isSavedTab

        items.clear()
        items.addAll(newItems)

        notifyDataSetChanged()
    }

    inner class PaperViewHolder(
        private val binding: ItemLibraryPaperBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(paper: LibraryPaper) {

            binding.tvCategory.text = paper.category
            binding.tvCategory.visibility =
                if (paper.category.isBlank()) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            binding.tvTitle.text = paper.title

            binding.tvTranslatedTitle.text = paper.translatedTitle
            binding.tvTranslatedTitle.visibility =
                if (paper.translatedTitle.isBlank()) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            binding.tvDate.text = paper.date
            binding.tvDate.visibility =
                if (paper.date.isBlank()) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            binding.tvAuthor.text = paper.author
            binding.tvAuthor.visibility =
                if (paper.author.isBlank()) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            binding.tvViews.text = "조회 ${paper.viewCount}회"
            binding.tvViews.visibility =
                if (paper.viewCount < 0) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            binding.tvSaves.text = "저장 ${paper.saveCount}회"
            binding.tvSaves.visibility =
                if (paper.saveCount < 0) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            val progress = paper.progress.coerceIn(0, 100)

            binding.tvProgress.text = "${progress}%"

            binding.btnSave.visibility =
                if (isSavedTab || paper.isSaved) {
                    View.GONE
                } else {
                    View.VISIBLE
                }

            binding.progressTrack.post {
                val trackWidth = binding.progressTrack.width

                val fillWidth =
                    (trackWidth * (progress / 100f)).toInt()

                val params = binding.progressFill.layoutParams
                params.width = fillWidth
                binding.progressFill.layoutParams = params
            }

            binding.root.setOnClickListener {
                onPaperClick(paper)
            }

            binding.btnSave.setOnClickListener {
                if (!isSavedTab && !paper.isSaved) {
                    onSaveClick(paper)
                }
            }
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): PaperViewHolder {

        val binding = ItemLibraryPaperBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )

        return PaperViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: PaperViewHolder,
        position: Int
    ) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size
}