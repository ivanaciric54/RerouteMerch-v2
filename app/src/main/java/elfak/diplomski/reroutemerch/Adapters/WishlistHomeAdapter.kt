package elfak.diplomski.reroutemerch.Adapters
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import elfak.diplomski.reroutemerch.Models.HomeWishlist
import elfak.diplomski.reroutemerch.R

class WishlistHomeAdapter(
    private var items: MutableList<HomeWishlist>,
    private val onJobRequestClick: (HomeWishlist) -> Unit,
    private val onItemClick: (HomeWishlist) -> Unit
) : RecyclerView.Adapter<WishlistHomeAdapter.WishlistHomeViewHolder>() {

    inner class WishlistHomeViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.wishlist_card_other_avatar)
        val title: TextView = view.findViewById(R.id.wishlist_card_other_title)
        val from: TextView = view.findViewById(R.id.wishlist_card_other_from)
        val to: TextView = view.findViewById(R.id.wishlist_card_other_to)
        val date: TextView = view.findViewById(R.id.wishlist_card_other_date)
        val card: LinearLayout = view.findViewById(R.id.wishlist_card_other_textlist)
        val jobRequestButton: ImageView = view.findViewById(R.id.wishlist_card_other_requestJob)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WishlistHomeViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.wishlist_item_card_other, parent, false)
        return WishlistHomeViewHolder(view)
    }

    override fun onBindViewHolder(holder: WishlistHomeViewHolder, position: Int) {
        val item = items[position]

        holder.title.text = item.item.title
        holder.from.text = "From: ${item.item.from_country}, ${item.item.from_city}"
        holder.to.text = "To: ${item.item.to_country}, ${item.item.to_city}"
        val formattedDate = item.item.date?.toDate()?.let { date ->
            java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                .format(date)
        } ?: ""
        holder.date.text = "Date: ${formattedDate}"

        holder.image.load(item.item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
        }

        holder.card.setOnClickListener {
            onItemClick(item)
        }

        holder.image.setOnClickListener {
            onItemClick(item)
        }

        holder.jobRequestButton.setOnClickListener {
            onJobRequestClick(item)
        }

    }

    override fun getItemCount(): Int = items.size

    fun clear() {
        items.clear()
        notifyDataSetChanged()
    }

    fun updateData(newItems: List<HomeWishlist>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    fun addItems(newItems: List<HomeWishlist>) {
        val start = items.size
        items.addAll(newItems)
        notifyItemRangeInserted(start, newItems.size)
    }
}
