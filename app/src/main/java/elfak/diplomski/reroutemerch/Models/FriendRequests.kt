package elfak.diplomski.reroutemerch.Models

data class FriendRequests(
    val incoming: List<String> = emptyList(),
    val outgoing: List<String> = emptyList()
)
