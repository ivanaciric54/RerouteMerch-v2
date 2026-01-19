package elfak.diplomski.reroutemerch.Models

class JobPackageItem (
    val item: WishlistItem,
    val ownerId: String,
    val requesterId: String,
    val jobId: String,
    val packageId: String
)