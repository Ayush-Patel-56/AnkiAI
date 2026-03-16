package com.ankiai.poc.adapters

import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.ankiai.poc.DeckItem
import com.ankiai.poc.databinding.ItemDeckRowBinding

/**
 * Adapter for the "Recent Decks" RecyclerView on the Home screen.
 * Each row shows a coloured letter avatar, deck name, card count, due badge, and chevron.
 *
 * @param decks        List of [DeckItem] to display
 * @param avatarColors List of color resource IDs to cycle through for avatars
 * @param onItemClick  Callback invoked when a deck row is tapped
 */
class DeckRowAdapter(
    private val decks: List<DeckItem>,
    private val avatarColors: List<Int>,
    private val onItemClick: (DeckItem) -> Unit
) : RecyclerView.Adapter<DeckRowAdapter.ViewHolder>() {

    inner class ViewHolder(private val binding: ItemDeckRowBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(deck: DeckItem, colorRes: Int) {
            binding.tvDeckName.text = deck.name
            binding.tvCardCount.text = "${deck.totalCards} cards"
            binding.tvDueBadge.text = "${deck.dueCards} due"

            // First letter of deck name for avatar
            val letter = deck.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            binding.tvAvatarLetter.text = letter

            // Set avatar background colour
            val color = ContextCompat.getColor(binding.root.context, colorRes)
            binding.avatarContainer.background.setTint(color)

            binding.root.setOnClickListener { onItemClick(deck) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDeckRowBinding.inflate(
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
