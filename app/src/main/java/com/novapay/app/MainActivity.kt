package com.novapay.app

import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MenuItem
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.snackbar.Snackbar
import com.novapay.app.databinding.ActivityMainBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var nfcAdapter: NfcAdapter? = null
    private lateinit var pendingIntent: PendingIntent
    private var isAwaitingNfcPayment = false
    private var currentAmount = 0.0
    private val cadFormat = NumberFormat.getCurrencyInstance(Locale.CANADA_FRENCH)
    private lateinit var transactionAdapter: TransactionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Init Stripe
        StripeManager.init(this)

        // Setup NFC
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        setupNfcPendingIntent()

        // Check NFC availability
        checkNfcStatus()

        // Setup UI listeners
        setupUI()

        // Load transaction history preview
        loadRecentTransactions()
    }

    private fun setupNfcPendingIntent() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    private fun checkNfcStatus() {
        when {
            nfcAdapter == null -> {
                binding.nfcStatusChip.text = "NFC non disponible"
                binding.nfcStatusChip.setChipBackgroundColorResource(R.color.error_light)
                binding.nfcStatusIcon.text = "❌"
            }
            !nfcAdapter!!.isEnabled -> {
                binding.nfcStatusChip.text = "NFC désactivé"
                binding.nfcStatusChip.setChipBackgroundColorResource(R.color.warning_light)
                binding.nfcStatusIcon.text = "⚠️"
                showEnableNfcSnackbar()
            }
            else -> {
                binding.nfcStatusChip.text = "NFC actif"
                binding.nfcStatusChip.setChipBackgroundColorResource(R.color.green_light)
                binding.nfcStatusIcon.text = "✓"
            }
        }
    }

    private fun setupUI() {
        // Setup transaction adapter
        transactionAdapter = TransactionAdapter()
        binding.recentTransactions.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
        binding.recentTransactions.adapter = transactionAdapter

        // Amount keypad
        binding.keypad0.setOnClickListener { appendDigit("0") }
        binding.keypad1.setOnClickListener { appendDigit("1") }
        binding.keypad2.setOnClickListener { appendDigit("2") }
        binding.keypad3.setOnClickListener { appendDigit("3") }
        binding.keypad4.setOnClickListener { appendDigit("4") }
        binding.keypad5.setOnClickListener { appendDigit("5") }
        binding.keypad6.setOnClickListener { appendDigit("6") }
        binding.keypad7.setOnClickListener { appendDigit("7") }
        binding.keypad8.setOnClickListener { appendDigit("8") }
        binding.keypad9.setOnClickListener { appendDigit("9") }
        binding.keypadDot.setOnClickListener { appendDigit(".") }
        binding.keypadDelete.setOnClickListener { deleteDigit() }
        binding.keypadClear.setOnClickListener { clearAmount() }

        // Charge button
        binding.btnCharge.setOnClickListener {
            if (currentAmount <= 0) {
                showToast("Entrez un montant")
                return@setOnClickListener
            }
            startNfcPayment()
        }

        // Quick amount buttons
        binding.quickAmount5.setOnClickListener { setQuickAmount(5.0) }
        binding.quickAmount10.setOnClickListener { setQuickAmount(10.0) }
        binding.quickAmount20.setOnClickListener { setQuickAmount(20.0) }
        binding.quickAmount50.setOnClickListener { setQuickAmount(50.0) }

        // Navigation
        binding.btnHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // Cancel NFC payment
        binding.btnCancelNfc.setOnClickListener {
            cancelNfcPayment()
        }
    }

    private var amountStr = ""

    private fun appendDigit(digit: String) {
        if (digit == "." && amountStr.contains(".")) return
        if (amountStr.contains(".")) {
            val decimals = amountStr.substringAfter(".")
            if (decimals.length >= 2) return
        }
        if (amountStr.isEmpty() && digit == "0") return
        amountStr += digit
        updateAmountDisplay()
    }

    private fun deleteDigit() {
        if (amountStr.isNotEmpty()) {
            amountStr = amountStr.dropLast(1)
            updateAmountDisplay()
        }
    }

    private fun clearAmount() {
        amountStr = ""
        updateAmountDisplay()
    }

    private fun setQuickAmount(amount: Double) {
        amountStr = amount.toInt().toString()
        updateAmountDisplay()
    }

    private fun updateAmountDisplay() {
        currentAmount = amountStr.toDoubleOrNull() ?: 0.0
        val display = if (amountStr.isEmpty()) "0,00 $" else formatAmount(amountStr)
        binding.amountDisplay.text = display
        binding.btnCharge.isEnabled = currentAmount > 0
        binding.btnCharge.alpha = if (currentAmount > 0) 1f else 0.5f
    }

    private fun formatAmount(raw: String): String {
        val num = raw.toDoubleOrNull() ?: 0.0
        return String.format(Locale.CANADA_FRENCH, "%.2f $", num)
    }

    private fun startNfcPayment() {
        if (nfcAdapter == null || !nfcAdapter!!.isEnabled) {
            showEnableNfcSnackbar()
            return
        }
        isAwaitingNfcPayment = true
        binding.paymentPanel.visibility = View.GONE
        binding.nfcWaitPanel.visibility = View.VISIBLE
        binding.nfcAmount.text = formatAmount(amountStr)
        animateNfcWave()
    }

    private fun cancelNfcPayment() {
        isAwaitingNfcPayment = false
        binding.nfcWaitPanel.visibility = View.GONE
        binding.paymentPanel.visibility = View.VISIBLE
    }

    private fun animateNfcWave() {
        lifecycleScope.launch {
            while (isAwaitingNfcPayment) {
                binding.nfcWave1.animate().scaleX(1.8f).scaleY(1.8f).alpha(0f).setDuration(1200).start()
                delay(300)
                binding.nfcWave2.animate().scaleX(1.8f).scaleY(1.8f).alpha(0f).setDuration(1200).start()
                delay(300)
                binding.nfcWave1.scaleX = 1f; binding.nfcWave1.scaleY = 1f; binding.nfcWave1.alpha = 0.6f
                binding.nfcWave2.scaleX = 1f; binding.nfcWave2.scaleY = 1f; binding.nfcWave2.alpha = 0.3f
                delay(600)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (!isAwaitingNfcPayment) return

        val action = intent.action
        if (NfcAdapter.ACTION_TAG_DISCOVERED == action ||
            NfcAdapter.ACTION_NDEF_DISCOVERED == action ||
            NfcAdapter.ACTION_TECH_DISCOVERED == action) {

            val tag = intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG)
            tag?.let { processNfcPayment(it) }
        }
    }

    private fun processNfcPayment(tag: Tag) {
        isAwaitingNfcPayment = false
        vibrateSuccess()

        binding.nfcWaitPanel.visibility = View.GONE
        binding.processingPanel.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                // Simulate payment processing with Stripe
                val amountCents = (currentAmount * 100).toLong()
                val result = StripeManager.createPaymentIntent(amountCents)

                delay(1500) // Simulate network call

                if (result.success) {
                    showPaymentSuccess()
                    TransactionStore.add(
                        Transaction(
                            amount = currentAmount,
                            currency = "CAD",
                            status = "Approuvé",
                            method = "NFC",
                            cardLast4 = tag.id.takeLast(4).joinToString("") { "%02X".format(it) }.take(4),
                            paymentIntentId = result.paymentIntentId
                        )
                    )
                    loadRecentTransactions()
                } else {
                    showPaymentError(result.error ?: "Paiement refusé")
                }
            } catch (e: Exception) {
                showPaymentError("Erreur de connexion")
            }
        }
    }

    private fun showPaymentSuccess() {
        binding.processingPanel.visibility = View.GONE
        binding.successPanel.visibility = View.VISIBLE
        binding.successAmount.text = formatAmount(amountStr)
        vibrateSuccess()

        lifecycleScope.launch {
            delay(3000)
            binding.successPanel.visibility = View.GONE
            binding.paymentPanel.visibility = View.VISIBLE
            clearAmount()
        }
    }

    private fun showPaymentError(message: String) {
        binding.processingPanel.visibility = View.GONE
        binding.paymentPanel.visibility = View.VISIBLE
        vibratError()
        Snackbar.make(binding.root, "❌ $message", Snackbar.LENGTH_LONG)
            .setBackgroundTint(ContextCompat.getColor(this, R.color.error))
            .setTextColor(ContextCompat.getColor(this, android.R.color.white))
            .show()
    }

    private fun loadRecentTransactions() {
        val recent = TransactionStore.getAll().takeLast(3).reversed()
        if (recent.isEmpty()) {
            binding.recentTransactions.visibility = View.GONE
            binding.emptyTransactions.visibility = View.VISIBLE
        } else {
            binding.recentTransactions.visibility = View.VISIBLE
            binding.emptyTransactions.visibility = View.GONE
            transactionAdapter.submitList(recent)
        }
    }

    private fun showEnableNfcSnackbar() {
        Snackbar.make(binding.root, "Activez le NFC dans les paramètres", Snackbar.LENGTH_LONG)
            .setAction("Paramètres") {
                startActivity(Intent(android.provider.Settings.ACTION_NFC_SETTINGS))
            }.show()
    }

    private fun vibrateSuccess() {
        val vibrator = getSystemService(Vibrator::class.java)
        vibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 100, 50, 100), -1))
    }

    private fun vibratError() {
        val vibrator = getSystemService(Vibrator::class.java)
        vibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.enableForegroundDispatch(this, pendingIntent, null, null)
        checkNfcStatus()
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }
}
