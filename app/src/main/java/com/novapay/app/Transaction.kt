package com.novapay.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Transaction(
    val id: String = System.currentTimeMillis().toString(),
    val amount: Double,
    val currency: String = "CAD",
    val status: String,
    val method: String = "NFC",
    val cardLast4: String = "****",
    val paymentIntentId: String? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    fun formattedAmount(): String =
        String.format(Locale.CANADA_FRENCH, "%.2f $", amount)

    fun formattedDate(): String {
        val sdf = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.CANADA_FRENCH)
        return sdf.format(Date(timestamp))
    }

    fun formattedTime(): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.CANADA_FRENCH)
        return sdf.format(Date(timestamp))
    }

    fun isApproved() = status.equals("Approuvé", ignoreCase = true)
}

object TransactionStore {
    private val transactions = mutableListOf<Transaction>()

    fun add(transaction: Transaction) {
        transactions.add(0, transaction)
    }

    fun getAll(): List<Transaction> = transactions.toList()

    fun getTotalToday(): Double {
        val today = System.currentTimeMillis() - 86_400_000
        return transactions
            .filter { it.timestamp >= today && it.isApproved() }
            .sumOf { it.amount }
    }

    fun getCountToday(): Int {
        val today = System.currentTimeMillis() - 86_400_000
        return transactions.count { it.timestamp >= today && it.isApproved() }
    }
}
