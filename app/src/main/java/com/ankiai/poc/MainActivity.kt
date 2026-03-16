package com.ankiai.poc

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.ankiai.poc.adapters.DeckRowAdapter
import com.ankiai.poc.databinding.ActivityMainBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home Screen — Entry point of the AnkiAI app.
 *
 * Responsibilities:
 * - Checks if AnkiDroid is installed; shows install dialog if not.
 * - Requests READ_WRITE_DATABASE permission if not granted.
 * - Loads recent decks from AnkiDroidHelper.
 * - Navigation to CreateCardsActivity and DecksActivity.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var ankiHelper: AnkiDroidHelper
    private lateinit var deckAdapter: DeckRowAdapter

    companion object {
        private const val PERMISSION_REQUEST_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ankiHelper = AnkiDroidHelper(this)

        setupNavigation()
        setupClickListeners()
        checkAnkiDroidAndLoadDecks()
    }

    override fun onResume() {
        super.onResume()
        // Reload decks each time user returns to home (cards may have been added)
        if (ankiHelper.isAnkiDroidInstalled() && ankiHelper.hasPermission()) {
            loadDecks()
        }
    }

    private fun setupNavigation() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> true // Already on home
                R.id.nav_decks -> {
                    startActivity(Intent(this, DecksActivity::class.java))
                    false // Don't change selection — let Decks handle its own nav
                }
                R.id.nav_history -> {
                    Snackbar.make(binding.root, "History coming soon!", Snackbar.LENGTH_SHORT).show()
                    false
                }
                else -> false
            }
        }
    }

    private fun setupClickListeners() {
        // Create Cards card
        binding.cardCreateCards.setOnClickListener {
            startActivity(Intent(this, CreateCardsActivity::class.java))
        }

        // Improve Cards card → goes to Decks screen
        binding.cardImproveCards.setOnClickListener {
            startActivity(Intent(this, DecksActivity::class.java))
        }

        // View All link
        binding.tvViewAll.setOnClickListener {
            startActivity(Intent(this, DecksActivity::class.java))
        }
    }

    private fun checkAnkiDroidAndLoadDecks() {
        if (!ankiHelper.isAnkiDroidInstalled()) {
            showInstallDialog()
            return
        }
        if (!ankiHelper.hasPermission()) {
            requestAnkiPermission()
            return
        }
        loadDecks()
    }

    private fun showInstallDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.ankidroid_not_installed))
            .setMessage(getString(R.string.ankidroid_not_installed_msg))
            .setPositiveButton(getString(R.string.install)) { _, _ ->
                try {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=com.ichi2.anki")
                        )
                    )
                } catch (e: Exception) {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=com.ichi2.anki")
                        )
                    )
                }
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    private fun requestAnkiPermission() {
        ActivityCompat.requestPermissions(
            this,
            arrayOf(AnkiDroidHelper.ANKI_PERMISSION),
            PERMISSION_REQUEST_CODE
        )
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadDecks()
            } else {
                Snackbar.make(
                    binding.root,
                    getString(R.string.permission_required),
                    Snackbar.LENGTH_LONG
                ).setAction("Grant") { requestAnkiPermission() }.show()
            }
        }
    }

    private fun loadDecks() {
        lifecycleScope.launch {
            val decks = withContext(Dispatchers.IO) {
                ankiHelper.getAllDecks()
            }

            if (decks.isEmpty()) {
                binding.layoutEmptyDecks.visibility = View.VISIBLE
                binding.rvRecentDecks.visibility = View.GONE
            } else {
                binding.layoutEmptyDecks.visibility = View.GONE
                binding.rvRecentDecks.visibility = View.VISIBLE
                setupDeckList(decks.take(5)) // Show max 5 recent decks on home screen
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

        deckAdapter = DeckRowAdapter(decks, avatarColors) { deck ->
            // Open AI suggestions for this deck when row clicked
            val intent = Intent(this, AISuggestionsActivity::class.java).apply {
                putExtra(AISuggestionsActivity.EXTRA_DECK_ID, deck.id)
                putExtra(AISuggestionsActivity.EXTRA_DECK_NAME, deck.name)
            }
            startActivity(intent)
        }

        binding.rvRecentDecks.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = deckAdapter
            isNestedScrollingEnabled = false
        }
    }
}
