package elfak.diplomski.reroutemerch.ViewModels

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.android.gms.tasks.Tasks
import elfak.diplomski.reroutemerch.Models.HomeWishlist
import elfak.diplomski.reroutemerch.Models.WishlistItem

class HomeViewModel : ViewModel() {

    public val db = FirebaseFirestore.getInstance()

    public var allFilteredWishlists = mutableListOf<HomeWishlist>()
    public var displayedWishlists = mutableListOf<HomeWishlist>()

    public var currentIndex = 0
    public var dataLoaded = false
    public var isLoading = false

    public val WISHLIST_LOADING_SIZE = 10

    public val _wishlistsLiveData = MutableLiveData<List<HomeWishlist>>()
    public var wishlistsLiveData: LiveData<List<HomeWishlist>> = _wishlistsLiveData


    fun loadWishlists(
        currentUserId: String,
        passesFilters: (WishlistItem) -> Boolean,
        sort: (List<HomeWishlist>) -> List<HomeWishlist>
    ) {

        if (isLoading) return
        isLoading = true

        db.collection("users").get()
            .addOnSuccessListener { usersSnapshot ->

                val tasks = mutableListOf<com.google.android.gms.tasks.Task<*>>()
                val tempList = mutableListOf<HomeWishlist>()

                for (userDoc in usersSnapshot.documents) {

                    val ownerId = userDoc.id
                    if (ownerId == currentUserId) continue

                    val task = db.collection("users").document(ownerId).collection("wishlist").get().addOnSuccessListener { wishlistSnapshot ->

                            for (doc in wishlistSnapshot.documents) {

                                val item = doc.toObject(WishlistItem::class.java) ?: continue
                                item.id = doc.id

                                if (!passesFilters(item)) continue

                                val ratingObj = userDoc.get("rating") as? Map<*, *>
                                val ownerRating =
                                    (ratingObj?.get("average") as? Number)?.toDouble() ?: 0.0

                                tempList.add(
                                    HomeWishlist(item, ownerId, ownerRating)
                                )
                            }
                        }

                    tasks.add(task)
                }

                Tasks.whenAllComplete(tasks)
                    .addOnSuccessListener {

                        allFilteredWishlists.clear()
                        allFilteredWishlists.addAll(sort(tempList))

                        currentIndex = 0
                        displayedWishlists.clear()
                        dataLoaded = true

                        loadNextBatch()
                        isLoading = false
                    }
            }
    }

    fun loadNextBatch() {
        if (currentIndex >= allFilteredWishlists.size) return

        val nextIndex = minOf(
            currentIndex + WISHLIST_LOADING_SIZE,
            allFilteredWishlists.size
        )

        val nextItems =
            allFilteredWishlists.subList(currentIndex, nextIndex)

        displayedWishlists.addAll(nextItems)
        currentIndex = nextIndex

        _wishlistsLiveData.value = displayedWishlists.toList()
    }

    fun resetWishlistListing() {
        allFilteredWishlists.clear()
        displayedWishlists.clear()
        currentIndex = 0
        dataLoaded = false
        isLoading = false
        _wishlistsLiveData.value = emptyList()
    }

    fun hasData(): Boolean {
        return wishlistsLiveData.value?.isNotEmpty() == true
    }
}
