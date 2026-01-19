package elfak.diplomski.reroutemerch.Models

import com.google.firebase.Timestamp
import com.google.firebase.firestore.GeoPoint
import java.net.URL

data class WishlistItem (
    var id: String = "",
    val url: String  = "",
    val date: Timestamp? = null,
    val title: String = "",
    val description: String = "",
    val imageURL: String = "",
    val cloudinaru_public_id: String = "",
    val tags: List<String> = emptyList<String>(),
    val from_country: String = "",
    val from_city: String = "",
    var location_from: GeoPoint? = null,
    val to_country: String = "",
    val to_city: String = "",
    var location_to: GeoPoint? = null,
    val status: String = "open",
    val assignedTo: String = ""
)