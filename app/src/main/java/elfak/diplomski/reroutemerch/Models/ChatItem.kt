package elfak.diplomski.reroutemerch.Models

sealed class ChatItem {

    data class Text(
        val message: Message
    ) : ChatItem()

    data class Image(
        val id: String = java.util.UUID.randomUUID().toString(),
        val localUri: String? = null,
        val imageUrl: String? = null,
        val senderId: String,
        val status: ImageStatus
    ) : ChatItem()
}



