package elfak.diplomski.reroutemerch

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import elfak.diplomski.reroutemerch.Adapters.FriendListAdapter
import elfak.diplomski.reroutemerch.Adapters.FriendRequestAdapter
import elfak.diplomski.reroutemerch.Adapters.TagSoloAdapter
import elfak.diplomski.reroutemerch.Adapters.WishlistAdapter
import elfak.diplomski.reroutemerch.Adapters.WishlistOtherAdapter
import elfak.diplomski.reroutemerch.Models.User
import elfak.diplomski.reroutemerch.Models.WishlistItem
import elfak.diplomski.reroutemerch.databinding.FragmentOtherProfileBinding
import com.google.firebase.Timestamp
import elfak.diplomski.reroutemerch.Models.RatingAddition


class OtherProfileFragment : Fragment() {

    private var _binding: FragmentOtherProfileBinding? = null
    private val binding get() = _binding!!

    private var otherUserListener: ListenerRegistration? = null
    private var selfUserListener: ListenerRegistration? = null

    private lateinit var db: FirebaseFirestore
    private var otherUserId: String? = null
    private var friendsListener: ListenerRegistration? = null

    private lateinit var friendsAdapter: FriendListAdapter
    private lateinit var wishlistOtherAdapter : WishlistOtherAdapter

    private enum class ActiveTab {
        NONE,
        WISHLIST,
        FRIENDS
    }

    private var activeTab = ActiveTab.NONE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        otherUserId = arguments?.getString("otherUserId")

    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentOtherProfileBinding.inflate(inflater, container, false)
        db = FirebaseFirestore.getInstance()

        refreshFriendState()

        val receiverUid = otherUserId
        val senderUid = FirebaseAuth.getInstance().currentUser?.uid
        binding.otherProfileTabsRecyclerViewView.layoutManager = LinearLayoutManager(requireContext())

        if (receiverUid == null || senderUid == null) return binding.root

        db.collection("users").document(receiverUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (!isAdded || _binding == null) return@addSnapshotListener

                applyOtherUserData(snapshot)
            }

        db.collection("users").document(senderUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                if (!isAdded || _binding == null) return@addSnapshotListener

                val outgoing = snapshot.get("friendrequests.outgoing") as? List<String> ?: emptyList()
                val incoming = snapshot.get("friendrequests.incoming") as? List<String> ?: emptyList()
                val friends = snapshot.get("friends") as? List<String> ?: emptyList()

                updateFriendButton(outgoing, incoming, friends)
            }

        // slanje poruke
        binding.otherProfileMessageButton.setOnClickListener {

            val bundle = Bundle().apply {
                putString("otherUserId", otherUserId)
                putString("from", "otherProfile")
            }

            findNavController().navigate(R.id.messagesFragment, bundle)
        }

        // region wishlist  ********
        binding.otherProfileWishlist.setOnClickListener {
            // za wishlist tab
            if (activeTab == ActiveTab.WISHLIST) {
                // zatvori
                activeTab = ActiveTab.NONE
                binding.otherProfileTabsRecyclerViewView.visibility = View.GONE
                return@setOnClickListener
            }
            // otvori wishlist
            activeTab = ActiveTab.WISHLIST
            binding.otherProfileTabsRecyclerViewView.visibility = View.VISIBLE

            wishlistOtherAdapter = WishlistOtherAdapter(
                emptyList(),

                onItemClick = { item ->
                    showWishlistDetailsDialog(item)
                },
                onJobRequestClick = { item ->
                    requestJob(item)
                }
            )


            binding.otherProfileTabsRecyclerViewView.adapter = wishlistOtherAdapter
            //binding.otherProfileTabsRecyclerViewView.layoutManager = LinearLayoutManager(requireContext())

            loadWishlist()

        }
        // endregion

        // region prijatelji  ********
        binding.otherProfileFriends.setOnClickListener {
            if (activeTab == ActiveTab.FRIENDS) {
                // zatvori
                activeTab = ActiveTab.NONE
                binding.otherProfileTabsRecyclerViewView.visibility = View.GONE
                return@setOnClickListener
            }

            // otvori friends
            activeTab = ActiveTab.FRIENDS
            binding.otherProfileTabsRecyclerViewView.visibility = View.VISIBLE

            friendsAdapter = FriendListAdapter(emptyList()) { user ->

                val bundle = Bundle().apply {
                    putString("otherUserId", user.uid)
                }

                findNavController().navigate(
                    R.id.otherProfileFragment,
                    bundle
                )
            }
            friendsAdapter = FriendListAdapter(emptyList()) { user ->

                val bundle = Bundle().apply {
                    putString("otherUserId", user.uid)
                }

                findNavController().navigate(
                    R.id.otherProfileFragment,
                    bundle
                )
            }

            binding.otherProfileTabsRecyclerViewView.adapter = friendsAdapter
            binding.otherProfileTabsRecyclerViewView.layoutManager = LinearLayoutManager(requireContext())

            //loadFriends()
            listenFriends()
        }
        // endregion

        binding.otherProfileRatingButton.setOnClickListener {
            val myUid = FirebaseAuth.getInstance().currentUser?.uid

            showStarsDialog(myUid!!, otherUserId!!)
        }

        return binding.root
    }

    private fun applyOtherUserData(doc: DocumentSnapshot) {

        val binding = _binding ?: return
        if (!isAdded) return

        val name = doc.getString("name") ?: "Unknown"
        val surname = doc.getString("surname") ?: ""
        val country = doc.getString("country") ?: "Unknown"
        val city = doc.getString("city") ?: "Unknown"
        val imageUrl = doc.getString("profileImageUrl")

        val rating = doc.get("rating") as? Map<String, Number>
        val avg = rating?.get("average")?.toDouble() ?: 0.0
        val count = rating?.get("count")?.toInt() ?: 0


        val ratingText = if (count > 0) {
            String.format("%.1f", avg/count)// + "/$count"
        } else {
            "Rating: 0.0"
        }

        // avatar
        binding.otherProfilePhoto.load(imageUrl){
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
            crossfade(true)
        }

        binding.idOtherProfileUsername.text = "$name $surname"
        binding.idOtherProfileCountry.text = country
        binding.otherProfileCity.text = city
        binding.otherProfileRating.text = ratingText

        val avatarUrl = doc.getString("profileImageUrl") ?: ""
        if (avatarUrl.isNotBlank()) {
            binding.otherProfilePhoto.load(avatarUrl)
        }
    }

    private fun updateFriendButton(
        outgoing: List<String>,
        incoming: List<String>,
        friends: List<String>
    ) {
        val binding = _binding ?: return
        if (!isAdded) return

        val senderUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val receiverUid = otherUserId ?: return

        when {
            receiverUid in friends -> {
                binding.otherProfileSmallIcon.visibility = View.GONE
                binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_remove_24)
                binding.otherProfileSendFriendRequest.setOnClickListener {
                    removeFriend()
                }
            }

            receiverUid in outgoing -> {
                binding.otherProfileSmallIcon.visibility = View.VISIBLE
                binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_add_24)
                binding.otherProfileSmallIcon.setImageResource(R.drawable.baseline_cancel_24)
                binding.otherProfileSendFriendRequest.setOnClickListener {
                    cancelOutgoingRequest()
                }
            }

            receiverUid in incoming -> {
                binding.otherProfileSmallIcon.visibility = View.VISIBLE
                binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_add_24)
                binding.otherProfileSmallIcon.setImageResource(R.drawable.baseline_check_circle_24)
                binding.otherProfileSendFriendRequest.setOnClickListener {
                    acceptRequest(receiverUid)
                }
            }

            else -> {
                binding.otherProfileSmallIcon.visibility = View.GONE
                binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_add_24)
                binding.otherProfileSendFriendRequest.setOnClickListener {
                    sendFriendRequest(receiverUid)
                }
            }
        }
    }

    private fun sendFriendRequest(receiverUid: String) {
        val senderUid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        db.runBatch { batch ->
            batch.update(
                db.collection("users").document(senderUid),
                "friendrequests.outgoing", FieldValue.arrayUnion(receiverUid)
            )
            batch.update(
                db.collection("users").document(receiverUid),
                "friendrequests.incoming", FieldValue.arrayUnion(senderUid)
            )
        }
            .addOnSuccessListener {
                if (!isAdded || _binding == null) return@addOnSuccessListener

                Toast.makeText(context, "Friend request sent.", Toast.LENGTH_SHORT).show()

                refreshFriendState()
            }
            .addOnFailureListener { e ->
                if (!isAdded || _binding == null) return@addOnFailureListener
                Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun cancelOutgoingRequest() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val otherUid = otherUserId ?: return

        db.runBatch { batch ->
            batch.update(
                db.collection("users").document(uid),
                "friendrequests.outgoing", FieldValue.arrayRemove(otherUid)
            )

            batch.update(
                db.collection("users").document(otherUid),
                "friendrequests.incoming", FieldValue.arrayRemove(uid)
            )
        }.addOnSuccessListener {

            if (!isAdded || _binding == null) return@addOnSuccessListener

            Toast.makeText(context, "Friend request cancelled.", Toast.LENGTH_SHORT).show()

            refreshFriendState()

        }.addOnFailureListener { e ->
            if (!isAdded || _binding == null) return@addOnFailureListener
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun acceptRequest(otherUid: String) {

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        db.runBatch { batch ->

            batch.update(
                db.collection("users").document(uid),
                "friendrequests.incoming",
                FieldValue.arrayRemove(otherUid)
            )

            batch.update(
                db.collection("users").document(otherUid),
                "friendrequests.outgoing",
                FieldValue.arrayRemove(uid)
            )

            batch.set(
                db.collection("users")
                    .document(uid)
                    .collection("friends")
                    .document(otherUid),
                emptyMap<String, Any>()
            )

            batch.set(
                db.collection("users")
                    .document(otherUid)
                    .collection("friends")
                    .document(uid),
                emptyMap<String, Any>()
            )

        }.addOnSuccessListener {

            if (!isAdded || _binding == null) return@addOnSuccessListener

            Toast.makeText(context, "Friend request accepted!", Toast.LENGTH_SHORT).show()
            refreshFriendState()

        }.addOnFailureListener { e ->
            if (!isAdded || _binding == null) return@addOnFailureListener
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeFriend() {

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val otherUid = otherUserId ?: return

        db.runBatch { batch ->

            batch.delete(
                db.collection("users")
                    .document(uid)
                    .collection("friends")
                    .document(otherUid)
            )

            batch.delete(
                db.collection("users")
                    .document(otherUid)
                    .collection("friends")
                    .document(uid)
            )

        }.addOnSuccessListener {

            if (!isAdded || _binding == null) return@addOnSuccessListener

            Toast.makeText(context, "Friend removed!", Toast.LENGTH_SHORT).show()
            refreshFriendState()

        }.addOnFailureListener { e ->
            if (!isAdded || _binding == null) return@addOnFailureListener
            Toast.makeText(context, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()

        otherUserListener?.remove()
        selfUserListener?.remove()
        otherUserListener = null
        selfUserListener = null
        friendsListener?.remove()
        _binding = null
    }

    private fun loadFriends() {
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        db.collection("users")
            .document(otherUserId!!)
            .collection("friends")
            .get()
            .addOnSuccessListener { snapshot ->

                if (snapshot.isEmpty) {
                    friendsAdapter.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val result = mutableListOf<User>()
                var loaded = 0

                for (doc in snapshot.documents) {

                    val friendUid = doc.id

                    if (friendUid == myUid) {
                        loaded++
                        if (loaded == snapshot.size()) {
                            friendsAdapter.updateList(result)
                        }
                        continue
                    }

                    db.collection("publicUsers")
                        .document(friendUid)
                        .get()
                        .addOnSuccessListener { friendDoc ->

                            friendDoc.toObject(User::class.java)?.let { user ->
                                user.uid = friendUid
                                result.add(user)
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                friendsAdapter.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                friendsAdapter.updateList(result)
                            }
                        }
                }
            }
    }

    private fun listenFriends() {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val otherUid = otherUserId ?: return

        friendsListener?.remove()

        friendsListener = db.collection("users")
            .document(otherUid)
            .collection("friends")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener

                if (snapshot.isEmpty) {
                    friendsAdapter.updateList(emptyList())
                    return@addSnapshotListener
                }

                val result = mutableListOf<User>()
                var loaded = 0
                val total = snapshot.size()

                for (doc in snapshot.documents) {

                    val friendUid = doc.id

                    if (friendUid == myUid) {
                        loaded++
                        if (loaded == total) {
                            friendsAdapter.updateList(result)
                        }
                        continue
                    }

                    db.collection("publicUsers")
                        .document(friendUid)
                        .get()
                        .addOnSuccessListener { friendDoc ->

                            friendDoc.toObject(User::class.java)?.let { user ->
                                user.uid = friendUid
                                result.add(user)
                            }

                            loaded++
                            if (loaded == total) {
                                friendsAdapter.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == total) {
                                friendsAdapter.updateList(result)
                            }
                        }
                }
            }
    }

    private fun loadWishlist() {
        val uid = otherUserId!!

        db.collection("users")
            .document(uid)
            .collection("wishlist")
            .whereEqualTo("status", "open")
            .get()
            .addOnSuccessListener { snapshot ->

                val items = mutableListOf<WishlistItem>()

                for (doc in snapshot) {
                    val item = doc.toObject(WishlistItem::class.java)
                    item.id = doc.id
                    items.add(item)
                }

                wishlistOtherAdapter.updateList(items)
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Failed to load wishlist", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showWishlistDetailsDialog(item: WishlistItem) {

        val dialogView = layoutInflater.inflate(
            R.layout.wishlist_item_details_other,
            null
        )

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogView.findViewById<ImageView>(
            R.id.wishlist_item_details_other_avatar
        ).load(item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
            crossfade(true)
        }

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_title
        ).text = item.title ?: ""

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_from
        ).text =
            if (!item.from_country.isNullOrBlank() || !item.from_city.isNullOrBlank())
                "From: ${item.from_country}, ${item.from_city}"
            else
                ""

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_to
        ).text =
            if (!item.to_country.isNullOrBlank() || !item.to_city.isNullOrBlank())
                "To: ${item.to_country}, ${item.to_city}"
            else
                ""

        val formattedDate = item.date?.toDate()?.let {
            java.text.SimpleDateFormat(
                "dd.MM.yyyy",
                java.util.Locale.getDefault()
            ).format(it)
        } ?: ""

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_date
        ).text = "Date: " + formattedDate

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_date
        ).text = "Status: " + item.status

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_description
        ).text = item.description ?: ""

        val urlLayout = dialogView.findViewById<View>(
            R.id.wishlist_item_details_other_url_layout
        )

        val urlText = dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_other_url
        )

        if (urlLayout != null && urlText != null) {
            if (item.url.isNullOrBlank()) {
                urlLayout.visibility = View.GONE
            } else {
                urlLayout.visibility = View.VISIBLE
                urlText.text = item.url
            }
        }

        val copyIcon = dialogView.findViewById<ImageView>(
            R.id.wishlist_item_details_other_url_copy
        )

        val jobRequestBtn = dialogView.findViewById<ImageView>(
            R.id.wishlist_item_details_other_requestJob
        )

        copyIcon?.setOnClickListener {

            val urlToCopy = item.url ?: return@setOnClickListener

            val clipboard = requireContext()
                .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

            val clip = ClipData.newPlainText("Wishlist URL", urlToCopy)
            clipboard.setPrimaryClip(clip)

            Toast.makeText(
                requireContext(),
                "Link copied to clipboard.",
                Toast.LENGTH_SHORT
            ).show()
        }

        jobRequestBtn.setOnClickListener { requestJob(item) }

        val tagsRecycler = dialogView.findViewById<RecyclerView>(
            R.id.wishlist_item_details_other_tags_recyclerview
        )

        if (item.tags.isNullOrEmpty()) {
            tagsRecycler.visibility = View.GONE
        } else {
            tagsRecycler.visibility = View.VISIBLE
        }

        val flexbox = FlexboxLayoutManager(requireContext()).apply {
            flexDirection = FlexDirection.ROW
            flexWrap = FlexWrap.WRAP
        }

        tagsRecycler.layoutManager = flexbox
        tagsRecycler.adapter = TagSoloAdapter(
            (item.tags ?: emptyList()).toMutableList()
        )

        dialog.show()
    }

    private fun requestJob(item: WishlistItem) {

        val db = FirebaseFirestore.getInstance()
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ownerId = otherUserId ?: return

        val requestId = "${item.id}_${myUid}"

        val requestData = hashMapOf(
            "wishlistId" to item.id,
            "ownerId" to ownerId,
            "requesterId" to myUid,
            "createdAt" to FieldValue.serverTimestamp()
        )

        val myJobRef = db.collection("users")
            .document(myUid)
            .collection("jobRequests")
            .document(requestId)

        val ownerPackageRef = db.collection("users")
            .document(ownerId)
            .collection("packageRequests")
            .document(requestId)

        myJobRef.get()
            .addOnSuccessListener { doc ->

                if (doc.exists()) {
                    Toast.makeText(
                        requireContext(),
                        "You already sent a request for this item.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@addOnSuccessListener
                }

                db.runBatch { batch ->
                    batch.set(myJobRef, requestData)
                    batch.set(ownerPackageRef, requestData)
                }
                    .addOnSuccessListener {
                        Toast.makeText(
                            requireContext(),
                            "Request sent",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            requireContext(),
                            "Request failed: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
    }

    private fun showStarsDialog(myUid: String, otherUid: String) {

        val dialogView = layoutInflater.inflate(R.layout.rating_dialog, null)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        var selectedRating = 0

        val stars = listOf(
            dialogView.findViewById<ImageView>(R.id.star1),
            dialogView.findViewById<ImageView>(R.id.star2),
            dialogView.findViewById<ImageView>(R.id.star3),
            dialogView.findViewById<ImageView>(R.id.star4),
            dialogView.findViewById<ImageView>(R.id.star5)
        )

        fun updateStars(value: Int) {
            for (i in stars.indices) {
                stars[i].setImageResource(
                    if (i < value) R.drawable.star_full
                    else R.drawable.star_empty
                )
            }
        }

        stars.forEachIndexed { index, imageView ->
            imageView.setOnClickListener {
                selectedRating = index + 1
                updateStars(selectedRating)
            }
        }

        dialogView.findViewById<View>(R.id.rateConfirmButtonLayout)
            .setOnClickListener {

                if (selectedRating == 0) {
                    Toast.makeText(
                        requireContext(),
                        "Please select rating",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                checkIfUserAlreadyRated(myUid, otherUid) { oldValue ->
                    if (oldValue == null) {
                        addNewRating(myUid, otherUid, selectedRating)
                    } else {
                        updateExistingRating(myUid, otherUid, oldValue, selectedRating)
                    }
                }

                dialog.dismiss()
            }

        dialog.show()
    }

    private fun ratingDocId(raterId: String, ratedId: String) =
        "${raterId}_$ratedId"

    private fun checkIfUserAlreadyRated(
        raterId: String,
        ratedId: String,
        onResult: (Int?) -> Unit
    ) {
        db.collection("ratings")
            .document(ratingDocId(raterId, ratedId))
            .get()
            .addOnSuccessListener { doc ->
                onResult(doc.getLong("value")?.toInt())
            }
    }

    private fun addNewRating(raterId: String, ratedId: String, value: Int) {

        val ratingRef = db.collection("ratings")
            .document(ratingDocId(raterId, ratedId))

        val userRef = db.collection("users").document(ratedId)
        val publicRef = db.collection("publicUsers").document(ratedId)

        db.runTransaction { tx ->

            val snap = tx.get(userRef)

            val rating = snap.get("rating") as? Map<String, Number>
                ?: mapOf("average" to 0.0, "count" to 0)

            val oldAvg = rating["average"]!!.toDouble()
            val oldCount = rating["count"]!!.toInt()

            val newCount = oldCount + 1
            val newAvg = (oldAvg * oldCount + value) / newCount

            tx.update(userRef, mapOf(
                "rating.average" to newAvg,
                "rating.count" to newCount
            ))

            tx.update(publicRef, mapOf(
                "rating.average" to newAvg,
                "rating.count" to newCount
            ))

            tx.set(
                ratingRef,
                RatingAddition(
                    raterId = raterId,
                    ratedId = ratedId,
                    value = value,
                    createdAt = Timestamp.now()
                )
            )

            null
        }
            .addOnSuccessListener {
                Log.d("RATING_DEBUG", "Rating successfully saved")
            }
            .addOnFailureListener { e ->
                Log.e("RATING_DEBUG", "Rating transaction failed", e)
            }
    }


    private fun updateExistingRating(
        raterId: String,
        ratedId: String,
        oldValue: Int,
        newValue: Int
    ) {

        val ratingRef = db.collection("ratings")
            .document(ratingDocId(raterId, ratedId))

        val userRef = db.collection("users").document(ratedId)
        val publicRef = db.collection("publicUsers").document(ratedId)

        db.runTransaction { tx ->

            val snap = tx.get(userRef)
            val rating = snap.get("rating") as Map<String, Number>

            val avg = rating["average"]!!.toDouble()
            val count = rating["count"]!!.toInt()

            val newAvg = (avg * count - oldValue + newValue) / count

            tx.update(userRef, "rating.average", newAvg)
            tx.update(publicRef, "rating.average", newAvg)
            tx.update(ratingRef, "value", newValue)
        }
    }

    // region dodatno
    private fun showSendRequestState() {
        binding.otherProfileSendFriendRequest.visibility = View.VISIBLE
        binding.otherProfileSmallIcon.visibility = View.GONE
        binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_add_24)

        binding.otherProfileSendFriendRequest.setOnClickListener {
            sendFriendRequest(otherUserId!!)
        }
    }

    private fun showAcceptDeclineState() {
        binding.otherProfileSmallIcon.visibility = View.VISIBLE
        binding.otherProfileSendFriendRequest.visibility = View.VISIBLE
        binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_add_24)
        binding.otherProfileSmallIcon.setImageResource(R.drawable.baseline_check_circle_24)

        binding.otherProfileSendFriendRequest.setOnClickListener {
            acceptRequest(otherUserId!!)
        }
    }

    private fun showCancelRequestState() {
        binding.otherProfileSmallIcon.visibility = View.VISIBLE
        binding.otherProfileSendFriendRequest.visibility = View.VISIBLE
        binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_add_24)
        binding.otherProfileSmallIcon.setImageResource(R.drawable.baseline_cancel_24)

        binding.otherProfileSendFriendRequest.setOnClickListener {
            cancelOutgoingRequest()
        }
    }

    private fun showRemoveFriendState() {
        binding.otherProfileSendFriendRequest.visibility = View.VISIBLE
        binding.otherProfileSmallIcon.visibility = View.GONE
        binding.otherProfileSendFriendRequest.setImageResource(R.drawable.baseline_person_remove_24)

        binding.otherProfileSendFriendRequest.setOnClickListener {
            removeFriend()
        }
    }

    private fun refreshFriendState() {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val otherUid = otherUserId ?: return

        db.collection("users")
            .document(myUid)
            .collection("friends")
            .document(otherUid)
            .get()
            .addOnSuccessListener { friendDoc ->

                if (!isAdded || _binding == null) return@addOnSuccessListener

                if (friendDoc.exists()) {
                    showRemoveFriendState()
                    return@addOnSuccessListener
                }

                db.collection("users")
                    .document(myUid)
                    .get()
                    .addOnSuccessListener { myDoc ->

                        if (!isAdded || _binding == null) return@addOnSuccessListener

                        val incoming =
                            myDoc.get("friendrequests.incoming") as? List<String> ?: emptyList()
                        val outgoing =
                            myDoc.get("friendrequests.outgoing") as? List<String> ?: emptyList()

                        when {
                            otherUid in outgoing -> showCancelRequestState()
                            otherUid in incoming -> showAcceptDeclineState()
                            else -> showSendRequestState()
                        }
                    }
            }
    }
    // endregion


}


