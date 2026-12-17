package gg.alertoverlay.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import gg.alertoverlay.app.R
import gg.alertoverlay.app.alerts.AlertEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlertHistoryAdapter : RecyclerView.Adapter<AlertHistoryAdapter.VH>() {

    private var items: List<AlertEvent> = emptyList()
    private val timeFormat = SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())

    fun submit(list: List<AlertEvent>) {
        items = list
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_alert_history, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val e = items[position]
        val ctx = holder.itemView.context
        holder.name.text = buildString {
            append(if (e.name.isBlank()) ctx.getString(R.string.alert_history_default_name) else e.name)
            if (e.source == AlertEvent.Source.TEST) append("  ·  ").append(ctx.getString(R.string.alert_history_test_suffix))
        }
        holder.message.text = e.message.ifBlank { "—" }
        holder.message.visibility = if (e.message.isBlank()) View.GONE else View.VISIBLE
        holder.amount.text = e.amount.ifBlank { "" }
        holder.amount.visibility = if (e.amount.isBlank()) View.GONE else View.VISIBLE
        holder.time.text = timeFormat.format(Date(e.receivedAt))
    }

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val name: TextView = itemView.findViewById(R.id.itemName)
        val message: TextView = itemView.findViewById(R.id.itemMessage)
        val amount: TextView = itemView.findViewById(R.id.itemAmount)
        val time: TextView = itemView.findViewById(R.id.itemTime)
    }
}
