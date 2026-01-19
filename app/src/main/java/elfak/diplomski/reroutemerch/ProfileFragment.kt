package elfak.diplomski.reroutemerch

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.ImageView
import android.widget.ImageButton
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import elfak.diplomski.reroutemerch.Adapters.FriendListAdapter
import elfak.diplomski.reroutemerch.databinding.FragmentProfileBinding
import elfak.diplomski.reroutemerch.Adapters.FriendRequestAdapter
import elfak.diplomski.reroutemerch.Adapters.JobsAdapter
import elfak.diplomski.reroutemerch.Adapters.WishlistAdapter
import elfak.diplomski.reroutemerch.Models.User
import elfak.diplomski.reroutemerch.Models.WishlistItem
import coil.load
import org.jsoup.Jsoup
import elfak.diplomski.reroutemerch.Adapters.TagAdapter
import elfak.diplomski.reroutemerch.Adapters.TagSoloAdapter
import android.os.Handler
import android.os.Looper
import com.google.firebase.Timestamp
import elfak.diplomski.reroutemerch.Models.City
import elfak.diplomski.reroutemerch.Models.Country
import org.json.JSONObject
import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.navigation.fragment.findNavController
import com.google.firebase.firestore.GeoPoint
import elfak.diplomski.reroutemerch.Models.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import java.io.File
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.util.Log
import android.view.KeyEvent
import elfak.diplomski.reroutemerch.Adapters.JobRequestAdapter
import elfak.diplomski.reroutemerch.Adapters.PackageAdapter
import elfak.diplomski.reroutemerch.Adapters.PackageRequestAdapter
import java.util.Calendar
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.QuerySnapshot


lateinit var tagsEditAdapter: TagAdapter


// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [ProfileFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class ProfileFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null
    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var friendsAdapter: FriendListAdapter
    private lateinit var wishlistAdapter : WishlistAdapter
    private lateinit var jobsAdapter: JobsAdapter
    private lateinit var packagesAdapter: PackageAdapter
    private lateinit var adapterFriendRequest: FriendRequestAdapter
    private lateinit var adapterJobRequest: JobRequestAdapter
    private lateinit var adapterPackageRequest: PackageRequestAdapter
    private var pendingFriendsVisibility = false
    private var packagesVisibility = false
    private var pendingJobsVisibility = false
    private var pendingPackagesVisibility = false
    //private lateinit var countries: List<Country>
    private var selectedFromCountry: Country? = null
    private var selectedFromCity: City? = null
    private var selectedToCountry: Country? = null
    private var selectedToCity: City? = null
    private var selectedDate: Timestamp? = null
    // wishlist custom item
    private var customTitle: String? = null
    private var customDescription: String? = null
    private var customImageUrl: String? = null
    private var customImagePublicId: String? = null
    private var isCustomMode = false
    private var customImageUri: Uri? = null
    private var customImagePreview: ImageView? = null
    private lateinit var allCountries: List<Country>
    private lateinit var toCountries: List<Country>
    private var isSavingWishlist = false
    private var jobRequestsListener: ListenerRegistration? = null
    private var packageRequestsListener: ListenerRegistration? = null
    private var packagesListener: ListenerRegistration? = null
    private var jobsListener: ListenerRegistration? = null
    private var friendsListener: ListenerRegistration? = null
    private var friendRequestListener: ListenerRegistration? = null

    private enum class ActiveTab {
        NONE,
        WISHLIST,
        JOBS,
        FRIENDS
    }
    private var activeTab = ActiveTab.NONE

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
        _binding = FragmentProfileBinding.inflate(inflater, container, false)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val user = auth.currentUser
        if (user != null) {
            loadUserData(user.uid)
        } else {
            Toast.makeText(requireContext(), "User not logged in", Toast.LENGTH_SHORT).show()
        }

        binding.profileProfileEdit.setOnClickListener {
            findNavController()
                .navigate(R.id.action_profileFragment_to_editProfileFragment)
        }

        // region adapteri init
        friendsAdapter = FriendListAdapter(emptyList()) { user ->
            val bundle = Bundle().apply {
                putString("otherUserId", user.uid)
            }
            findNavController().navigate(R.id.otherProfileFragment, bundle)
        }
        // kasnije fja za wishlist item
        wishlistAdapter = WishlistAdapter(
            mutableListOf(),
            onItemClick = { item ->
                showWishlistDetailsDialog(item)
            },
            onDeleteClick = { item ->
                showDeleteWishlistDialog(item)
            }
        )

        jobsAdapter = JobsAdapter(
            mutableListOf(),
            onItemClick = { item -> showJobDetailsDialog(item) },
            onCancelJobClick = { item -> cancelJob(item) }
        )
        // endregion

        binding.profileTabListLayout.layoutManager = LinearLayoutManager(requireContext())

        // region prijatelji  ********
        binding.profileFriends.setOnClickListener {
            if (activeTab == ActiveTab.FRIENDS) {
                // zatvori
                //resetAllTabs()
                activeTab = ActiveTab.NONE
                pendingFriendsVisibility = false

                binding.profileTabListLayout.visibility = View.GONE
                binding.profilePendingFriendListLayoutAll.visibility = View.GONE
                binding.profilePendingFriendListLayout.visibility = View.GONE
                binding.profileAddWishlistItemCard.visibility = View.GONE
                binding.profileAddWishlistItemUnderline.visibility = View.GONE
                binding.profilePendingFriendListUnderline.visibility = View.GONE
                binding.profilePendingFriendListLayoutAll.visibility  = View.GONE
                binding.profilePendingJobRequestLayoutAll.visibility = View.GONE
                binding.profilePendingJobRequestListLayout.visibility  = View.GONE
                binding.profilePendingJobRequestUnderline.visibility  = View.GONE
                binding.profilePendingPackageRequestLayoutAll.visibility = View.GONE
                binding.profilePendingPackageRequestListLayout.visibility = View.GONE
                binding.profilePendingPackageRequestUnderline.visibility = View.GONE
                binding.packageListTextview.visibility = View.GONE
                binding.packageListLayoutAll.visibility = View.GONE
                binding.profilePackageListRecyclerview.visibility = View.GONE
                binding.profilePackageUnderline.visibility = View.GONE

                deactivateTab(binding.profileFriends)
                return@setOnClickListener
            }

            // otvori
            //resetAllTabs()
            activeTab = ActiveTab.FRIENDS
            pendingFriendsVisibility = false

            binding.profileTabListLayout.visibility = View.VISIBLE
            binding.profilePendingFriendListLayoutAll.visibility = View.VISIBLE
            binding.profilePendingFriendListLayout.visibility = View.GONE
            binding.profilePendingJobRequestLayoutAll.visibility = View.GONE
            binding.profilePendingJobRequestListLayout.visibility  = View.GONE
            binding.profilePendingJobRequestUnderline.visibility  = View.GONE
            binding.profileAddWishlistItemCard.visibility = View.GONE
            binding.profileAddWishlistItemUnderline.visibility = View.GONE
            binding.profilePendingPackageRequestLayoutAll.visibility = View.GONE
            binding.profilePendingPackageRequestListLayout.visibility = View.GONE
            binding.profilePendingPackageRequestUnderline.visibility = View.GONE
            binding.packageListTextview.visibility = View.GONE
            binding.packageListLayoutAll.visibility = View.GONE
            binding.profilePackageListRecyclerview.visibility = View.GONE
            binding.profilePackageUnderline.visibility = View.GONE

            activateTab(binding.profileFriends)
            deactivateTab(binding.profileWishlist)
            deactivateTab(binding.profileJobs)

            //binding.profileTabListLayout.layoutManager = LinearLayoutManager(requireContext())
            binding.profileTabListLayout.adapter = friendsAdapter

            //loadFriends()
            listenFriends()

            adapterFriendRequest = FriendRequestAdapter(
                emptyList(),
                onAccept = { user -> acceptRequest(user.uid) },
                onDecline = { user -> declineRequest(user.uid) }
            )

            binding.profilePendingFriendListLayout.layoutManager =
                LinearLayoutManager(requireContext())
            binding.profilePendingFriendListLayout.adapter = adapterFriendRequest

            //loadPendingRequests()
            listenPendingRequests()

            binding.profilePendingFriendList.setOnClickListener {
                if (pendingJobsVisibility)
                {
                    pendingJobsVisibility = false
                    pendingPackagesVisibility = false
                    binding.profilePendingJobRequest.text =
                        getString(R.string.pending_job_request)
                    binding.profilePendingJobRequestUnderline.visibility = View.GONE
                    binding.profilePendingJobRequestListLayout.visibility = View.GONE

                }
                pendingFriendsVisibility = !pendingFriendsVisibility  // okreni stanje

                if (pendingFriendsVisibility) {
                    binding.profilePendingFriendListLayout.visibility = View.VISIBLE
                    binding.profilePendingFriendList.text =
                        getString(R.string.pending_friend_request_loaded)
                    binding.profilePendingFriendListUnderline.visibility = View.VISIBLE
                } else {
                    binding.profilePendingFriendListLayout.visibility = View.GONE
                    binding.profilePendingFriendList.text = getString(R.string.pending_friend_request)
                    binding.profilePendingFriendListUnderline.visibility = View.GONE
                }
            }
        }
        // endregion

        // region wishlist  ********

        // region klik za prikaz wishlista VISIBILITY
        binding.profileWishlist.setOnClickListener {
            // vidljivost
            if (activeTab == ActiveTab.WISHLIST)
            {
                activeTab = ActiveTab.NONE

                binding.profileAddWishlistItemCard.visibility = View.GONE
                binding.profileTabListLayout.visibility = View.GONE
                binding.profileAddWishlistItemUnderline.visibility = View.GONE
                binding.profilePendingFriendListLayoutAll.visibility = View.GONE
                binding.profilePendingJobRequestLayoutAll.visibility = View.GONE
                binding.profilePendingJobRequestUnderline.visibility  = View.GONE
                binding.profilePendingPackageRequestLayoutAll.visibility = View.GONE
                binding.profilePendingPackageRequestListLayout.visibility = View.GONE
                binding.profilePendingPackageRequestUnderline.visibility = View.GONE
                binding.packageListTextview.visibility = View.GONE
                binding.packageListLayoutAll.visibility = View.GONE
                binding.profilePackageListRecyclerview.visibility = View.GONE
                binding.profilePackageUnderline.visibility = View.GONE

                deactivateTab(binding.profileWishlist)
                return@setOnClickListener
            }
            else
            {
                activeTab = ActiveTab.WISHLIST
                binding.profilePendingJobRequestLayoutAll.visibility = View.GONE
                binding.profilePendingJobRequestListLayout.visibility  = View.GONE
                binding.profilePendingJobRequestUnderline.visibility  = View.GONE
                binding.profileAddWishlistItemCard.visibility = View.VISIBLE
                binding.profilePendingFriendListLayoutAll.visibility = View.GONE
                binding.profileAddWishlistItemUnderline.visibility = View.VISIBLE
                binding.profileTabListLayout.visibility = View.VISIBLE
                binding.profilePendingPackageRequestLayoutAll.visibility = View.VISIBLE
                binding.profilePendingPackageRequestListLayout.visibility = View.GONE
                binding.profilePendingPackageRequestUnderline.visibility = View.GONE
                binding.packageListTextview.visibility = View.VISIBLE
                binding.packageListLayoutAll.visibility = View.VISIBLE
                binding.profilePackageListRecyclerview.visibility = View.GONE
                binding.profilePackageUnderline.visibility = View.GONE
                binding.profilePendingPackageRequest.text = getString(R.string.pending_package_request)


                if (pendingFriendsVisibility)
                {
                    pendingFriendsVisibility = false
                    binding.profilePendingFriendList.text =
                        getString(R.string.pending_friend_request)
                    binding.profilePendingFriendListUnderline.visibility = View.GONE
                    binding.profilePendingFriendListLayout.visibility = View.GONE
                    binding.packageListTextview.visibility = View.GONE
                    binding.packageListLayoutAll.visibility = View.GONE
                    binding.profilePackageListRecyclerview.visibility = View.GONE
                    binding.profilePackageUnderline.visibility = View.GONE
                }


                // sredi
                deactivateTab(binding.profileFriends)
                activateTab(binding.profileWishlist)
                deactivateTab(binding.profileJobs)



                binding.profileTabListLayout.adapter = wishlistAdapter
               // binding.profileTabListLayout.layoutManager = LinearLayoutManager(requireContext())

                loadWishlist()
            }
        }
        // endregion

        // region za packages

        packagesAdapter = PackageAdapter(
            mutableListOf(),
            onItemClick = { item -> showPackageDetailsDialog(item) },
            onCancelPackageClick = { item -> cancelPackage(item) }
        )

        binding.profilePackageListRecyclerview.layoutManager = LinearLayoutManager(requireContext())
        binding.profilePackageListRecyclerview.adapter = packagesAdapter

        //loadPackages()
        listenPackages()

        // region za pending packages
        binding.packageListLayoutAll.setOnClickListener{
            packagesVisibility = !packagesVisibility
            pendingJobsVisibility = false
            pendingFriendsVisibility = false


            if (packagesVisibility) {
                binding.packageListLayoutAll.visibility = View.VISIBLE
                binding.packageListTextview.text =
                    getString(R.string.package_list_loaded)
                binding.profilePackageListRecyclerview.visibility = View.VISIBLE
                binding.profilePackageUnderline.visibility = View.VISIBLE
            } else {

                binding.packageListLayoutAll.visibility = View.VISIBLE
                binding.profilePackageListRecyclerview.visibility = View.GONE
                binding.packageListTextview.text = getString(R.string.package_list)
                binding.packageListTextview.visibility = View.VISIBLE
                binding.profilePackageUnderline.visibility = View.GONE
            }
        }
        // endregion

        //endregion

        // region za pending packages
        adapterPackageRequest = PackageRequestAdapter(
            mutableListOf(),
            onItemClick = { item -> showPackageDetailsDialog(item) },
            onDeclinePackageRequestClick = { item -> declinePackageRequest(item) },
            onAcceptPackageRequestClick = { item -> acceptPackageRequest(item) }
        )

        binding.profilePendingPackageRequestListLayout.layoutManager = LinearLayoutManager(requireContext())
        binding.profilePendingPackageRequestListLayout.adapter = adapterPackageRequest

        //loadPackageRequests()
        listenPackageRequests()


        // region klik za pending packages
        binding.profilePendingPackageRequestLayoutAll.setOnClickListener{
            pendingPackagesVisibility = !pendingPackagesVisibility  // okreni stanje

            if (pendingPackagesVisibility) {
                binding.profilePendingPackageRequest.text = getString(R.string.pending_package_request_loaded)
                binding.profilePendingPackageRequestListLayout.visibility = View.VISIBLE
                binding.profilePendingPackageRequestUnderline.visibility = View.VISIBLE
            } else {
                binding.profilePendingPackageRequestListLayout.visibility = View.GONE
                binding.profilePendingPackageRequest.text = getString(R.string.pending_package_request)
                binding.profilePendingPackageRequestUnderline.visibility = View.GONE
            }
        }
        // endregion

        // endregion

        // region wishlist new item card

        binding.profileAddWishlistItemCard.setOnClickListener {

            val dialogView = layoutInflater.inflate(R.layout.wishlist_item_new, null)

            val dialog = AlertDialog.Builder(requireContext())
                .setView(dialogView)
                .setCancelable(true)
                .create()


            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            dialog.show()

            dialog.setOnKeyListener { _, keyCode, _ ->
                if (keyCode == KeyEvent.KEYCODE_BACK) {
                    isSavingWishlist
                } else {
                    false
                }
            }

            // region dodavanje hashtagova

            val tagsList = mutableListOf<String>()

            val tagsRecycler = dialogView.findViewById<RecyclerView>(R.id.wishlist_item_new_tags_recyclerview)
            //tagsRecycler.layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            val flexbox = FlexboxLayoutManager(requireContext())
            flexbox.flexDirection = FlexDirection.ROW
            flexbox.flexWrap = FlexWrap.WRAP

            tagsRecycler.layoutManager = flexbox

            var tagsAdapter: TagAdapter? = null
            tagsAdapter = TagAdapter(tagsList) { tagToRemove ->
                val index = tagsList.indexOf(tagToRemove)
                if (index >= 0) {
                    tagsList.removeAt(index)
                    tagsAdapter?.notifyItemRemoved(index)
                }
            }

            tagsRecycler.adapter = tagsAdapter

            dialogView.findViewById<View>(R.id.wishlist_item_new_tags_button).setOnClickListener {

                val editText = dialogView.findViewById<EditText>(R.id.wishlist_item_new_tags_edit)
                val text = editText.text.toString().trim()

                if (text.isNotEmpty()) {
                    tagsList.add(text)
                    tagsAdapter.notifyItemInserted(tagsList.size - 1)
                    editText.text.clear()
                }


            }
            //endregion

            // region za biranje zemlje i grada

            // inicijalizacija drzava
            //countries = loadCountries()
            allCountries = loadCountries()
            toCountries = allCountries.filter { !it.isEU() }


            // reset selekcija svaki put kad se dialog otvori
            selectedFromCountry = null
            selectedFromCity = null
            selectedToCountry = null
            selectedToCity = null


            // region from
            val fromCountryValue = dialogView.findViewById<TextView>(R.id.wishlist_item_new_from_country_value)
            val fromCityValue = dialogView.findViewById<TextView>(R.id.wishlist_item_new_from_city_value)

            // region country
            dialogView.findViewById<View>(R.id.wishlist_item_new_from_country_pick).setOnClickListener {

                val countryNames = allCountries.map { it.name }

                showPickDialog(
                    title = "Choose country",
                    items = countryNames
                ) { pickedName ->

                    fromCountryValue.text = pickedName

                    selectedFromCountry = allCountries.firstOrNull { it.name == pickedName }

                    // reset grada kad se promeni drzava
                    fromCityValue.text = getString(R.string.choose_city)
                    selectedFromCity = null
                }
            }
            // endregion

            // region city
            dialogView.findViewById<View>(R.id.wishlist_item_new_from_city_pick).setOnClickListener {

                val country = selectedFromCountry
                if (country == null) {
                    Toast.makeText(
                        requireContext(),
                        "First choose country",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                val cityNames = country.cities.map { it.name }

                showPickDialog(
                    title = "Choose city",
                    items = cityNames
                ) { pickedCity ->
                    fromCityValue.text = pickedCity
                    selectedFromCity = country.cities.firstOrNull { it.name == pickedCity }
                }
            }
            // endregion

            // endregion

            // region to
            val toCountryValue = dialogView.findViewById<TextView>(R.id.wishlist_item_new_to_country_value)
            val toCityValue = dialogView.findViewById<TextView>(R.id.wishlist_item_new_to_city_value)

            // region country
            dialogView.findViewById<View>(
                R.id.wishlist_item_new_to_country_pick
            ).setOnClickListener {

                val countryNames = toCountries.map { it.name }

                showPickDialog(
                    title = "Choose destination country",
                    items = countryNames
                ) { pickedName ->

                    toCountryValue.text = pickedName

                    selectedToCountry = toCountries.firstOrNull { it.name == pickedName }

                    // reset grada kad se promeni drzava
                    toCityValue.text = getString(R.string.choose_city)
                    selectedToCity = null
                }
            }
            // endregion

            // region city
            dialogView.findViewById<View>(
                R.id.wishlist_item_new_to_city_pick
            ).setOnClickListener {

                val country = selectedToCountry
                if (country == null) {
                    Toast.makeText(
                        requireContext(),
                        "First choose destination country",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }

                val cities = country.cities.filter { !it.isAnyCity() }

                val cityNames = cities.map { it.name }

                showPickDialog(
                    title = "Choose destination city",
                    items = cityNames
                ) { pickedCity ->
                    toCityValue.text = pickedCity
                    selectedToCity = country.cities.firstOrNull { it.name == pickedCity }
                }
            }
            // endregion

            // endregion

            // endregion

            // region kalendar
            dialogView.findViewById<View>(R.id.wishlist_item_new_date_layout).setOnClickListener {

                val dateValue = dialogView.findViewById<TextView>(
                    R.id.wishlist_item_new_date_value
                )

                // danasnji datum kao default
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
                        selectedDate = Timestamp(selectedCalendar.time)

                        // format za prikaz u UI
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

            // region za custom button
            dialogView.findViewById<View>(R.id.wishlist_item_new_custom_button).setOnClickListener {

                val noUrlView = layoutInflater.inflate(
                    R.layout.wishlist_item_new_no_url,
                    null
                )

                val noUrlDialog = AlertDialog.Builder(requireContext())
                    .setView(noUrlView)
                    .setCancelable(true)
                    .create()

                noUrlDialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                noUrlDialog.show()

                val titleEdit = noUrlView.findViewById<EditText>(
                    R.id.wishlist_item_new_title_value
                )
                val descriptionEdit = noUrlView.findViewById<EditText>(
                    R.id.wishlist_item_new_description_value
                )
                val imageView = noUrlView.findViewById<ImageView>(
                    R.id.wishlist_item_new_no_URL_photo
                )

                titleEdit.setText(customTitle ?: "")
                descriptionEdit.setText(customDescription ?: "")

                customImageUri?.let {
                    imageView.setImageURI(it)
                }

                customImagePreview = imageView

                imageView.setOnClickListener {
                    showImagePickerDialog()
                }

                /*                    customImageUri?.let {
                                        imageView.setImageURI(it)
                                    }*/

                // ok dugme u custom dialogu
                noUrlView.findViewById<View>(
                    R.id.wishlist_item_new_ok_button_custom
                ).setOnClickListener {

                    val title = titleEdit.text.toString().trim()
                    val description = descriptionEdit.text.toString().trim()

                    if (title.isEmpty() || description.isEmpty()) {
                        Toast.makeText(
                            requireContext(),
                            "Title and description are required",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setOnClickListener
                    }

                    customTitle = title
                    customDescription = description
                    isCustomMode = true

                    Toast.makeText(
                        requireContext(),
                        "Custom item ready",
                        Toast.LENGTH_SHORT
                    ).show()

                    noUrlDialog.dismiss()
                }
            }




            // endregion

            // region dodaj wishlist item (OK dugme)

            dialogView.findViewById<View>(R.id.wishlist_item_new_ok_button).setOnClickListener { btn ->

                if (isSavingWishlist) return@setOnClickListener

                if (selectedFromCountry == null) {
                    Toast.makeText(requireContext(), "Select FROM country", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (selectedFromCity == null) {
                    Toast.makeText(requireContext(), "Select FROM city", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (selectedToCountry == null) {
                    Toast.makeText(requireContext(), "Select TO country", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (selectedToCity == null) {
                    Toast.makeText(requireContext(), "Select TO city", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val urlEdit = dialogView.findViewById<EditText>(
                    R.id.wishlist_item_new_URL_edit
                )
                val urlText = urlEdit.text.toString().trim()

                if (!isCustomMode && urlText.isEmpty()) {
                    Toast.makeText(requireContext(), "Enter URL or add custom item", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                if (isCustomMode && (customTitle.isNullOrBlank() || customDescription.isNullOrBlank())) {
                    Toast.makeText(requireContext(), "Custom title and description required", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                isSavingWishlist = true
                btn.isEnabled = false
                btn.alpha = 0.5f

                // lokacije
                val locationFrom =
                    selectedFromCity?.let {
                        if (it.lat != null && it.lng != null)
                            GeoPoint(it.lat, it.lng)
                        else
                            null
                    }

                val locationTo =
                    selectedToCity?.let {
                        if (it.lat != null && it.lng != null)
                            GeoPoint(it.lat, it.lng)
                        else
                            null
                    }

                // custom
                if (isCustomMode) {

                    // custom sa slikom
                    if (customImageUri != null) {

                        uploadCustomImageToCloudinary(customImageUri!!) { imageUrl, publicId ->

                            createWishlistItem(
                                isCustom = true,
                                url = null,
                                previewTitle = null,
                                previewImageUrl = null,

                                customTitle = customTitle,
                                customDescription = customDescription,
                                customImageUrl = imageUrl,
                                customImagePublicId = publicId,

                                selectedDate = selectedDate,
                                tags = tagsList,

                                fromCountry = selectedFromCountry?.name,
                                fromCity = selectedFromCity?.name,
                                fromLocation = locationFrom,

                                toCountry = selectedToCountry?.name,
                                toCity = selectedToCity?.name,
                                toLocation = locationTo
                            ) {
                                dialog.dismiss()
                                resetWishlistFormState()
                            }
                        }

                    } else {
                        // custom bez slike
                        createWishlistItem(
                            isCustom = true,
                            url = null,
                            previewTitle = null,
                            previewImageUrl = null,

                            customTitle = customTitle,
                            customDescription = customDescription,
                            customImageUrl = null,
                            customImagePublicId = null,

                            selectedDate = selectedDate,
                            tags = tagsList,

                            fromCountry = selectedFromCountry?.name,
                            fromCity = selectedFromCity?.name,
                            fromLocation = locationFrom,

                            toCountry = selectedToCountry?.name,
                            toCity = selectedToCity?.name,
                            toLocation = locationTo
                        ) {
                            dialog.dismiss()
                            resetWishlistFormState()
                        }
                    }

                    return@setOnClickListener
                }

                // url
                fetchPreviewFromUrl(urlText) { fetchedTitle, fetchedImageUrl ->

                    createWishlistItem(
                        isCustom = false,
                        url = urlText,
                        previewTitle = fetchedTitle ?: "Unknown item",
                        previewImageUrl = fetchedImageUrl ?: "",

                        customTitle = null,
                        customDescription = null,
                        customImageUrl = null,
                        customImagePublicId = null,

                        selectedDate = selectedDate,
                        tags = tagsList,

                        fromCountry = selectedFromCountry?.name,
                        fromCity = selectedFromCity?.name,
                        fromLocation = locationFrom,

                        toCountry = selectedToCountry?.name,
                        toCity = selectedToCity?.name,
                        toLocation = locationTo
                    ) {
                        dialog.dismiss()
                        resetWishlistFormState()
                    }
                }
            }

            // endregion
        }
        //endregion


        // endregion

        //region jobs  ********
        // klik za prikaz jobs
        binding.profileJobs.setOnClickListener {

            pendingFriendsVisibility = !pendingFriendsVisibility
            if (activeTab == ActiveTab.JOBS) {
                resetAllTabs()
                activeTab = ActiveTab.NONE
                return@setOnClickListener
            }

            resetAllTabs()
            activeTab = ActiveTab.JOBS
            activateTab(binding.profileJobs)

            binding.profileTabListLayout.visibility = View.VISIBLE
            binding.profilePendingJobRequestLayoutAll.visibility = View.VISIBLE
            binding.profilePendingJobRequestListLayout.visibility = View.GONE
            binding.profilePendingJobRequestUnderline.visibility = View.GONE

            binding.profileTabListLayout.adapter = jobsAdapter
            //binding.profileTabListLayout.layoutManager = LinearLayoutManager(requireContext())

            listenJobs()
            //loadJobs()

            adapterJobRequest = JobRequestAdapter(
                mutableListOf(),
                onItemClick = { item -> showJobDetailsDialog(item) },
                onCancelJobRequestClick = { item -> cancelJobRequest(item) }
            )

            binding.profilePendingJobRequestListLayout.layoutManager = LinearLayoutManager(requireContext())
            binding.profilePendingJobRequestListLayout.adapter = adapterJobRequest

            //loadJobRequests()
            listenJobRequests()

            binding.profilePendingJobRequestLayoutAll.setOnClickListener {
                if (pendingFriendsVisibility)
                {
                    pendingFriendsVisibility = false
                    pendingPackagesVisibility = false
                    binding.profilePendingFriendList.text =
                        getString(R.string.pending_friend_request)
                    binding.profilePendingFriendListUnderline.visibility = View.GONE
                    binding.profilePendingFriendListLayout.visibility = View.GONE
                }
                pendingJobsVisibility = !pendingJobsVisibility  // okreni stanje

                if (pendingJobsVisibility) {
                    binding.profilePendingJobRequestLayoutAll.visibility = View.VISIBLE
                    binding.profilePendingJobRequest.text =
                        getString(R.string.pending_job_request_loaded)
                    binding.profilePendingJobRequestListLayout.visibility = View.VISIBLE
                    binding.profilePendingJobRequestUnderline.visibility = View.VISIBLE
                } else {
                    binding.profilePendingJobRequestListLayout.visibility = View.GONE
                    binding.profilePendingJobRequest.text = getString(R.string.pending_job_request)
                    binding.profilePendingJobRequestUnderline.visibility = View.GONE
                }
            }
        }

        //endregion

        return binding.root
    }

    private fun loadUserData(userId: kotlin.String) {


        db.collection("users").document(userId)
            .get()
            .addOnSuccessListener { document ->

                if (!isAdded || _binding == null) return@addOnSuccessListener

                if (document != null && document.exists()) {
                    val name = document.getString("name") ?: "Unknown"
                    val surname = document.getString("surname") ?: ""
                    val country = document.getString("country") ?: "Unknown"
                    val city = document.getString("city") ?: "Unknown"
                    val ratingMap = document.get("rating") as? Map<String, Number>
                    val average = ratingMap?.get("average")?.toDouble() ?: 0.0
                    val count = ratingMap?.get("count")?.toInt() ?: 0
                    val rating = if (count > 0) average / count else 0.0
                    val ratingText = String.format("%.1f", rating)
                    val imageUrl = document.getString("profileImageUrl")

                    // avatar
                    binding.profilePhoto.load(imageUrl) {
                        placeholder(R.drawable.baseline_account_circle_24)
                        error(R.drawable.baseline_account_circle_24)
                        crossfade(true)
                    }

                    binding.profileName.text = "$name $surname"
                    binding.profileCountry.text = country
                    binding.profileCity.text = city
                    binding.profileRating.text = "Rating: $ratingText"

                } else {
                    Toast.makeText(requireContext(), "No user data found", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener { e ->
                if (!isAdded || _binding == null) return@addOnFailureListener
                Toast.makeText(requireContext(), "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // region friends
    private fun loadPendingRequests() {

        val uid = auth.currentUser?.uid ?: return

        db.collection("users").document(uid)
            .get()
            .addOnSuccessListener { doc ->

                if (!isAdded || _binding == null) return@addOnSuccessListener

                val incoming = doc.get("friendrequests.incoming") as? List<String> ?: emptyList()

                if (incoming.isEmpty()) {
                    adapterFriendRequest.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val users = mutableListOf<User>()
                var loaded = 0

                for (senderId in incoming) {
                    db.collection("users").document(senderId)
                        .get()
                        .addOnSuccessListener { senderDoc ->

                            if (!isAdded || _binding == null) return@addOnSuccessListener

                            val u = senderDoc.toObject(User::class.java)?.copy(uid = senderDoc.id)
                            if (u != null) users.add(u)

                            loaded++

                            if (loaded == incoming.size) {
                                adapterFriendRequest.updateList(users)
                            }
                        }
                }
            }
    }

    private fun listenPendingRequests() {

        val uid = auth.currentUser?.uid ?: return

        friendRequestListener?.remove()

        friendRequestListener = db.collection("users")
            .document(uid)
            .addSnapshotListener { doc, error ->

                if (error != null || doc == null) return@addSnapshotListener
                if (!isAdded || _binding == null) return@addSnapshotListener

                val incoming =
                    doc.get("friendrequests.incoming") as? List<String> ?: emptyList()

                if (incoming.isEmpty()) {
                    adapterFriendRequest.updateList(emptyList())
                    return@addSnapshotListener
                }

                val users = mutableListOf<User>()
                var loaded = 0
                val total = incoming.size

                for (senderId in incoming) {

                    db.collection("users")
                        .document(senderId)
                        .get()
                        .addOnSuccessListener { senderDoc ->

                            senderDoc.toObject(User::class.java)
                                ?.copy(uid = senderDoc.id)
                                ?.let { users.add(it) }

                            loaded++
                            if (loaded == total) {
                                adapterFriendRequest.updateList(users)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == total) {
                                adapterFriendRequest.updateList(users)
                            }
                        }
                }
            }
    }

    private fun acceptRequest(otherUid: String) {

        val uid = auth.currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()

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
        }
            .addOnSuccessListener {
                if (!isAdded || _binding == null) return@addOnSuccessListener
                loadPendingRequests()
                loadFriends()
            }
            .addOnFailureListener { e ->
                if (!isAdded || _binding == null) return@addOnFailureListener
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
            }
    }

    private fun declineRequest(otherUid: String) {

        val uid = auth.currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()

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
        }
            .addOnSuccessListener {
                if (!isAdded || _binding == null) return@addOnSuccessListener
                loadPendingRequests()
            }
            .addOnFailureListener { e ->
                if (!isAdded || _binding == null) return@addOnFailureListener
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
            }
    }

    private fun loadFriends() {

        val myUid = auth.currentUser?.uid ?: return

        db.collection("users")
            .document(myUid)
            .collection("friends")
            .get()
            .addOnSuccessListener { snapshot ->

                if (!isAdded || _binding == null) return@addOnSuccessListener

                if (snapshot.isEmpty) {
                    friendsAdapter.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val result = mutableListOf<User>()
                var loaded = 0

                for (doc in snapshot.documents) {

                    val friendUid = doc.id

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
            .addOnFailureListener {
                Toast.makeText(
                    requireContext(),
                    "Failed to load friends",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun listenFriends() {

        val myUid = auth.currentUser?.uid ?: return

        friendsListener?.remove()

        friendsListener = db.collection("users")
            .document(myUid)
            .collection("friends")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener
                if (!isAdded || _binding == null) return@addSnapshotListener

                if (snapshot.isEmpty) {
                    friendsAdapter.updateList(emptyList())
                    return@addSnapshotListener
                }

                val result = mutableListOf<User>()
                var loaded = 0
                val total = snapshot.size()

                for (doc in snapshot.documents) {

                    val friendUid = doc.id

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

    // endregion

    // region jobs
    private fun loadJobs() {

        val myUid = auth.currentUser?.uid ?: return

        db.collection("users")
            .document(myUid)
            .collection("jobs")
            .get()
            .addOnSuccessListener { snapshot ->

                if (snapshot.isEmpty) {
                    jobsAdapter.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val result = mutableListOf<JobPackageItem>()
                var loaded = 0

                for (doc in snapshot) {

                    val wishlistId = doc.getString("wishlistId")
                    val ownerId = doc.getString("ownerId")
                    val jobId = doc.id

                    if (wishlistId == null || ownerId == null) {
                        loaded++
                        continue
                    }

                    db.collection("users")
                        .document(ownerId)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->

                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishDoc.id

                                result.add(
                                    JobPackageItem(
                                        item = item, ownerId = ownerId, requesterId = myUid, jobId = jobId, "")
                                )
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                Log.d("JOBS_DEBUG_success", "result size = ${result.size}")
                                result.forEach {
                                    Log.d("JOBS_DEBUG_success", "jobId=${it.jobId}, packageId=${it.packageId}")
                                }
                                jobsAdapter.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                Log.d("JOBS_DEBUG_failed", "result size = ${result.size}")
                                result.forEach {
                                    Log.d("JOBS_DEBUG_failed", "jobId=${it.jobId}, packageId=${it.packageId}")
                                }
                                jobsAdapter.updateList(result)
                            }
                        }
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    requireContext(),
                    "Failed to load jobs",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun loadJobRequests() {
        val myUid = auth.currentUser?.uid ?: return

        db.collection("users")
            .document(myUid)
            .collection("jobRequests")
            .get()
            .addOnSuccessListener { snapshot ->

                if (snapshot.isEmpty) {
                    adapterJobRequest.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val result = mutableListOf<JobPackageItem>()
                var loaded = 0

                for (doc in snapshot) {

                    val wishlistId = doc.getString("wishlistId")
                    val ownerId = doc.getString("ownerId")
                    val jobId = doc.id

                    if (wishlistId == null || ownerId == null) {
                        loaded++
                        continue
                    }

                    db.collection("users")
                        .document(ownerId)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->

                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishDoc.id
                                val jobItem: JobPackageItem = JobPackageItem(item, ownerId, myUid, jobId, "")
                                result.add(jobItem)
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                adapterJobRequest.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                adapterJobRequest.updateList(result)
                            }
                        }
                }
            }


    }

    private fun cancelJob(item: JobPackageItem) {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ownerId = item.ownerId
        val wishlistId = item.item.id ?: return
        val jobId = item.jobId ?: return

        val db = FirebaseFirestore.getInstance()

        val myJobRef = db.collection("users")
            .document(myUid)
            .collection("jobs")
            .document(jobId)

        val ownerPackagesQuery = db.collection("users")
            .document(ownerId)
            .collection("packages")
            .whereEqualTo("wishlistId", wishlistId)
            .whereEqualTo("requesterId", myUid)

        val wishlistRef = db.collection("users")
            .document(ownerId)
            .collection("wishlist")
            .document(wishlistId)

        ownerPackagesQuery.get()
            .addOnSuccessListener { ownerPackages ->

                db.runBatch { batch ->

                    batch.delete(myJobRef)

                    for (doc in ownerPackages.documents) {
                        batch.delete(doc.reference)
                    }

                    batch.update(wishlistRef, "status", "open")
                }
                    .addOnSuccessListener {
                        Toast.makeText(
                            requireContext(),
                            "Job cancelled successfully",
                            Toast.LENGTH_SHORT
                        ).show()

                        loadJobs()
                        loadPackages()
                        loadWishlist()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(
                            requireContext(),
                            "Failed to cancel job: ${e.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    requireContext(),
                    "Failed to load owner packages: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun cancelJobRequest(item: JobPackageItem) {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ownerId = item.ownerId
        val wishlistId = item.item.id ?: return

        val db = FirebaseFirestore.getInstance()

        // jobRequest
        val myJobRequestQuery = db.collection("users")
            .document(myUid)
            .collection("jobRequests")
            .whereEqualTo("wishlistId", wishlistId)
            .whereEqualTo("ownerId", ownerId)

        // packageRequest
        val ownerPackageRequestQuery = db.collection("users")
            .document(ownerId)
            .collection("packageRequests")
            .whereEqualTo("wishlistId", wishlistId)
            .whereEqualTo("requesterId", myUid)

        Tasks.whenAllSuccess<QuerySnapshot>(
            myJobRequestQuery.get(),
            ownerPackageRequestQuery.get()
        ).addOnSuccessListener { results ->

            val myJobRequests = results[0] as QuerySnapshot
            val ownerPackageRequests = results[1] as QuerySnapshot

            db.runBatch { batch ->

                // ja
                for (doc in myJobRequests.documents) {
                    batch.delete(doc.reference)
                }

                // other
                for (doc in ownerPackageRequests.documents) {
                    batch.delete(doc.reference)
                }
            }
                .addOnSuccessListener {
                    Toast.makeText(
                        requireContext(),
                        "Job request cancelled",
                        Toast.LENGTH_SHORT
                    ).show()

                    loadJobRequests()
                    loadPackageRequests()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(
                        requireContext(),
                        "Cancel failed: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }

        }
    }

    private fun showJobDetailsDialog(item: JobPackageItem) {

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

            Toast.makeText(
                requireContext(),
                "Link copied to clipboard.",
                Toast.LENGTH_SHORT
            ).show()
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
            .collection("users")
            .document(item.ownerId)
            .get()
            .addOnSuccessListener { doc ->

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

            val bundle = Bundle().apply {
                putString("otherUserId", item.ownerId)
            }

            dialog.dismiss()

            findNavController().navigate(
                R.id.otherProfileFragment,
                bundle
            )
        }

        dialog.show()
    }

    private fun listenJobRequests() {

        val myUid = auth.currentUser?.uid ?: return

        jobRequestsListener?.remove()

        jobRequestsListener = db.collection("users")
            .document(myUid)
            .collection("jobRequests")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener

                val result = mutableListOf<JobPackageItem>()

                for (doc in snapshot.documents) {

                    val wishlistId = doc.getString("wishlistId") ?: continue
                    val ownerId = doc.getString("ownerId") ?: continue
                    val jobId = doc.id

                    db.collection("users")
                        .document(ownerId)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->
                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishlistId
                                result.add(
                                    JobPackageItem(
                                        item,
                                        ownerId,
                                        myUid,
                                        jobId,
                                        ""
                                    )
                                )
                                adapterJobRequest.updateList(result)
                            }
                        }
                }

                if (snapshot.isEmpty) {
                    adapterJobRequest.updateList(emptyList())
                }
            }
    }

    private fun listenJobs() {

        val myUid = auth.currentUser?.uid ?: return

        jobsListener?.remove()

        jobsListener = db.collection("users")
            .document(myUid)
            .collection("jobs")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener

                if (snapshot.isEmpty) {
                    jobsAdapter.updateList(emptyList())
                    return@addSnapshotListener
                }

                val result = mutableListOf<JobPackageItem>()
                var loaded = 0

                for (doc in snapshot.documents) {

                    val wishlistId = doc.getString("wishlistId")
                    val ownerId = doc.getString("ownerId")
                    val jobId = doc.id

                    if (wishlistId == null || ownerId == null) {
                        loaded++
                        continue
                    }

                    db.collection("users")
                        .document(ownerId)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->

                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishDoc.id

                                result.add(
                                    JobPackageItem(
                                        item = item,
                                        ownerId = ownerId,
                                        requesterId = myUid,
                                        jobId = jobId,
                                        packageId = ""
                                    )
                                )
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                jobsAdapter.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                jobsAdapter.updateList(result)
                            }
                        }
                }
            }
    }


    // endregion

    // region package
    private fun loadPackages() {

        val myUid = auth.currentUser?.uid ?: return

        db.collection("users")
            .document(myUid)
            .collection("packages")
            .get()
            .addOnSuccessListener { snapshot ->

                if (snapshot.isEmpty) {
                    packagesAdapter.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val result = mutableListOf<JobPackageItem>()
                var loaded = 0

                for (doc in snapshot) {

                    val wishlistId = doc.getString("wishlistId")
                    val requesterId = doc.getString("requesterId")
                    val packageId = doc.id

                    if (wishlistId == null || requesterId == null) {
                        loaded++
                        continue
                    }

                    db.collection("users")
                        .document(myUid)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->

                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishDoc.id
                                result.add(
                                    JobPackageItem(
                                        item = item, ownerId = myUid, requesterId = requesterId, "", packageId)
                                )
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                packagesAdapter.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                packagesAdapter.updateList(result)
                            }
                        }
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    requireContext(),
                    "Failed to load packages",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun cancelPackage(item: JobPackageItem) {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val requesterId = item.requesterId
        val wishlistId = item.item.id ?: return

        val db = FirebaseFirestore.getInstance()

        // package
        val myPackagesQuery = db.collection("users")
            .document(myUid)
            .collection("packages")
            .whereEqualTo("wishlistId", wishlistId)
            .whereEqualTo("requesterId", requesterId)

        // jobs
        val requesterJobsQuery = db.collection("users")
            .document(requesterId)
            .collection("jobs")
            .whereEqualTo("wishlistId", wishlistId)
            .whereEqualTo("ownerId", myUid)

        // wishlist
        val wishlistRef = db.collection("users")
            .document(myUid)
            .collection("wishlist")
            .document(wishlistId)

        myPackagesQuery.get()
            .addOnSuccessListener { myPackagesSnapshot ->

                requesterJobsQuery.get()
                    .addOnSuccessListener { requesterJobsSnapshot ->

                        db.runBatch { batch ->

                            for (doc in myPackagesSnapshot.documents) {
                                batch.delete(doc.reference)
                            }

                            for (doc in requesterJobsSnapshot.documents) {
                                batch.delete(doc.reference)
                            }

                            batch.update(wishlistRef, "status", "open")
                        }
                            .addOnSuccessListener {

                                Toast.makeText(
                                    requireContext(),
                                    "Package cancelled successfully",
                                    Toast.LENGTH_SHORT
                                ).show()

                                loadPackages()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(
                                    requireContext(),
                                    "Failed to cancel package: ${e.message}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                    }
            }
    }

    private fun loadPackageRequests() {
        val myUid = auth.currentUser?.uid ?: return

        db.collection("users")
            .document(myUid)
            .collection("packageRequests")
            .get()
            .addOnSuccessListener { snapshot ->

                if (snapshot.isEmpty) {
                    adapterPackageRequest.updateList(emptyList())
                    return@addOnSuccessListener
                }

                val result = mutableListOf<JobPackageItem>()
                var loaded = 0

                for (doc in snapshot) {

                    val wishlistId = doc.getString("wishlistId")
                    val requesterId = doc.getString("requesterId")
                    val packageId = doc.id

                    if (wishlistId == null || requesterId == null) {
                        loaded++
                        continue
                    }

                    db.collection("users")
                        .document(myUid)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->

                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishDoc.id
                                val packageItem: JobPackageItem = JobPackageItem(item, myUid, requesterId, "", packageId )
                                result.add(packageItem)
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                adapterPackageRequest.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                adapterPackageRequest.updateList(result)
                            }
                        }
                }
            }


    }

    private fun acceptPackageRequest(item: JobPackageItem) {

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseFirestore.getInstance()

        val wishlistId = item.item.id ?: return
        val requesterId = item.requesterId
        val packageId = item.packageId // u pack i job request imaju isti id

        // referenca na id wishlista
        val wishlistRef = db.collection("users")
            .document(myUid)
            .collection("wishlist")
            .document(wishlistId)

        db.runBatch { batch ->
            // obrisi package
            batch.delete(
                db.collection("users")
                    .document(myUid)
                    .collection("packageRequests")
                    .document(packageId)
            )

            //
            val myPackageRef = db.collection("users")
                .document(myUid)
                .collection("packages")
                .document()

            batch.set(
                myPackageRef,
                mapOf(
                    "wishlistId" to wishlistId,
                    "requesterId" to requesterId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // obrisi jobRequest
            batch.delete(
                db.collection("users")
                    .document(requesterId)
                    .collection("jobRequests")
                    .document(packageId)
            )

            // napravi job
            val requesterJobRef = db.collection("users")
                .document(requesterId)
                .collection("jobs")
                .document()

            batch.set(
                requesterJobRef,
                mapOf(
                    "wishlistId" to wishlistId,
                    "ownerId" to myUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            // assigned
            batch.update(
                wishlistRef,
                "status",
                "assigned"
            )
        }
            .addOnSuccessListener {
                Toast.makeText(
                    requireContext(),
                    "Package request accepted",
                    Toast.LENGTH_SHORT
                ).show()

                // menjam listu
                loadPackages()
                loadJobs()
                loadWishlist()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    requireContext(),
                    "Failed to accept request: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun declinePackageRequest(item: JobPackageItem) {

        val authUid = FirebaseAuth.getInstance().currentUser?.uid

        val ownerPackagePath =
            "users/${item.ownerId}/packageRequests/${item.packageId}"

        val requesterJobPath =
            "users/${item.requesterId}/jobRequests/${item.packageId}"
        

        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val requesterId = item.requesterId
        val packageId = item.packageId

        val db = FirebaseFirestore.getInstance()


        val myPackageRequestRef = db.collection("users")
            .document(myUid)
            .collection("packageRequests")
            .document(packageId)

        val requesterJobRequestRef = db.collection("users")
            .document(requesterId)
            .collection("jobRequests")
            .document(packageId)

        db.runBatch { batch ->
            batch.delete(myPackageRequestRef)
            batch.delete(requesterJobRequestRef)
        }
            .addOnSuccessListener {
                Toast.makeText(
                    requireContext(),
                    "Request declined",
                    Toast.LENGTH_SHORT
                ).show()

                loadPackageRequests()
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    requireContext(),
                    "Failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun showPackageDetailsDialog(item: JobPackageItem) {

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

            Toast.makeText(
                requireContext(),
                "Link copied to clipboard.",
                Toast.LENGTH_SHORT
            ).show()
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
            .collection("users")
            .document(item.requesterId)
            .get()
            .addOnSuccessListener { doc ->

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

            val bundle = Bundle().apply {
                putString("otherUserId", item.requesterId)
            }

            dialog.dismiss()

            findNavController().navigate(
                R.id.otherProfileFragment,
                bundle
            )
        }

        dialog.show()
    }

    private fun listenPackageRequests() {

        val myUid = auth.currentUser?.uid ?: return

        packageRequestsListener?.remove()

        packageRequestsListener = db.collection("users")
            .document(myUid)
            .collection("packageRequests")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener

                val result = mutableListOf<JobPackageItem>()

                for (doc in snapshot.documents) {

                    val wishlistId = doc.getString("wishlistId") ?: continue
                    val requesterId = doc.getString("requesterId") ?: continue
                    val packageId = doc.id

                    db.collection("users")
                        .document(myUid)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->
                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishlistId
                                result.add(
                                    JobPackageItem(
                                        item,
                                        myUid,
                                        requesterId,
                                        "",
                                        packageId
                                    )
                                )
                                adapterPackageRequest.updateList(result)
                            }
                        }
                }

                if (snapshot.isEmpty) {
                    adapterPackageRequest.updateList(emptyList())
                }
            }
    }

    private fun listenPackages() {

        val myUid = auth.currentUser?.uid ?: return

        packagesListener?.remove()

        packagesListener = db.collection("users")
            .document(myUid)
            .collection("packages")
            .addSnapshotListener { snapshot, error ->

                if (error != null || snapshot == null) return@addSnapshotListener

                if (snapshot.isEmpty) {
                    packagesAdapter.updateList(emptyList())
                    return@addSnapshotListener
                }

                val result = mutableListOf<JobPackageItem>()
                var loaded = 0

                for (doc in snapshot.documents) {

                    val wishlistId = doc.getString("wishlistId")
                    val requesterId = doc.getString("requesterId")
                    val packageId = doc.id

                    if (wishlistId == null || requesterId == null) {
                        loaded++
                        continue
                    }

                    db.collection("users")
                        .document(myUid)
                        .collection("wishlist")
                        .document(wishlistId)
                        .get()
                        .addOnSuccessListener { wishDoc ->

                            wishDoc.toObject(WishlistItem::class.java)?.let { item ->
                                item.id = wishDoc.id

                                result.add(
                                    JobPackageItem(
                                        item = item,
                                        ownerId = myUid,
                                        requesterId = requesterId,
                                        jobId = "",
                                        packageId = packageId
                                    )
                                )
                            }

                            loaded++
                            if (loaded == snapshot.size()) {
                                packagesAdapter.updateList(result)
                            }
                        }
                        .addOnFailureListener {
                            loaded++
                            if (loaded == snapshot.size()) {
                                packagesAdapter.updateList(result)
                            }
                        }
                }
            }
    }

    // endregion

    // region wishlist
    private fun loadWishlist() {
        val uid = auth.currentUser?.uid ?: return

        db.collection("users")
            .document(uid)
            .collection("wishlist")
            .get()
            .addOnSuccessListener { snapshot ->

                val items = mutableListOf<WishlistItem>()

                for (doc in snapshot) {
                    val item = doc.toObject(WishlistItem::class.java)
                    item.id = doc.id
                    items.add(item)
                }

                wishlistAdapter.updateList(items)
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Failed to load wishlist", Toast.LENGTH_SHORT).show()
            }
    }

    private fun showDeleteWishlistDialog(item: WishlistItem) {

        val dialogView = layoutInflater.inflate(
            R.layout.wishlist_item_delete,
            null
        )

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val deletebutton = dialogView.findViewById<ImageView>(
            R.id.wishlist_item_delete
        )

        val cancelbutton = dialogView.findViewById<ImageView>(
            R.id.wishlist_item_delete_cancel
        )

        deletebutton.setOnClickListener {
            deleteWishlistItem(item)
            dialog.dismiss()
        }

        cancelbutton.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun deleteWishlistItem(item: WishlistItem) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val docId = item.id ?: return

        FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("wishlist")
            .document(docId)
            .delete()
            .addOnSuccessListener {

                // brisanje cloudinary
                if (!item.cloudinaru_public_id.isNullOrBlank()) {
                    //deleteFromCloudinary(item.cloudinaru_public_id!!)
                }

                wishlistAdapter.removeItem(item)

                Toast.makeText(
                    requireContext(),
                    "Wishlist item deleted",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .addOnFailureListener {
                Toast.makeText(
                    requireContext(),
                    "Failed to delete item",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }

    private fun showWishlistDetailsDialog(item: WishlistItem) {

        val dialogView = layoutInflater.inflate(
            R.layout.wishlist_item_details,
            null
        )

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogView.findViewById<ImageView>(
            R.id.wishlist_item_details_avatar
        ).load(item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
            crossfade(true)
        }

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_title
        ).text = item.title ?: ""

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_from
        ).text =
            if (!item.from_country.isNullOrBlank() || !item.from_city.isNullOrBlank())
                "From: ${item.from_country}, ${item.from_city}"
            else
                ""

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_to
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
            R.id.wishlist_item_details_date
        ).text = "Date: " + formattedDate

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_status
        ).text = "Status: " + item.status

        dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_description
        ).text = item.description ?: ""

        val urlLayout = dialogView.findViewById<View>(
            R.id.wishlist_item_details_url_layout
        )

        val urlText = dialogView.findViewById<TextView>(
            R.id.wishlist_item_details_url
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
            R.id.wishlist_item_details_url_copy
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


        val tagsRecycler = dialogView.findViewById<RecyclerView>(
            R.id.wishlist_item_details_tags_recyclerview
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

        val editButton = dialogView.findViewById<ImageView>(
            R.id.wishlist_item_details_editButton
        )

        editButton?.setOnClickListener {
            dialog.dismiss()
            showWishlistItemEditDialog(item)
        }


        dialog.show()
    }

    private fun showWishlistItemEditDialog(item: WishlistItem) {

        allCountries = loadCountries()
        toCountries = allCountries.filter { !it.isEU() }

        customImageUri = null
        customImagePreview = null

        val dialogView = layoutInflater.inflate(
            R.layout.wishlist_item_edit,
            null
        )

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val imageWishlistEdit =
            dialogView.findViewById<ImageView>(R.id.wishlist_item_edit_URL_photo)
        val imageEditButton =
            dialogView.findViewById<ImageButton>(R.id.wishlist_item_edit_URL_photo_EditButton)

        val urlEdit =
            dialogView.findViewById<EditText>(R.id.wishlist_item_edit_URL_edit)
        val titleEdit =
            dialogView.findViewById<EditText>(R.id.wishlist_item_edit_title_edit)
        val descriptionEdit =
            dialogView.findViewById<EditText>(R.id.wishlist_item_edit_description)


        val fromCountry =
            dialogView.findViewById<TextView>(R.id.wishlist_item_edit_from_country_value)
        val fromCity =
            dialogView.findViewById<TextView>(R.id.wishlist_item_edit_from_city_value)
        val toCountry =
            dialogView.findViewById<TextView>(R.id.wishlist_item_edit_to_country_value)
        val toCity =
            dialogView.findViewById<TextView>(R.id.wishlist_item_edit_to_city_value)

        val datePick =
            dialogView.findViewById<View>(R.id.wishlist_item_edit_date_pick)
        val dateValue =
            dialogView.findViewById<TextView>(R.id.wishlist_item_edit_date_value)

        val tagEdit =
            dialogView.findViewById<EditText>(R.id.wishlist_item_edit_tags_edit)
        val tagButton =
            dialogView.findViewById<ImageButton>(R.id.wishlist_item_edit_tags_button)
        val tagsRecycler =
            dialogView.findViewById<RecyclerView>(R.id.wishlist_item_edit_tags_recyclerview)

        val saveButton =
            dialogView.findViewById<View>(R.id.wishlist_item_edit_save_button)
        val cancelButton =
            dialogView.findViewById<View>(R.id.wishlist_item_edit_cancel_button)

        imageWishlistEdit.load(item.imageURL) {
            placeholder(R.drawable.baseline_account_circle_24)
            error(R.drawable.baseline_account_circle_24)
        }

        urlEdit.setText(item.url ?: "")
        titleEdit.setText(item.title ?: "")

        fromCountry.text = item.from_country ?: getString(R.string.choose_country)
        fromCity.text = item.from_city ?: getString(R.string.choose_city)
        toCountry.text = item.to_country ?: getString(R.string.choose_country)
        toCity.text = item.to_city ?: getString(R.string.choose_city)
        descriptionEdit.setText(item.description ?: "")

        // region from
        // region country
        dialogView.findViewById<View>(
            R.id.wishlist_item_edit_from_country_pick
        ).setOnClickListener {

            val countryNames = allCountries.map { it.name }

            showPickDialog(
                title = "Choose country",
                items = countryNames
            ) { picked ->
                fromCountry.text = picked
                selectedFromCountry = allCountries.firstOrNull { it.name == picked }

                fromCity.text = getString(R.string.choose_city)
                selectedFromCity = null
            }
        }
        // endregion

        // region city
        dialogView.findViewById<View>(
            R.id.wishlist_item_edit_from_city_pick
        ).setOnClickListener {

            val country = selectedFromCountry
            if (country == null) {
                Toast.makeText(requireContext(), "First choose country", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val cityNames = country.cities.map { it.name }

            showPickDialog(
                title = "Choose city",
                items = cityNames
            ) { picked ->
                fromCity.text = picked
                selectedFromCity = country.cities.firstOrNull { it.name == picked }
            }
        }
        // endregion
        // endregion

        // region to
        // region country
        dialogView.findViewById<View>(
            R.id.wishlist_item_edit_to_country_pick
        ).setOnClickListener {

            val countryNames = toCountries.map { it.name }

            showPickDialog(
                title = "Choose destination country",
                items = countryNames
            ) { picked ->
                toCountry.text = picked
                selectedToCountry = toCountries.firstOrNull { it.name == picked }

                toCity.text = getString(R.string.choose_city)
                selectedToCity = null
            }
        }
        // endregion

        // region city
        dialogView.findViewById<View>(
            R.id.wishlist_item_edit_to_city_pick
        ).setOnClickListener {

            val country = selectedToCountry
            if (country == null) {
                Toast.makeText(requireContext(), "First choose destination country", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val cities = country.cities.filter { !it.isAnyCity() }

            val cityNames = cities.map { it.name }

            showPickDialog(
                title = "Choose destination city",
                items = cityNames
            ) { picked ->
                toCity.text = picked
                selectedToCity = country.cities.firstOrNull { it.name == picked }
            }
        }
        // endregion
        // endregion

        item.date?.toDate()?.let {
            val formatted = java.text.SimpleDateFormat(
                "dd.MM.yyyy",
                java.util.Locale.getDefault()
            ).format(it)
            dateValue.text = formatted
            selectedDate = item.date
        }

        imageEditButton.isEnabled = !item.url.isNullOrBlank()
        imageEditButton.alpha = if (item.url.isNullOrBlank()) 0.4f else 1f

        imageWishlistEdit.setOnClickListener {
            customImagePreview = imageWishlistEdit
            showImagePickerDialog()
        }

        val tagsList = (item.tags ?: emptyList()).toMutableList()

        val flexbox = FlexboxLayoutManager(requireContext()).apply {
            flexDirection = FlexDirection.ROW
            flexWrap = FlexWrap.WRAP
        }

        tagsRecycler.layoutManager = flexbox

        tagsEditAdapter = TagAdapter(tagsList) { tagToRemove ->
            val index = tagsList.indexOf(tagToRemove)
            if (index >= 0) {
                tagsList.removeAt(index)
                tagsEditAdapter.notifyItemRemoved(index)
            }
        }

        tagsRecycler.adapter = tagsEditAdapter


        tagButton.setOnClickListener {
            val text = tagEdit.text.toString().trim()
            if (text.isNotEmpty() && !tagsList.contains(text)) {
                tagsList.add(text)
                tagsEditAdapter.notifyItemInserted(tagsList.size - 1)
                tagEdit.text.clear()
            }
        }

        datePick.setOnClickListener {

            val calendar = java.util.Calendar.getInstance()
            selectedDate?.toDate()?.let { calendar.time = it }

            DatePickerDialog(
                requireContext(),
                { _, y, m, d ->
                    val c = java.util.Calendar.getInstance()
                    c.set(y, m, d, 0, 0, 0)
                    selectedDate = Timestamp(c.time)
                    dateValue.text = "%02d.%02d.%04d".format(d, m + 1, y)
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).apply {
                datePicker.minDate = System.currentTimeMillis()
            }.show()
        }

        cancelButton.setOnClickListener {
            dialog.dismiss()
            customImageUri = null
        }

        saveButton.setOnClickListener {

            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@setOnClickListener
            val docId = item.id ?: return@setOnClickListener

            val updates = mutableMapOf<String, Any?>(
                "title" to titleEdit.text.toString().trim(),
                "url" to urlEdit.text.toString().trim(),
                "description" to descriptionEdit.text.toString().trim(),
                "tags" to tagsList,
                "date" to selectedDate,
                "from_country" to fromCountry.text.toString(),
                "from_city" to fromCity.text.toString(),
                "to_country" to toCountry.text.toString(),
                "to_city" to toCity.text.toString()
            )

            val docRef = FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("wishlist")
                .document(docId)

            if (customImageUri != null) {
                uploadCustomImageToCloudinary(customImageUri!!) { imageUrl, publicId ->
                    updates["imageURL"] = imageUrl
                    updates["cloudinaru_public_id"] = publicId

                    docRef.update(updates)
                        .addOnSuccessListener {
                            loadWishlist()
                            dialog.dismiss()
                            customImageUri = null
                        }
                }
            } else {
                docRef.update(updates)
                    .addOnSuccessListener {
                        loadWishlist()
                        dialog.dismiss()
                    }
            }
        }

        dialog.show()
    }

    // region za biranje curtom slike
    fun fetchFromURL(url: String, callback: (String?, String?) -> Unit) {
        Thread {
            try {
                val doc = Jsoup.connect(url).get()
                val title = doc.select("meta[property=og:title]").attr("content")
                val image = doc.select("meta[property=og:image]").attr("content")

                callback(title, image)
            } catch (e: Exception) {
                callback(null, null)
            }
        }.start()
    }

    private var cameraImageUri: Uri? = null

    private val imagePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                customImageUri = result.data?.data
                customImageUri?.let {
                    customImagePreview?.setImageURI(it)
                }
            }
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                customImageUri = cameraImageUri
                customImageUri?.let {
                    customImagePreview?.setImageURI(it)
                }
            }
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) openCamera()
            else Toast.makeText(requireContext(), "Camera permission required", Toast.LENGTH_SHORT).show()
        }

    private fun showImagePickerDialog() {
        val options = arrayOf("Choose from Gallery", "Take a Photo")

        AlertDialog.Builder(requireContext())
            .setTitle("Select image")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openGallery()
                    1 -> checkCameraPermissionAndOpen()
                }
            }
            .show()
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }

    private fun checkCameraPermissionAndOpen() {
        val granted = requireContext().checkSelfPermission(
            android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (granted) openCamera()
        else cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    private fun openCamera() {
        val imageFile = File.createTempFile(
            "wishlist_${System.currentTimeMillis()}",
            ".jpg",
            requireContext().cacheDir
        )

        cameraImageUri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            imageFile
        )

        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, cameraImageUri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }

        cameraLauncher.launch(intent)
    }

    private fun uploadCustomImageToCloudinary(
        imageUri: Uri,
        onSuccess: (imageUrl: String, publicId: String) -> Unit
    ) {
        val cloudName = "dcyqavlug"
        val uploadPreset = "wishlist_unsigned"

        val inputStream = requireContext().contentResolver.openInputStream(imageUri) ?: return
        val bytes = inputStream.readBytes()
        inputStream.close()

        val requestBody = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "wishlist_${System.currentTimeMillis()}.jpg",
                okhttp3.RequestBody.create("image/*".toMediaTypeOrNull(), bytes)
            )
            .addFormDataPart("upload_preset", uploadPreset)
            .build()

        val request = okhttp3.Request.Builder()
            .url("https://api.cloudinary.com/v1_1/$cloudName/image/upload")
            .post(requestBody)
            .build()

        okhttp3.OkHttpClient().newCall(request).enqueue(object : okhttp3.Callback {

            override fun onFailure(call: okhttp3.Call, e: java.io.IOException) {
                requireActivity().runOnUiThread {
                    Toast.makeText(
                        requireContext(),
                        "Image upload failed, saving without image",
                        Toast.LENGTH_SHORT
                    ).show()
                    isSavingWishlist = false

                    onSuccess("", "")
                }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                val json = JSONObject(response.body!!.string())

                val imageUrl = json.getString("secure_url")
                val publicId = json.getString("public_id")

                requireActivity().runOnUiThread {
                    onSuccess(imageUrl, publicId)
                }
            }
        })
    }

    // endregion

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

    // region firebase wishlist i dodatak
    private fun createWishlistItem(
        isCustom: Boolean,
        // url
        url: String?,
        previewTitle: String?,
        previewImageUrl: String?,
        // custom
        customTitle: String?,
        customDescription: String?,
        customImageUrl: String?,
        customImagePublicId: String?,
        // zajednicko
        selectedDate: Timestamp?,
        tags: List<String>,
        fromCountry: String?,
        fromCity: String?,
        fromLocation: GeoPoint?,
        toCountry: String?,
        toCity: String?,
        toLocation: GeoPoint?,
        onSuccess: () -> Unit
    ) {

        val uid = FirebaseAuth.getInstance().currentUser!!.uid

        // new item
        val item = if (isCustom) {

            // provera
            if (customTitle.isNullOrBlank() || customDescription.isNullOrBlank()) {
                Toast.makeText(
                    requireContext(),
                    "Title and description are required",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            WishlistItem(
                url = "",
                date = selectedDate ?: null,
                title = customTitle,
                description = customDescription,
                imageURL = customImageUrl ?: "",
                cloudinaru_public_id = customImagePublicId ?: "",
                tags = tags,

                from_country = fromCountry ?: "",
                from_city = fromCity ?: "",
                location_from = fromLocation,

                to_country = toCountry ?: "",
                to_city = toCity ?: "",
                location_to = toLocation
            )

        } else {

            if (url.isNullOrBlank()) {
                Toast.makeText(
                    requireContext(),
                    "URL is required",
                    Toast.LENGTH_SHORT
                ).show()
                return
            }

            WishlistItem(
                url = url,
                date = selectedDate ?: null,
                title = previewTitle ?: "",
                description = "",
                imageURL = previewImageUrl ?: "",
                tags = tags,

                from_country = fromCountry ?: "",
                from_city = fromCity ?: "",
                location_from = fromLocation,

                to_country = toCountry ?: "",
                to_city = toCity ?: "",
                location_to = toLocation
            )
        }

        // users
        val wishlistRefUser = FirebaseFirestore.getInstance()
            .collection("users")
            .document(uid)
            .collection("wishlist")

        wishlistRefUser
            .add(item)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Wishlist item added", Toast.LENGTH_SHORT).show()
                loadWishlist()
                isSavingWishlist = false
                onSuccess()
            }
            .addOnFailureListener { e ->
                isSavingWishlist = false
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_LONG).show()
            }

    }

    fun fetchPreviewFromUrl(
        url: String,
        onResult: (title: String?, imageUrl: String?) -> Unit
    ) {
        Thread {
            try {
                val doc = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0")
                    .referrer("https://www.google.com")
                    .timeout(10_000)
                    .get()

                val title =
                    doc.select("meta[property=og:title]").attr("content")
                        .ifBlank { doc.title() }

                val image =
                    doc.select("meta[property=og:image]").attr("content")
                        .ifBlank { null }

                Handler(Looper.getMainLooper()).post {
                    onResult(title, image)
                }

            } catch (e: Exception) {
                Handler(Looper.getMainLooper()).post {
                    onResult(null, null)
                }
            }
        }.start()
    }
    // endregion
    // endregion

    private fun resetCustomState() {
        isCustomMode = false
        customTitle = null
        customDescription = null
        customImageUrl = null
        customImageUri = null
        customImagePublicId = null
        customImagePreview = null
    }

    private fun resetWishlistFormState() {
        selectedDate = null

        selectedFromCountry = null
        selectedFromCity = null
        selectedToCountry = null
        selectedToCity = null

        resetCustomState()
    }

    private fun resetAllTabs() {
        binding.profileTabListLayout.visibility = View.GONE

        // FRIENDS
        binding.profilePendingFriendListLayoutAll.visibility = View.GONE
        binding.profilePendingFriendListLayout.visibility = View.GONE
        binding.profilePendingFriendListUnderline.visibility = View.GONE
        binding.profilePendingFriendList.text =
            getString(R.string.pending_friend_request)

        // JOBS
        binding.profilePendingJobRequestLayoutAll.visibility = View.GONE
        binding.profilePendingJobRequestListLayout.visibility = View.GONE
        binding.profilePendingJobRequestUnderline.visibility = View.GONE
        binding.profilePendingJobRequest.text =
            getString(R.string.pending_job_request)

        // PACKAGE REQUEST
        binding.profilePendingPackageRequestLayoutAll.visibility = View.GONE
        binding.profilePendingPackageRequestListLayout.visibility = View.GONE
        binding.profilePendingPackageRequestUnderline.visibility = View.GONE
        binding.profilePendingPackageRequest.text =
            getString(R.string.pending_package_request)

        // PACKAGE
        binding.packageListTextview.visibility = View.GONE
        binding.packageListLayoutAll.visibility = View.GONE
        binding.profilePackageListRecyclerview.visibility = View.GONE
        binding.profilePackageUnderline.visibility = View.GONE
        binding.packageListTextview.text = getString(R.string.package_list)

        // WISHLIST
        binding.profileAddWishlistItemCard.visibility = View.GONE
        binding.profileAddWishlistItemUnderline.visibility = View.GONE

        deactivateTab(binding.profileFriends)
        deactivateTab(binding.profileWishlist)
        deactivateTab(binding.profileJobs)

        pendingFriendsVisibility = false
        pendingJobsVisibility = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        jobRequestsListener?.remove()
        packageRequestsListener?.remove()
        jobsListener?.remove()
        packagesListener?.remove()
        _binding = null
        super.onDestroyView()
        friendsListener?.remove()
        friendRequestListener?.remove()
        _binding = null
    }

    private fun activateTab(tab: TextView) {
        tab.setBackgroundResource(R.color.plava_sa_ikonice)
        tab.setTextColor(resources.getColor(R.color.background_blue))
    }

    private fun deactivateTab(tab: TextView) {
        tab.setBackgroundResource(R.color.plava_sa_ikonice)
        tab.setTextColor(resources.getColor(R.color.background_blue))
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment ProfileFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            ProfileFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}