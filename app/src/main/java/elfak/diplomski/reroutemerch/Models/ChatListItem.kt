package elfak.diplomski.reroutemerch.Models

data class ChatListItem(
    val chatId: String,
    val otherUserId: String,
    val otherUserName: String,
    val otherUserAvatarUrl: String?,
    val lastMessage: String,
    val lastMessageDate: String,
    val unread: Boolean
)
