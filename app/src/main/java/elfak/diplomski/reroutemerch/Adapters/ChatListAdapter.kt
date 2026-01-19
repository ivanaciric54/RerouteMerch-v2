package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import elfak.diplomski.reroutemerch.Models.ChatListItem
import elfak.diplomski.reroutemerch.R

class ChatListAdapter(
    private var chatItems: List<ChatListItem>,
    private val onChatClick: (ChatListItem) -> Unit
) : RecyclerView.Adapter<ChatListAdapter.ChatViewHolder>() {

    inner class ChatViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        val avatar: ImageView = v.findViewById(R.id.chat_card_avatar)
        val name: TextView = v.findViewById(R.id.chat_card_name)
        val lastMessage: TextView = v.findViewById(R.id.chat_card_last_message)
        val date: TextView = v.findViewById(R.id.chat_card_laste_message_date)
        val unreadDot: View = itemView.findViewById(R.id.chat_unread_badge)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.chat_card, parent, false)
        return ChatViewHolder(v)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val item = chatItems[position]

        holder.name.text = item.otherUserName
        holder.lastMessage.text = item.lastMessage
        holder.date.text = item.lastMessageDate

        if (!item.otherUserAvatarUrl.isNullOrEmpty()) {
            holder.avatar.load(item.otherUserAvatarUrl)
        }

        if (item.unread) {
            holder.name.setTypeface(null, android.graphics.Typeface.BOLD)
            holder.lastMessage.setTypeface(null, android.graphics.Typeface.BOLD)
            holder.date.setTypeface(null, android.graphics.Typeface.BOLD)

            holder.unreadDot.visibility = View.VISIBLE
        } else {
            holder.name.setTypeface(null, android.graphics.Typeface.NORMAL)
            holder.lastMessage.setTypeface(null, android.graphics.Typeface.NORMAL)
            holder.date.setTypeface(null, android.graphics.Typeface.NORMAL)

            holder.unreadDot.visibility = View.GONE
        }

        holder.unreadDot.visibility =
            if (item.unread) View.VISIBLE else View.GONE

        holder.itemView.setOnClickListener {
            onChatClick(item)
        }
    }

    override fun getItemCount() = chatItems.size

    fun updateList(newChatList: List<ChatListItem>) {
        chatItems = newChatList
        notifyDataSetChanged()
    }
}
