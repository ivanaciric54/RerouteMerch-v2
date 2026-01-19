package elfak.diplomski.reroutemerch.Adapters
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import elfak.diplomski.reroutemerch.Models.WishlistItem
import elfak.diplomski.reroutemerch.R

class WishlistOtherAdapter(
    private var items: List<WishlistItem>,
    private val onJobRequestClick: (WishlistItem) -> Unit,
    private val onItemClick: (WishlistItem) -> Unit
) : RecyclerView.Adapter<WishlistOtherAdapter.WishlistViewHolder>() {

    inner class WishlistViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.wishlist_card_other_avatar)
        val title: TextView = view.findViewById(R.id.wishlist_card_other_title)
        val from: TextView = view.findViewById(R.id.wishlist_card_other_from)
        val to: TextView = view.findViewById(R.id.wishlist_card_other_to)
        val date: TextView = view.findViewById(R.id.wishlist_card_other_date)
        val card: LinearLayout = view.findViewById(R.id.wishlist_card_other_textlist)
        val jobRequestButton: ImageView = view.findViewById(R.id.wishlist_card_other_requestJob)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WishlistViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.wishlist_item_card_other, parent, false)
        return WishlistViewHolder(view)
    }

    override fun onBindViewHolder(holder: WishlistViewHolder, position: Int) {
        val item = items[position]

        holder.title.text = item.title
        holder.from.text = "From: ${item.from_country}, ${item.from_city}"
        holder.to.text = "To: ${item.to_country}, ${item.to_city}"
        val formattedDate = item.date?.toDate()?.let { date ->
            java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(date) } ?: ""
        holder.date.text = "Date: ${formattedDate}"

        holder.image.load(item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
        }

        holder.card.setOnClickListener {
            onItemClick(item)
        }

        holder.image.setOnClickListener {
            onItemClick(item)
        }

        fun updateList(newList: List<WishlistItem>) {
            items = newList
            notifyDataSetChanged()
        }

        holder.jobRequestButton.setOnClickListener {
            onJobRequestClick(item)
        }

    }

    override fun getItemCount(): Int = items.size

    fun updateList(newList: List<WishlistItem>) {
        items = newList
        notifyDataSetChanged()
    }
}
