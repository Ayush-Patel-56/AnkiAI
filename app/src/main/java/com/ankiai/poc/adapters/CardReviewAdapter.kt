package com.ankiai.poc.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.ankiai.poc.CardPair
import com.ankiai.poc.databinding.ItemReviewCardBinding

/**
 * Adapter for the Review Cards RecyclerView in ReviewCardsActivity.
 *
 * Each card shows:
 *  - FRONT label (teal) + question text + edit + delete icons
 *  - Divider
 *  - BACK label (grey) + answer text
 *
 * @param cards     Mutable list of [CardPair] — the adapter references this list directly
 *                  so external modifications (delete, edit) will be reflected.
 * @param onEdit    Called with the position when edit icon is tapped
 * @param onDelete  Called with the position when delete icon is tapped
 */
class CardReviewAdapter(
    private val cards: MutableList<CardPair>,
    private val onEdit: (Int) -> Unit,
    private val onDelete: (Int) -> Unit
) : RecyclerView.Adapter<CardReviewAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemReviewCardBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(card: CardPair, position: Int) {
            binding.tvFrontText.text = card.front
            binding.tvBackText.text = card.back

            binding.btnEdit.setOnClickListener { onEdit(position) }
            binding.btnDelete.setOnClickListener { onDelete(position) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemReviewCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(cards[position], position)
    }

    override fun getItemCount() = cards.size
}
