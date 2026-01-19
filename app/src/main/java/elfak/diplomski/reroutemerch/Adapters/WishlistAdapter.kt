package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import elfak.diplomski.reroutemerch.Models.WishlistItem
import elfak.diplomski.reroutemerch.R


class WishlistAdapter(
    private var items: MutableList<WishlistItem>,
    private val onItemClick: (WishlistItem) -> Unit,
    private val onDeleteClick: (WishlistItem) -> Unit
) : RecyclerView.Adapter<WishlistAdapter.WishlistViewHolder>() {

    inner class WishlistViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.wishlist_card_avatar)
        val title: TextView = view.findViewById(R.id.wishlist_card_title)
        val country: TextView = view.findViewById(R.id.wishlist_card_from)
        val city: TextView = view.findViewById(R.id.wishlist_card_to)
        val date: TextView = view.findViewById(R.id.wishlist_card_date)
        val deleteButton: ImageView = view.findViewById(R.id.wishlist_card_itemDelete)
        val card: LinearLayout = view.findViewById(R.id.wishlist_card_textlist)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WishlistViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.wishlist_list_card, parent, false)
        return WishlistViewHolder(view)
    }

    override fun onBindViewHolder(holder: WishlistViewHolder, position: Int) {
        val item = items[position]

        holder.title.text = item.title
        holder.country.text = "From: ${item.from_country}, ${item.from_city}"
        holder.city.text = "To: ${item.to_country}, ${item.to_city}"
        val formattedDate = item.date?.toDate()?.let { date ->
            java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                .format(date)
        } ?: ""
        holder.date.text = "Date: ${formattedDate}"

        holder.image.load(item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
        }

        holder.deleteButton.setOnClickListener {
            onDeleteClick(item)
        }
        holder.card.setOnClickListener {
            onItemClick(item)
        }
        holder.image.setOnClickListener {
            onItemClick(item)
        }
    }

    override fun getItemCount(): Int = items.size

    fun updateList(newList: List<WishlistItem>) {
        items.clear()
        items.addAll(newList)
        notifyDataSetChanged()
    }

    fun removeItem(item: WishlistItem) {
        val index = items.indexOfFirst { it.id == item.id }
        if (index != -1) {
            items.removeAt(index)
            notifyItemRemoved(index)
        }
    }

}
