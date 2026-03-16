package com.ankiai.poc

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ankiai.poc.adapters.DeckListAdapter
import com.ankiai.poc.databinding.ActivityDecksBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Your Decks Screen
 *
 * Displays all AnkiDroid decks with their card counts and due counts.
 * Allows navigation to AISuggestionsActivity for a specific deck.
 *
 * NOTE: Creating new decks via the ContentProvider API is not officially supported.
 * The "Create New Deck" option will show a message explaining this limitation.
 *
 * The ContentProvider does NOT support:
 * - DELETE operations
 * - UPDATE operations
 * - Creating decks directly (decks must be created in AnkiDroid itself)
 */
class DecksActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDecksBinding
    private lateinit var ankiHelper: AnkiDroidHelper
    private lateinit var deckAdapter: DeckListAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDecksBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ankiHelper = AnkiDroidHelper(this)

        setupNavigation()
        setupClickListeners()
        loadDecks()
    }

    override fun onResume() {
        super.onResume()
        loadDecks()
    }

    private fun setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    })
                    false
                }
                R.id.nav_decks -> true  // Already here
                R.id.nav_history -> {
                    Snackbar.make(binding.root, "History coming soon!", Snackbar.LENGTH_SHORT).show()
                    false
                }
                else -> false
            }
        }
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener { finish() }

        // Both top + icon and FAB open the same "create deck" info dialog
        binding.btnAdd.setOnClickListener { showCreateDeckDialog() }
        binding.fab.setOnClickListener { showCreateDeckDialog() }
    }

    /**
     * The ContentProvider API does not support creating decks programmatically.
     * We show an informational dialog explaining this limitation.
     */
    private fun showCreateDeckDialog() {
        val inputField = android.widget.EditText(this).apply {
            hint = getString(R.string.deck_name_hint)
        }

        val container = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            val padding = (16 * resources.displayMetrics.density).toInt()
            setPadding(padding, padding / 2, padding, 0)
            addView(inputField)
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.create_deck))
            .setMessage(
                "⚠️ API Limitation: AnkiDroid's ContentProvider does not support creating " +
                "decks programmatically. Please create the deck in AnkiDroid first, " +
                "then it will appear here automatically."
            )
            .setView(container)
            .setPositiveButton("Open AnkiDroid") { _, _ ->
                try {
                    val launchIntent = packageManager.getLaunchIntentForPackage("com.ichi2.anki")
                    if (launchIntent != null) startActivity(launchIntent)
                    else Snackbar.make(binding.root, "AnkiDroid not installed", Snackbar.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Snackbar.make(binding.root, "Could not open AnkiDroid", Snackbar.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun loadDecks() {
        lifecycleScope.launch {
            val decks = withContext(Dispatchers.IO) {
                ankiHelper.getAllDecks()
            }

            if (decks.isEmpty()) {
                binding.layoutEmptyState.visibility = View.VISIBLE
                binding.rvDecks.visibility = View.GONE
            } else {
                binding.layoutEmptyState.visibility = View.GONE
                binding.rvDecks.visibility = View.VISIBLE
                setupDeckList(decks)
            }
        }
    }

    private fun setupDeckList(decks: List<DeckItem>) {
        val avatarColors = listOf(
            R.color.avatar_blue,
            R.color.avatar_orange,
            R.color.avatar_purple,
            R.color.avatar_green,
            R.color.avatar_teal,
            R.color.avatar_red,
            R.color.avatar_pink,
            R.color.avatar_indigo
        )

        deckAdapter = DeckListAdapter(decks, avatarColors) { deck ->
            val intent = Intent(this, AISuggestionsActivity::class.java).apply {
                putExtra(AISuggestionsActivity.EXTRA_DECK_ID, deck.id)
                putExtra(AISuggestionsActivity.EXTRA_DECK_NAME, deck.name)
            }
            startActivity(intent)
        }

        binding.rvDecks.apply {
            layoutManager = LinearLayoutManager(this@DecksActivity)
            adapter = deckAdapter
        }
    }
}
