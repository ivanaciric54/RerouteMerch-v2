package elfak.diplomski.reroutemerch.Models
import com.google.firebase.firestore.GeoPoint

data class PublicUser(
    var uid: String="",
    val name: String = "",
    val surname: String = "",
    val country: String = "",
    val city: String = "",
    val rating: Rating = Rating(),
    //val friends: List<String> = emptyList(),
    val profileImageUrl: String = "",
    val galleryImageUrls: List<String> = emptyList(),
    //val wishlist: List<String> = emptyList(),
    val location: GeoPoint? = null
)
