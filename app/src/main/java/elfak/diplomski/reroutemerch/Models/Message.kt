package elfak.diplomski.reroutemerch.Models

import com.google.firebase.Timestamp

data class Message (
    val senderId: String = "",
    val timestamp: Timestamp,
    val text: String = "",
    //val imageURLs: List<String> = emptyList(),
    val imageUrl: String? = null,
    val seen: Boolean = false
)