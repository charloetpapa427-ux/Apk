package com.novapay.app

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.novapay.app.databinding.ItemTransactionBinding

class TransactionAdapter(
    private val onClick: ((Transaction) -> Unit)? = null
) : ListAdapter<Transaction, TransactionAdapter.ViewHolder>(DIFF) {

    inner class ViewHolder(private val b: ItemTransactionBinding) :
        RecyclerView.ViewHolder(b.root) {

        fun bind(tx: Transaction) {
            b.txAmount.text = tx.formattedAmount()
            b.txDate.text = tx.formattedDate()
            b.txMethod.text = "•••• ${tx.cardLast4} · ${tx.method}"
            b.txStatus.text = tx.status

            val color = if (tx.isApproved()) R.color.green else R.color.error
            b.txStatus.setTextColor(ContextCompat.getColor(b.root.context, color))
            b.txStatusDot.setColorFilter(ContextCompat.getColor(b.root.context, color))

            b.root.setOnClickListener { onClick?.invoke(tx) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemTransactionBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<Transaction>() {
            override fun areItemsTheSame(a: Transaction, b: Transaction) = a.id == b.id
            override fun areContentsTheSame(a: Transaction, b: Transaction) = a == b
        }
    }
}
