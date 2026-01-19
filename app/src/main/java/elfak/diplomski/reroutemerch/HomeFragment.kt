package elfak.diplomski.reroutemerch

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.PopupMenu
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import elfak.diplomski.reroutemerch.Adapters.UserSearchAdapter
import elfak.diplomski.reroutemerch.Models.User
import elfak.diplomski.reroutemerch.databinding.FragmentHomeBinding
import elfak.diplomski.reroutemerch.databinding.FragmentProfileBinding
import androidx.appcompat.widget.SearchView
import androidx.compose.material.ripple.createRippleModifierNode
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.size.ViewSizeResolver
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import elfak.diplomski.reroutemerch.Adapters.TagAdapter
import elfak.diplomski.reroutemerch.Adapters.TagSoloAdapter
import elfak.diplomski.reroutemerch.Adapters.WishlistHomeAdapter
import elfak.diplomski.reroutemerch.Adapters.WishlistOtherAdapter
import elfak.diplomski.reroutemerch.Models.City
import elfak.diplomski.reroutemerch.Models.Country
import elfak.diplomski.reroutemerch.Models.HomeWishlist
import elfak.diplomski.reroutemerch.Models.PublicUser
import elfak.diplomski.reroutemerch.Models.WishlistItem
import androidx.fragment.app.viewModels
import com.google.firebase.firestore.ListenerRegistration
import elfak.diplomski.reroutemerch.ViewModels.HomeViewModel


// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [HomeFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class HomeFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null
    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    private val viewModel: HomeViewModel by viewModels()

    private var currentUserId: String? = null
    private lateinit var adapter: UserSearchAdapter
    private var allUsers = mutableListOf<PublicUser>()
    private var filterVisibility: Boolean = false

    private var countries: List<Country> = emptyList()

    private var selectedFromCountry: Country? = null
    private var selectedFromCity: City? = null

    private var selectedToCountry: Country? = null
    private var selectedToCity: City? = null

    private var selectedFromDate: Timestamp? = null
    private var selectedToDate: Timestamp? = null

    private var filterCriteria: String? = null
    private var filterTags: List<String> = emptyList()

    private lateinit var allCountries: List<Country>
    private lateinit var toCountries: List<Country>

    //private val WISHLIST_LOADING_SIZE = 10

    //private var lastVisibleDoc: DocumentSnapshot? = null
    private var myFriendIds: List<String> = emptyList()
    private var friendsLoaded = false
    private var friendsApplied = false
    private var initialLoadDone = false

    private var pendingNavigateToUserId: String? = null

    //private var loadedCount = 0
    //private var isLoading = false
    //private var currentIndex = 0
    //private var dataLoaded = false

    //private var allFilteredWishlists = mutableListOf<HomeWishlist>()
    //private var displayedWishlists = mutableListOf<HomeWishlist>()

    private lateinit var wishlistHomeAdapter : WishlistHomeAdapter
    lateinit var tagsAdapter: TagAdapter
    val tagsList = mutableListOf<String>()
    private var friendsListener: ListenerRegistration? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            param1 = it.getString(ARG_PARAM1)
            param2 = it.getString(ARG_PARAM2)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        // ovde radis
        _binding= FragmentHomeBinding.inflate(inflater,container,false)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        currentUserId = auth.currentUser?.uid

        // region filter data

        // region from
        binding.homeFilterFromCountryPick.setOnClickListener {

            showPickDialog(
                title = "Choose country",
                items = countries.map { it.name }
            ) { countryName ->

                selectedFromCountry = countries.first { it.name == countryName }
                selectedFromCity = null

                binding.homeFilterFromCountryValue.text = countryName
                binding.homeFilterFromCityValue.text = getString(R.string.choose_city)
            }
        }

        binding.homeFilterFromCityPick.setOnClickListener {

            val country = selectedFromCountry
            if (country == null) {
                AlertDialog.Builder(requireContext())
                    .setMessage("Please choose country first")
                    .setPositiveButton("OK", null)
                    .show()
                return@setOnClickListener
            }

            showPickDialog(
                title = "Choose city",
                items = country.cities.map { it.name }
            ) { cityName ->

                selectedFromCity = country.cities.first { it.name == cityName }
                binding.homeFilterFromCityValue.text = cityName
            }
        }
        // endregion

        // region to
        binding.homeFilterToCountryPick.setOnClickListener {

            val allowedCountries = countries.filter { !it.isEU() }

            showPickDialog(
                title = "Choose country",
                items = allowedCountries.map { it.name }
            ) { countryName ->

                selectedToCountry = allowedCountries.first { it.name == countryName }
                selectedToCity = null

                binding.homeFilterToCountryValue.text = countryName
                binding.homeFilterToCityValue.text = getString(R.string.choose_city)
            }
        }

        binding.homeFilterToCityPick.setOnClickListener {

            val country = selectedToCountry
            if (country == null) {
                AlertDialog.Builder(requireContext())
                    .setMessage("Please choose country first")
                    .setPositiveButton("OK", null)
                    .show()
                return@setOnClickListener
            }

            val allowedCities = country.cities
                .filter { !it.isAnyCity() }

            showPickDialog(
                title = "Choose city",
                items = allowedCities.map { it.name }
            ) { cityName ->

                selectedToCity = allowedCities.first { it.name == cityName }
                binding.homeFilterToCityValue.text = cityName
            }
        }
        // endregion

        // region from kalendar
        binding.homeFilterFromDateLayout.setOnClickListener {

            var dateValue = binding.homeFilterFromDateValue

            val calendar = java.util.Calendar.getInstance()

            val year = calendar.get(java.util.Calendar.YEAR)
            val month = calendar.get(java.util.Calendar.MONTH)
            val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)

            val datePicker = android.app.DatePickerDialog(
                requireContext(),
                { _, selectedYear, selectedMonth, selectedDay ->

                    // calendar za izabrani datum
                    val selectedCalendar = java.util.Calendar.getInstance()
                    selectedCalendar.set(
                        selectedYear,
                        selectedMonth,
                        selectedDay,
                        0,
                        0,
                        0
                    )

                    // firestore timestamp
                    selectedFromDate = Timestamp(selectedCalendar.time)

                    // za prikaz u UI
                    val formatted = String.format(
                        "%02d.%02d.%04d",
                        selectedDay,
                        selectedMonth + 1,
                        selectedYear
                    )

                    dateValue.text = formatted
                },
                year,
                month,
                day
            )

            // zabrani prosle datume
            datePicker.datePicker.minDate = System.currentTimeMillis()

            dateValue.setTextColor(
                resources.getColor(R.color.navbar_blue)
            )

            datePicker.show()
        }

        // endregion

        // region to kalendar
        binding.homeFilterToDateLayout.setOnClickListener {

            var dateValue = binding.homeFilterToDateValue

            val calendar = java.util.Calendar.getInstance()

            val year = calendar.get(java.util.Calendar.YEAR)
            val month = calendar.get(java.util.Calendar.MONTH)
            val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)

            val datePicker = android.app.DatePickerDialog(
                requireContext(),
                { _, selectedYear, selectedMonth, selectedDay ->

                    // calendar za izabrani datum
                    val selectedCalendar = java.util.Calendar.getInstance()
                    selectedCalendar.set(
                        selectedYear,
                        selectedMonth,
                        selectedDay,
                        0,
                        0,
                        0
                    )

                    // firestore timestamp
                    selectedToDate = Timestamp(selectedCalendar.time)

                    // za prikaz u UI
                    val formatted = String.format(
                        "%02d.%02d.%04d",
                        selectedDay,
                        selectedMonth + 1,
                        selectedYear
                    )

                    dateValue.text = formatted
                },
                year,
                month,
                day
            )

            // zabrani prosle datume
            datePicker.datePicker.minDate = System.currentTimeMillis()

            dateValue.setTextColor(
                resources.getColor(R.color.navbar_blue)
            )

            datePicker.show()
        }

        // endregion

        // region dodavanje hashtagova

        //tagsList = mutableListOf<String>()

        val tagsRecycler = binding.homeFilterTagsRecyclerview
        //tagsRecycler.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        val flexbox = FlexboxLayoutManager(requireContext())
        flexbox.flexDirection = FlexDirection.ROW
        flexbox.flexWrap = FlexWrap.WRAP

        tagsRecycler.layoutManager = flexbox

        //tagsAdapter: TagAdapter? = null
        tagsAdapter = TagAdapter(tagsList) { tagToRemove ->
            val index = tagsList.indexOf(tagToRemove)
            if (index >= 0) {
                tagsList.removeAt(index)
                tagsAdapter?.notifyItemRemoved(index)
            }
        }

        tagsRecycler.adapter = tagsAdapter

        binding.homeFilterTagsButton.setOnClickListener {

            val editText = binding.homeFilterTagsEdit
            val text = editText.text.toString().trim()

            if (text.isNotEmpty()) {
                tagsList.add(text)
                tagsAdapter.notifyItemInserted(tagsList.size - 1)
                editText.text.clear()
            }


        }
        //endregion

        // endregion

        //loadMyFriends()
        listenMyFriends()

        adapter = UserSearchAdapter(emptyList()) { selectedUser ->
            val currentUserId = auth.currentUser?.uid

            if (selectedUser.uid == currentUserId) {
                findNavController().navigate(R.id.profileFragment)
            } else
            {
                val bundle = Bundle()
                bundle.putString("otherUserId", selectedUser.uid)

                findNavController().navigate(
                    R.id.otherProfileFragment,
                    bundle
                )
            }
        }

        binding.homeSearchResultsRecyclerView.adapter = adapter
        binding.homeSearchResultsRecyclerView.layoutManager = LinearLayoutManager(requireContext())

        binding.homeSearchResultsRecyclerView.visibility = View.GONE

        loadUsers()
        setupSearch()

        countries = loadCountries()

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : androidx.activity.OnBackPressedCallback(true) {

                override fun handleOnBackPressed() {
                    val query = binding.homeSearchView.query?.toString()?.trim().orEmpty()

                    if (query.isNotEmpty()) {
                        // zatvori search
                        binding.homeSearchView.setQuery("", false)
                        binding.homeSearchView.clearFocus()

                        adapter.updateList(emptyList())
                        binding.homeSearchResultsRecyclerView.visibility = View.GONE
                    } else {
                        // normalan back
                        isEnabled = false
                        requireActivity().onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        )

        binding.homeSearchView.setOnCloseListener {
            adapter.updateList(emptyList())
            binding.homeSearchResultsRecyclerView.visibility = View.GONE
            false
        }

        // ukljuci/iskljuci filter
        binding.homeFilterTextview.setOnClickListener {
            filterVisibility = !filterVisibility
            if (filterVisibility)
            {
                binding.homeFilterTextview.text = getString(R.string.home_filer_shown)
                binding.homeFiletrUnderline.visibility = View.VISIBLE
                binding.homeFilterLayout.visibility  = View.VISIBLE
            } else
            {
                binding.homeFilterTextview.text = getString(R.string.home_filer_hidden)
                binding.homeFiletrUnderline.visibility = View.GONE
                binding.homeFilterLayout.visibility  = View.GONE
            }
        }

        binding.homeFilterCriteriumPick.setOnClickListener {
            showCriteriaDropdown()
        }

        // resetuj filter
        binding.homeFilterResetButtonLayout.setOnClickListener {
            resetFilter()
        }

        // biraj filter
        binding.homeFilterOkButtonLayout.setOnClickListener {
            filterTags = tagsList.toList()
            friendsApplied = false
            viewModel.resetWishlistListing()
            viewModel.loadWishlists(
                currentUserId = currentUserId!!,
                passesFilters = { item -> passesFilters(item) },
                sort = { list -> sortWishlists(list) }
            )
        }

        // region wishlistAdapter
        wishlistHomeAdapter = WishlistHomeAdapter(
            mutableListOf(),
            onItemClick = { item ->
                showWishlistDetailsDialog(item)
            },
            onJobRequestClick = { item ->
                requestJob(item)
            }
        )

        binding.homeWishlistResultsRecyclerView.apply {
            adapter = wishlistHomeAdapter
            layoutManager = LinearLayoutManager(requireContext())
        }

        viewModel.wishlistsLiveData.observe(viewLifecycleOwner) { list ->
            wishlistHomeAdapter.updateData(list)
        }
        // endregion

        binding.homeWishlistResultsRecyclerView.addOnScrollListener(
            object : RecyclerView.OnScrollListener() {
                override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                    if (dy <= 0) return

                    val lm = rv.layoutManager as LinearLayoutManager
                    val lastVisible = lm.findLastVisibleItemPosition()

                    if (lastVisible >= wishlistHomeAdapter.itemCount - 2) {
                        viewModel.loadNextBatch()
                    }
                }
            }
        )

        if (!initialLoadDone) {
            initialLoadDone = true
            viewModel.loadWishlists(
                currentUserId = currentUserId!!,
                passesFilters = { passesFilters(it) },
                sort = { sortWishlists(it) }
            )
        }
        // Inflate the layout for this fragment
        return binding.root
        //return inflater.inflate(R.layout.fragment_home, container, false)
    }

    private fun loadUsers() {

        db.collection("publicUsers").get()
            .addOnSuccessListener { result ->

                allUsers.clear()

                for (doc in result) {
                    if (doc.id == currentUserId) continue

                    val user = doc.toObject(PublicUser::class.java)

                    if (user != null) {
                        user.uid = doc.id
                        allUsers.add(user)
                    }
                }
            }
            .addOnFailureListener {
                Log.e("HOME", "Error loading users: ${it.message}")
            }
    }

    private fun setupSearch() {
        binding.homeSearchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {

            override fun onQueryTextSubmit(query: String?): Boolean {
                return false
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                val query = newText?.lowercase()?.trim() ?: ""

                if (query.isEmpty()) {
                    adapter.updateList(emptyList())
                    binding.homeSearchResultsRecyclerView.visibility = View.GONE
                    return true
                }

                val filtered = allUsers.filter { user ->
                    "${user.name} ${user.surname}".lowercase().contains(query)
                }

                adapter.updateList(filtered)
                binding.homeSearchResultsRecyclerView.visibility = View.VISIBLE
                return true
            }

        })
    }

    private fun showCriteriaDropdown() {

        val popupMenu = PopupMenu(
            requireContext(), binding.homeFilterCriteriumPick, Gravity.END
        )

        popupMenu.menuInflater.inflate(
            R.menu.filter_criteria_menu, popupMenu.menu
        )

        popupMenu.setOnMenuItemClickListener { item ->
            when (item.itemId) {

                R.id.filter_criteria_rating -> {
                    filterCriteria = "Rating"
                    binding.homeFilterCriteriumValue.text = "Rating"
                    true
                }

                R.id.filter_criteria_friends -> {
                    filterCriteria = "Friends"
                    binding.homeFilterCriteriumValue.text = "Friends"
                    true
                }

                else -> false
            }
        }

        popupMenu.show()
    }

    private fun passesFilters(item: WishlistItem): Boolean {

        if (item.status == "assigned") return false

        if (selectedFromCountry != null &&
            item.from_country != selectedFromCountry!!.name
        ) return false

        if (selectedFromCity != null &&
            item.from_city != selectedFromCity!!.name
        ) return false

        if (selectedToCountry != null &&
            item.to_country != selectedToCountry!!.name
        ) return false

        if (selectedToCity != null &&
            item.to_city != selectedToCity!!.name
        ) return false

        item.date?.let { wishlistDate ->

            if (selectedFromDate != null &&
                wishlistDate < selectedFromDate!!
            ) return false

            if (selectedToDate != null &&
                wishlistDate > selectedToDate!!
            ) return false
        }

        if (filterTags.isNotEmpty()) {
            val itemTags = item.tags ?: emptyList()

            if (!filterTags.all { it in itemTags }) return false
        }

        return true
    }

    private fun sortWishlists(
        list: List<HomeWishlist>
    ): List<HomeWishlist> {

        return when (filterCriteria) {

            "Rating" -> {
                list.sortedByDescending { it.ownerRating ?: 0.0 }
            }

            "Friends" -> {

                if (!friendsLoaded) return list

                val myFriends = getMyFriendsIds()

                list.sortedWith(
                    compareByDescending<HomeWishlist> {
                        it.ownerId in myFriends
                    }.thenByDescending {
                        it.ownerRating ?: 0.0
                    }
                )
            }

            else -> list
        }
    }

    private fun getMyFriendsIds(): List<String> {
        return myFriendIds
    }

    private fun loadMyFriends() {

        val uid = currentUserId ?: return

        db.collection("users")
            .document(uid)
            .collection("friends")
            .get()
            .addOnSuccessListener { snapshot ->

                myFriendIds = snapshot.documents.map { it.id }
                friendsLoaded = true

                if (
                    filterCriteria == "Friends" &&
                    viewModel.hasData() &&
                    !friendsApplied
                ) {
                    friendsApplied = true
                    viewModel.resetWishlistListing()
                    viewModel.loadWishlists(
                        currentUserId = currentUserId!!,
                        passesFilters = { passesFilters(it) },
                        sort = { sortWishlists(it) }
                    )
                }
            }
            .addOnFailureListener {
                myFriendIds = emptyList()
                friendsLoaded = true
            }
    }

    private fun listenMyFriends() {

        val uid = currentUserId ?: return

        friendsListener?.remove()

        friendsListener = db.collection("users")
            .document(uid)
            .collection("friends")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener

                myFriendIds = snapshot.documents.map { it.id }
                friendsLoaded = true

                if (
                    filterCriteria == "Friends" &&
                    viewModel.hasData()
                ) {
                    viewModel.resetWishlistListing()
                    viewModel.loadWishlists(
                        currentUserId = currentUserId!!,
                        passesFilters = { passesFilters(it) },
                        sort = { sortWishlists(it) }
                    )
                }
            }
    }

    // region biranje zemlje i grada
    private fun loadCountries(): List<Country> {
        val json = requireContext()
            .assets
            .open("countries.json")
            .bufferedReader()
            .use { it.readText() }

        val rootArray = org.json.JSONArray(json)
        val result = mutableListOf<Country>()

        for (i in 0 until rootArray.length()) {
            val countryObj = rootArray.getJSONObject(i)
            val citiesArray = countryObj.getJSONArray("cities")

            val cities = mutableListOf<City>()
            for (j in 0 until citiesArray.length()) {
                val cityObj = citiesArray.getJSONObject(j)
                val lat: Double? =
                    if (cityObj.isNull("lat")) null else cityObj.getDouble("lat")

                val lng: Double? =
                    if (cityObj.isNull("lng")) null else cityObj.getDouble("lng")

                cities.add(
                    City(
                        id = cityObj.getString("id"),
                        name = cityObj.getString("name"),
                        lat = lat,
                        lng = lng
                    )
                )

            }

            result.add(
                Country(
                    code = countryObj.getString("code"),
                    name = countryObj.getString("name"),
                    cities = cities
                )
            )
        }

        return result
    }

    private fun showPickDialog(
        title: String,
        items: List<String>,
        onPick: (String) -> Unit
    ) {
        AlertDialog.Builder(requireContext())
            .setTitle(title)
            .setItems(items.toTypedArray()) { d, which ->
                onPick(items[which])
                d.dismiss()
            }
            .show()
    }
    // endregion

    private fun showWishlistDetailsDialog(item: HomeWishlist) {

        val dialogView = layoutInflater.inflate(
            R.layout.job_item_details,
            null
        )

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogView.findViewById<ImageView>(
            R.id.job_item_details_avatar
        ).load(item.item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
            crossfade(true)
        }

        dialogView.findViewById<TextView>(
            R.id.job_item_details_title
        ).text = item.item.title ?: ""

        dialogView.findViewById<TextView>(
            R.id.job_item_details_from
        ).text =
            if (!item.item.from_country.isNullOrBlank() || !item.item.from_city.isNullOrBlank())
                "From: ${item.item.from_country}, ${item.item.from_city}"
            else
                ""

        dialogView.findViewById<TextView>(
            R.id.job_item_details_to
        ).text =
            if (!item.item.to_country.isNullOrBlank() || !item.item.to_city.isNullOrBlank())
                "To: ${item.item.to_country}, ${item.item.to_city}"
            else
                ""

        val formattedDate = item.item.date?.toDate()?.let {
            java.text.SimpleDateFormat(
                "dd.MM.yyyy",
                java.util.Locale.getDefault()
            ).format(it)
        } ?: ""

        dialogView.findViewById<TextView>(
            R.id.job_item_details_date
        ).text = "Date: " + formattedDate

        dialogView.findViewById<TextView>(
            R.id.job_item_details_status
        ).text = "Status: " + item.item.status

        dialogView.findViewById<TextView>(
            R.id.job_item_details_description
        ).text = item.item.description ?: ""

        val urlLayout = dialogView.findViewById<View>(
            R.id.job_item_details_url_layout
        )

        val urlText = dialogView.findViewById<TextView>(
            R.id.job_item_details_url_text
        )

        if (urlLayout != null && urlText != null) {
            if (item.item.url.isNullOrBlank()) {
                urlLayout.visibility = View.GONE
            } else {
                urlLayout.visibility = View.VISIBLE
                urlText.text = item.item.url
            }
        }

        val copyIcon = dialogView.findViewById<ImageView>(
            R.id.job_item_details_url_copy
        )

        copyIcon?.setOnClickListener {

            val urlToCopy = item.item.url ?: return@setOnClickListener

            val clipboard = requireContext()
                .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

            val clip = ClipData.newPlainText("Wishlist URL", urlToCopy)
            clipboard.setPrimaryClip(clip)

            Toast.makeText(requireContext(), "Link copied to clipboard.", Toast.LENGTH_SHORT).show()
        }


        val tagsRecycler = dialogView.findViewById<RecyclerView>(
            R.id.job_item_details_tags_recyclerview
        )

        if (item.item.tags.isNullOrEmpty()) {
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
            (item.item.tags ?: emptyList()).toMutableList()
        )

        val ownerLayout = dialogView.findViewById<View>(
            R.id.job_item_details_person_layout
        )

        val ownerAvatar = dialogView.findViewById<ImageView>(
            R.id.job_item_details_person_photo
        )

        val ownerName = dialogView.findViewById<TextView>(
            R.id.job_item_details_person_name
        )

        FirebaseFirestore.getInstance()
            .collection("users").document(item.ownerId).get().addOnSuccessListener { doc ->

                if (!doc.exists()) {
                    ownerName.text = "Unknown user"
                    return@addOnSuccessListener
                }

                val name = doc.getString("name") ?: ""
                val surname = doc.getString("surname") ?: ""
                val imageUrl = doc.getString("profileImageUrl")

                // ime i prezime
                ownerName.text = "$name $surname"

                // avatar
                ownerAvatar.load(imageUrl) {
                    placeholder(R.drawable.baseline_account_circle_24)
                    error(R.drawable.baseline_account_circle_24)
                    crossfade(true)
                }
            }
            .addOnFailureListener {
                ownerName.text = "Unknown user"
            }


        ownerLayout.setOnClickListener {

            pendingNavigateToUserId = item.ownerId
            dialog.dismiss()
        }
        dialog.show()

        dialog.setOnDismissListener {

            val userId = pendingNavigateToUserId ?: return@setOnDismissListener
            pendingNavigateToUserId = null

            if (!isAdded || _binding == null) return@setOnDismissListener

            findNavController().navigate(
                R.id.otherProfileFragment,
                Bundle().apply {
                    putString("otherUserId", userId)
                    putString("from", "home")
                }
            )
        }
    }

    private fun requestJob(item: HomeWishlist) {

        val db = FirebaseFirestore.getInstance()
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ownerId = item.ownerId ?: return

        val requestId = "${item.item.id}_${myUid}"

        val requestData = hashMapOf(
            "wishlistId" to item.item.id,
            "ownerId" to ownerId,
            "requesterId" to myUid,
            "createdAt" to FieldValue.serverTimestamp()
        )

        val myJobRef = db.collection("users").document(myUid).collection("jobRequests").document(requestId)

        val ownerPackageRef = db.collection("users").document(ownerId).collection("packageRequests").document(requestId)

        myJobRef.get().addOnSuccessListener { doc ->

            if (doc.exists()) {
                Toast.makeText(requireContext(), "You already sent a request for this item.", Toast.LENGTH_SHORT).show()
                return@addOnSuccessListener
            }

            db.runBatch { batch ->
                batch.set(myJobRef, requestData)
                batch.set(ownerPackageRef, requestData)
            }
                .addOnSuccessListener {
                    Toast.makeText(requireContext(), "Request sent", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(requireContext(), "Request failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun resetFilter() {
        resetVariables()

        binding.homeFilterFromCountryValue.text =
            getString(R.string.choose_country)

        binding.homeFilterFromCityValue.text =
            getString(R.string.choose_city)

        binding.homeFilterToCountryValue.text =
            getString(R.string.choose_country)

        binding.homeFilterToCityValue.text =
            getString(R.string.choose_city)

        binding.homeFilterFromDateValue.text =
            getString(R.string.choose_approximate_start_date)

        binding.homeFilterToDateValue.text =
            getString(R.string.choose_approximate_end_date)

        binding.homeFilterCriteriumValue.text =
            getString(R.string.choose_filter_criteria)

        tagsList.clear()
        tagsAdapter.notifyDataSetChanged()
        binding.homeFilterTagsEdit.text.clear()

    }

    override fun onDestroyView() {
        super.onDestroyView()
        friendsListener?.remove()
        _binding = null
    }

    private fun resetVariables()
    {
        selectedFromCountry = null
        selectedFromCity = null
        selectedToCountry = null
        selectedToCity = null
        selectedFromDate = null
        selectedToDate = null
        filterCriteria = null
        filterTags = emptyList()
        friendsApplied = false
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment HomeFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            HomeFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}