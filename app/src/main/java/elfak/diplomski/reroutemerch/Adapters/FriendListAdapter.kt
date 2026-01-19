package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import elfak.diplomski.reroutemerch.Models.User
import elfak.diplomski.reroutemerch.R
import elfak.diplomski.reroutemerch.databinding.FriendListCardBinding
import coil.load

class FriendListAdapter(
    private var friends: List<User>,
    private val onUserClick: (User) -> Unit
) : RecyclerView.Adapter<FriendListAdapter.FriendViewHolder>() {

    inner class FriendViewHolder(val binding: FriendListCardBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FriendViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = FriendListCardBinding.inflate(inflater, parent, false)
        return FriendViewHolder(binding)
    }

    override fun onBindViewHolder(holder: FriendViewHolder, position: Int) {
        val user = friends[position]

        holder.binding.friendListCardName.text = "${user.name} ${user.surname}"
        holder.binding.friendListCardCountry.text = user.country
        holder.binding.friendListCardCity.text = user.city
        val rate: Double
        if (user.rating.count == 0)
        {
            rate = 0.0
        }
        else
        {
            rate = String.format("%.1f", user.rating.average/user.rating.count).toDouble()
        }
        holder.binding.friendListCardRating.text = "Rating: ${rate}"
        holder.binding.friendListCardAvatar.load(user.profileImageUrl) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
            crossfade(true)
        }

        holder.binding.root.setOnClickListener {
            this@FriendListAdapter.onUserClick(user)
        }
    }

    override fun getItemCount(): Int = friends.size

    fun updateList(newFriends: List<User>) {
        friends = newFriends
        notifyDataSetChanged()
    }
}
