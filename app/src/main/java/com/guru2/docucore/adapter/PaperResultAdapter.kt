package com.guru2.docucore.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.guru2.docucore.model.PaperResult
import com.guru2.docucore.databinding.CardPaperDataBinding

class PaperResultAdapter(
    private var items: List<PaperResult>,
    private val onItemClick: (PaperResult) -> Unit,
    private val onSaveClick: (PaperResult) -> Unit
) : RecyclerView.Adapter<PaperResultAdapter.PaperViewHolder>() {

    inner class PaperViewHolder(
        private val binding: CardPaperDataBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: PaperResult) {
            binding.tvCategory.text = item.category
            binding.tvTitle.text = item.title
            binding.tvTranslatedTitle.text = item.translatedTitle
            binding.tvDate.text = item.updateDate
            binding.tvAuthor.text = item.author
            binding.tvViews.text = "조회 ${item.views}회"
            binding.tvSaves.text = "저장 ${item.saves}회"

            binding.btnSave.visibility =
                if (item.isSaved) View.GONE else View.VISIBLE

            // 논문 카드 클릭
            binding.root.setOnClickListener {
                binding.root.isSelected = true
                onItemClick(item)
            }

            // 저장하기 클릭
            binding.btnSave.setOnClickListener {
                onSaveClick(item)
            }
        }
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): PaperViewHolder {
        val binding = CardPaperDataBinding.inflate(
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

    fun updateItems(newItems: List<PaperResult>) {
        items = newItems
        notifyDataSetChanged()
    }
}