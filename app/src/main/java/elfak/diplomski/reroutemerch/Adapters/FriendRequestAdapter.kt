package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import elfak.diplomski.reroutemerch.Models.PublicUser
import elfak.diplomski.reroutemerch.Models.User
import elfak.diplomski.reroutemerch.R

class FriendRequestAdapter(
    private var users: List<User>,
    private val onAccept: (User) -> Unit,
    private val onDecline: (User) -> Unit
) : RecyclerView.Adapter<FriendRequestAdapter.RequestViewHolder>() {

    inner class RequestViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        val avatar: ImageView = v.findViewById(R.id.friend_request_list_card_avatar)
        val name: TextView = v.findViewById(R.id.friend_request_list_card_name)
        val country: TextView = v.findViewById(R.id.friend_request_list_card_country)
        val city: TextView = v.findViewById(R.id.friend_request_list_card_city)
        val rating: TextView = v.findViewById(R.id.friend_request_list_card_rating)
        val accept: ImageView = v.findViewById(R.id.friend_request_list_card_check)
        val decline: ImageView = v.findViewById(R.id.friend_request_list_card_cancel)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RequestViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.friend_request_list_card, parent, false)
        return RequestViewHolder(v)
    }

    override fun onBindViewHolder(holder: RequestViewHolder, position: Int) {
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

        if (user.profileImageUrl.isNotBlank())
            holder.avatar.load(user.profileImageUrl)

        holder.accept.setOnClickListener { onAccept(user) }
        holder.decline.setOnClickListener { onDecline(user) }
    }

    override fun getItemCount() = users.size

    fun updateList(newList: List<User>) {
        users = newList
        notifyDataSetChanged()
    }
}
