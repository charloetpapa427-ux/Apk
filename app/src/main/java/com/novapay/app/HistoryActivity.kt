package com.novapay.app

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.novapay.app.databinding.ActivityHistoryBinding
import java.util.Locale

class HistoryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHistoryBinding
    private val adapter = TransactionAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Historique"

        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.recyclerView.adapter = adapter

        val transactions = TransactionStore.getAll()
        adapter.submitList(transactions)

        val total = TransactionStore.getTotalToday()
        val count = TransactionStore.getCountToday()
        binding.totalToday.text = String.format(Locale.CANADA_FRENCH, "%.2f $", total)
        binding.countToday.text = "$count transaction${if (count > 1) "s" else ""} aujourd'hui"
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
