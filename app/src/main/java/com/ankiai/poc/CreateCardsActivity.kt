package com.ankiai.poc

import android.app.ProgressDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.ankiai.poc.databinding.ActivityCreateCardsBinding
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Create Cards Screen
 *
 * Allows the user to select an input type (Text, Topic, URL, Image) and enter
 * content to be processed by GeminiHelper.generateCards().
 *
 * On success → navigates to ReviewCardsActivity passing the generated card list.
 * On failure → shows an error Snackbar.
 */
class CreateCardsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreateCardsBinding
    private val geminiHelper = GeminiHelper()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreateCardsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupChipListeners()
        setupCharacterCounter()
        setupClickListeners()
    }

    private fun setupChipListeners() {
        binding.chipGroupInputType.setOnCheckedStateChangeListener { _, checkedIds ->
            val hint = when {
                checkedIds.contains(R.id.chipText) -> getString(R.string.hint_text)
                checkedIds.contains(R.id.chipTopic) -> getString(R.string.hint_topic)
                checkedIds.contains(R.id.chipUrl) -> getString(R.string.hint_url)
                checkedIds.contains(R.id.chipImage) -> getString(R.string.hint_image)
                else -> getString(R.string.hint_text)
            }
            binding.etInputText.hint = hint
        }
    }

    private fun setupCharacterCounter() {
        binding.etInputText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val length = s?.length ?: 0
                binding.tvCharCount.text = "$length / 5000"
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnGenerateCards.setOnClickListener {
            val inputText = binding.etInputText.text.toString().trim()
            if (inputText.isEmpty()) {
                Snackbar.make(
                    binding.root,
                    getString(R.string.error_empty_input),
                    Snackbar.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            generateCards(inputText)
        }
    }

    @Suppress("DEPRECATION")
    private fun generateCards(inputText: String) {
        // Show progress dialog while API call is in flight
        val progressDialog = ProgressDialog(this).apply {
            setMessage("Generating cards…")
            isIndeterminate = true
            setCancelable(false)
            show()
        }

        lifecycleScope.launch {
            val cards = geminiHelper.generateCards(inputText)
            progressDialog.dismiss()

            if (cards.isEmpty()) {
                val errorMsg = geminiHelper.lastError ?: getString(R.string.error_generating)
                Snackbar.make(
                    binding.root,
                    errorMsg,
                    Snackbar.LENGTH_LONG
                ).show()
                return@launch
            }

            // Navigate to ReviewCardsActivity with generated cards
            val intent = Intent(this@CreateCardsActivity, ReviewCardsActivity::class.java).apply {
                putExtra(ReviewCardsActivity.EXTRA_CARDS, ArrayList(cards))
            }
            startActivity(intent)
        }
    }
}
