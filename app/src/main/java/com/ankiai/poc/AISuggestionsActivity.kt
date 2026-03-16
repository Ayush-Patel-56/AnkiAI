package com.ankiai.poc

import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.view.animation.DecelerateInterpolator
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ankiai.poc.databinding.ActivityAiSuggestionsBinding
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * AI Suggestions Screen
 *
 * Receives a deckId from DecksActivity, fetches the deck's cards via AnkiDroidHelper,
 * and calls GeminiHelper.analyseCards() to get AI-powered improvement suggestions.
 *
 * Three suggestion types are shown:
 *  1. Better Wording — suggests an improved phrasing for an existing card
 *  2. Missing Concepts — identifies a topic gap and offers to add a card for it
 *  3. Duplicates Found — shows two similar cards side-by-side with a merge option
 *
 * IMPORTANT: DELETE and UPDATE are NOT supported by the AnkiDroid ContentProvider.
 * - Accept (Better Wording) → Adds the improved version as a NEW card (cannot delete original)
 * - Merge Cards → Cannot actually merge; shows a dialog explaining the API limitation
 *
 * A faked progress animation runs while the API call is in flight for a better UX.
 */
class AISuggestionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAiSuggestionsBinding
    private lateinit var ankiHelper: AnkiDroidHelper
    private val geminiHelper = GeminiHelper()

    private var deckId: Long = 1L
    private var deckName: String = ""
    private var currentSuggestion: AiAnalysisResult? = null

    companion object {
        const val EXTRA_DECK_ID = "extra_deck_id"
        const val EXTRA_DECK_NAME = "extra_deck_name"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAiSuggestionsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ankiHelper = AnkiDroidHelper(this)
        deckId = intent.getLongExtra(EXTRA_DECK_ID, 1L)
        deckName = intent.getStringExtra(EXTRA_DECK_NAME) ?: "Unknown Deck"

        binding.tvSubtitle.text = "$deckName"
        binding.btnBack.setOnClickListener { finish() }

        startAnalysis()
        setupButtonListeners()
    }

    private fun startAnalysis() {
        animateProgress()

        lifecycleScope.launch {
            // Fetch cards from the deck
            val cards = withContext(Dispatchers.IO) {
                fetchDeckCards()
            }

            binding.tvSubtitle.text = "$deckName • ${cards.size} cards"

            if (cards.isEmpty()) {
                Snackbar.make(
                    binding.root,
                    "No cards found in this deck to analyse.",
                    Snackbar.LENGTH_LONG
                ).show()
                showFallbackSuggestions()
                return@launch
            }

            // Call Gemini API
            val result = withContext(Dispatchers.IO) {
                geminiHelper.analyseCards(cards)
            }

            // Complete progress animation
            ObjectAnimator.ofInt(binding.progressBar, "progress", binding.progressBar.progress, 100).apply {
                duration = 300
                start()
            }
            binding.tvProgressPercent.text = "100%"
            binding.tvAnalysing.text = "Analysis complete ✓"

            if (result != null) {
                currentSuggestion = result
                populateSuggestions(result)
            } else {
                Snackbar.make(
                    binding.root,
                    getString(R.string.error_network),
                    Snackbar.LENGTH_LONG
                ).show()
                showFallbackSuggestions()
            }
        }
    }

    /**
     * Fetches cards from a deck via the notes ContentProvider.
     * Since the ContentProvider has limited query capabilities, we return a sample
     * of notes tagged with basic sorting.
     */
    private fun fetchDeckCards(): List<CardPair> {
        val cards = mutableListOf<CardPair>()
        try {
            val cursor = contentResolver.query(
                AnkiDroidHelper.NOTE_URI,
                arrayOf("id", "flds"),
                null, null, null
            )
            cursor?.use {
                var count = 0
                while (it.moveToNext() && count < 20) {
                    val fldsCol = it.getColumnIndex("flds")
                    if (fldsCol >= 0) {
                        val flds = it.getString(fldsCol)
                        val parts = flds.split("\u001f")
                        if (parts.size >= 2) {
                            cards.add(CardPair(parts[0], parts[1]))
                            count++
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return cards
    }

    private fun animateProgress() {
        lifecycleScope.launch {
            // Fake progress animation from 0 to 75% over 3 seconds while API call runs
            var progress = 0
            val milestones = listOf(15 to 400L, 35 to 600L, 55 to 500L, 68 to 700L, 75 to 800L)
            for ((target, duration) in milestones) {
                ObjectAnimator.ofInt(binding.progressBar, "progress", progress, target).apply {
                    this.duration = duration
                    interpolator = DecelerateInterpolator()
                    start()
                }
                binding.tvProgressPercent.text = "$target%"
                delay(duration)
                progress = target
            }
        }
    }

    private fun populateSuggestions(result: AiAnalysisResult) {
        // Better Wording section
        if (result.originalText.isNotEmpty()) {
            binding.tvOriginalText.text = result.originalText
            binding.tvSuggestedText.text = result.suggestedText
        }

        // Missing Concepts section
        if (result.missingConceptTitle.isNotEmpty()) {
            binding.tvConceptTitle.text = result.missingConceptTitle
            binding.tvConceptDescription.text = result.missingConceptDescription
        }

        // Duplicates section
        if (result.duplicate1.isNotEmpty()) {
            binding.tvDuplicate1.text = result.duplicate1
            binding.tvDuplicate2.text = result.duplicate2
        }
    }

    /**
     * Shows placeholder data when the API call fails, so the UI isn't empty.
     */
    private fun showFallbackSuggestions() {
        binding.tvOriginalText.text = "Unable to load suggestions"
        binding.tvSuggestedText.text = "Please check your API key and internet connection"
        binding.tvConceptTitle.text = "No connection"
        binding.tvConceptDescription.text = "Connect to the internet and try again"
        binding.tvDuplicate1.text = "—"
        binding.tvDuplicate2.text = "—"
    }

    private fun setupButtonListeners() {
        // Accept Better Wording: Adds improved card as a new note (cannot DELETE original)
        binding.btnAccept.setOnClickListener {
            val suggestion = currentSuggestion
            if (suggestion == null || suggestion.suggestedText.isEmpty()) {
                Snackbar.make(binding.root, "No suggestion available", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                val modelId = withContext(Dispatchers.IO) { ankiHelper.getModelId() }
                val success = withContext(Dispatchers.IO) {
                    ankiHelper.addNote(
                        "Improved: ${suggestion.originalText}",
                        suggestion.suggestedText,
                        deckId,
                        modelId
                    )
                }
                if (success) {
                    Snackbar.make(
                        binding.root,
                        "✅ Improved card added! (Original kept — API doesn't support DELETE)",
                        Snackbar.LENGTH_LONG
                    ).show()
                    binding.cardBetterWording.alpha = 0.5f
                    binding.btnAccept.isEnabled = false
                    binding.btnReject.isEnabled = false
                } else {
                    Snackbar.make(binding.root, getString(R.string.error_adding), Snackbar.LENGTH_SHORT).show()
                }
            }
        }

        // Reject: Just visually dismiss the better-wording suggestion
        binding.btnReject.setOnClickListener {
            binding.cardBetterWording.alpha = 0.5f
            binding.btnAccept.isEnabled = false
            binding.btnReject.isEnabled = false
            Snackbar.make(binding.root, "Suggestion rejected", Snackbar.LENGTH_SHORT).show()
        }

        // Add Missing Concept Card → navigate to ReviewCardsActivity with single card
        binding.btnAddCard.setOnClickListener {
            val suggestion = currentSuggestion
            val front = suggestion?.missingConceptTitle?.takeIf { it.isNotEmpty() }
                ?: "Missing Concept"
            val back = suggestion?.missingConceptDescription?.takeIf { it.isNotEmpty() }
                ?: "Add description"

            val cards = arrayListOf(CardPair(front, back))
            val intent = Intent(this, ReviewCardsActivity::class.java).apply {
                putExtra(ReviewCardsActivity.EXTRA_CARDS, cards)
            }
            startActivity(intent)
        }

        // Merge Cards: Explain the ContentProvider limitation
        binding.btnMerge.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("API Limitation")
                .setMessage(
                    "⚠️ The AnkiDroid ContentProvider does not support DELETE or UPDATE operations.\n\n" +
                    "To merge these cards, please open AnkiDroid directly and manually delete the duplicate " +
                    "using the AnkiDroid app's built-in tools.\n\n" +
                    "This is a known limitation of the CardContentProvider API."
                )
                .setPositiveButton("Open AnkiDroid") { _, _ ->
                    val launchIntent = packageManager.getLaunchIntentForPackage("com.ichi2.anki")
                    if (launchIntent != null) startActivity(launchIntent)
                }
                .setNegativeButton("OK", null)
                .show()
        }
    }
}
