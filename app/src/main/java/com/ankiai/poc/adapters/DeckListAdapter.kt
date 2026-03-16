package com.ankiai.poc.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ankiai.poc.DeckItem
import com.ankiai.poc.databinding.ItemDeckListBinding

/**
 * Adapter for the "Your Decks" full-screen RecyclerView (DecksActivity).
 * Each row shows avatar, deck name, card count, due badge, and AI sparkle button.
 *
 * @param decks          List of [DeckItem] to display
 * @param avatarColors   List of color resource IDs to cycle through for avatars
 * @param onAiClick      Callback invoked when the AI sparkle icon is tapped
 */
class DeckListAdapter(
    private val decks: List<DeckItem>,
    private val avatarColors: List<Int>,
    private val onAiClick: (DeckItem) -> Unit
) : RecyclerView.Adapter<DeckListAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemDeckListBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(deck: DeckItem, colorRes: Int) {
            binding.tvDeckName.text = deck.name
            binding.tvCardCount.text = "${deck.totalCards} cards"
            binding.tvDueBadge.text = "${deck.dueCards} due"

            val letter = deck.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            binding.tvAvatarLetter.text = letter

            val color = ContextCompat.getColor(binding.root.context, colorRes)
            binding.avatarContainer.background.setTint(color)

            binding.btnAiSuggest.setOnClickListener { onAiClick(deck) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDeckListBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val colorRes = avatarColors[position % avatarColors.size]
        holder.bind(decks[position], colorRes)
    }

    override fun getItemCount() = decks.size
}
