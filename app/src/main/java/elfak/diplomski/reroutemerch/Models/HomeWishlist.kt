package elfak.diplomski.reroutemerch.Models

class HomeWishlist (
    val item: WishlistItem,
    val ownerId: String,
    val ownerRating: Double? = null
)