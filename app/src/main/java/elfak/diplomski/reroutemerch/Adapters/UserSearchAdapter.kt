package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import elfak.diplomski.reroutemerch.Models.PublicUser
import elfak.diplomski.reroutemerch.R



class UserSearchAdapter(
    private var users: List<PublicUser>,
    private val onUserClick: (PublicUser) -> Unit ) : RecyclerView.Adapter<UserSearchAdapter.UserViewHolder>() {

    inner class UserViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val avatar: ImageView = itemView.findViewById(R.id.timeline_card_avatar)
        val name: TextView = itemView.findViewById(R.id.timeline_card_name)
        val country: TextView = itemView.findViewById(R.id.timeline_card_country)
        val city: TextView = itemView.findViewById(R.id.timeline_card_city)
        val rating: TextView = itemView.findViewById(R.id.timeline_card_rating)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.timeline_card, parent, false)
        return UserViewHolder(v)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        val user = users[position]

        holder.name.text = "${user.name} ${user.surname}"
        holder.country.text = user.country
        holder.city.text = user.city
        val rate: Double
        if (user.rating.count == 0)
        {
            rate = 0.0
        }
        else
        {
            rate = String.format("%.1f", user.rating.average/user.rating.count).toDouble()
        }
        holder.rating.text = "Rating: ${rate}"

        if (user.profileImageUrl.isNotBlank()) {
            holder.avatar.load(user.profileImageUrl)
        } else {
            holder.avatar.setImageResource(R.drawable.baseline_account_circle_24)
        }

        holder.itemView.setOnClickListener {
            onUserClick(user)
        }

    }


    override fun getItemCount(): Int = users.size

    fun updateList(newList: List<PublicUser>) {
        users = newList
        notifyDataSetChanged()
    }
}

