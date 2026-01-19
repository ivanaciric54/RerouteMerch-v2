package elfak.diplomski.reroutemerch.Models
import com.google.firebase.Timestamp
import elfak.diplomski.reroutemerch.Models.ChatUsers
import elfak.diplomski.reroutemerch.Models.Message


data class Chat (
    val uid: String="",
    val users: ChatUsers= ChatUsers(),
    val lastMessage: String="",
    val lastTimestamp: Timestamp,
    val messages: List<Message> = emptyList(),
)
