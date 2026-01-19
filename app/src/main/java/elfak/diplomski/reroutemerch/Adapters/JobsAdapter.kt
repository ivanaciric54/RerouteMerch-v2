package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import elfak.diplomski.reroutemerch.Models.JobPackageItem
import elfak.diplomski.reroutemerch.Models.WishlistItem
import elfak.diplomski.reroutemerch.R

class JobsAdapter(
    private var items: MutableList<JobPackageItem>,
    private val onItemClick: (JobPackageItem) -> Unit,
    private val onCancelJobClick: (JobPackageItem) -> Unit
) : RecyclerView.Adapter<JobsAdapter.JobsViewHolder>() {

    inner class JobsViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.wishlist_card_avatar)
        val title: TextView = view.findViewById(R.id.wishlist_card_title)
        val country: TextView = view.findViewById(R.id.wishlist_card_from)
        val city: TextView = view.findViewById(R.id.wishlist_card_to)
        val date: TextView = view.findViewById(R.id.wishlist_card_date)
        val cancelButton: ImageView = view.findViewById(R.id.wishlist_card_itemDelete)
        val card: LinearLayout = view.findViewById(R.id.wishlist_card_textlist)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): JobsViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.wishlist_list_card, parent, false)
        return JobsViewHolder(view)
    }

    override fun onBindViewHolder(holder: JobsViewHolder, position: Int) {
        val item = items[position]

        holder.title.text = item.item.title
        holder.country.text = "From: ${item.item.from_country}, ${item.item.from_city}"
        holder.city.text = "To: ${item.item.to_country}, ${item.item.to_city}"
        val formattedDate = item.item.date?.toDate()?.let { date ->
            java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                .format(date)
        } ?: ""
        holder.date.text = "Date: ${formattedDate}"

        holder.image.load(item.item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
        }

        holder.cancelButton.setOnClickListener {
            onCancelJobClick(item)
        }
        holder.card.setOnClickListener {
            onItemClick(item)
        }
        holder.image.setOnClickListener {
            onItemClick(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateList(newList: List<JobPackageItem>) {
        items.clear()
        items.addAll(newList)
        notifyDataSetChanged()
    }

    fun removeItem(item: JobPackageItem) {
        val index = items.indexOfFirst { it.item.id == item.item.id }
        if (index != -1) {
            items.removeAt(index)
            notifyItemRemoved(index)
        }
    }
}