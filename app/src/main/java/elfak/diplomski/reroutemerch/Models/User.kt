package elfak.diplomski.reroutemerch.Models

import elfak.diplomski.reroutemerch.Models.Rating
import elfak.diplomski.reroutemerch.Models.FriendRequests
import com.google.firebase.firestore.GeoPoint

data class User (
    var uid: String="",
    val email: String = "",
    val name: String = "",
    val surname: String = "",
    val country: String = "",
    val city: String = "",
    val role: String = "",
    val rating: Rating = Rating(),
    //val friends: List<String> = emptyList(),
    val friendrequests: FriendRequests = FriendRequests(),
    val profileImageUrl: String = "",
    val cloudinary_public_id: String = "",
    val galleryImageUrls: List<String> = emptyList(),
    //val wishlist: List<String> = emptyList(),
    //val packages: List<String> = emptyList(),
    //val packageRequests: List<String> = emptyList(),
    //val jobs: List<String> = emptyList(),
    //val jobRequests: List<String> = emptyList(),
    var location: GeoPoint? = null
)