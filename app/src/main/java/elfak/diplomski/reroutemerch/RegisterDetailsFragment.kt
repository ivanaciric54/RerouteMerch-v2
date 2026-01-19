package elfak.diplomski.reroutemerch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import elfak.diplomski.reroutemerch.Models.*
import elfak.diplomski.reroutemerch.databinding.FragmentRegisterDetailsBinding
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import org.json.JSONObject
import org.json.JSONArray
import java.io.File
import android.content.Context
import okhttp3.RequestBody.Companion.toRequestBody
import androidx.annotation.RequiresPermission


class RegisterDetailsFragment : Fragment() {

    private var _binding: FragmentRegisterDetailsBinding? = null
    private val binding get() = _binding!!

    private lateinit var firestore: FirebaseFirestore

    private var selectedImageUri: Uri? = null
    private var cameraImageUri: Uri? = null
    val uid = arguments?.getString("uid") ?: ""

    private lateinit var countries: List<Country>
    private var selectedCountry: Country? = null
    private var selectedCity: City? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRegisterDetailsBinding.inflate(inflater, container, false)
        firestore = FirebaseFirestore.getInstance()
        countries = loadCountries()

        binding.editCountry.setOnClickListener {

            val filteredCountries = countries.filter { !it.isEU() }

            val names = filteredCountries.map { it.name }.toTypedArray()

            AlertDialog.Builder(requireContext())
                .setTitle("Choose country")
                .setItems(names) { _, index ->
                    selectedCountry = filteredCountries[index]
                    binding.editCountyText.text = selectedCountry!!.name

                    selectedCity = null
                    binding.editCityText.text = getString(R.string.choose_city)
                }.show()
        }

        binding.editCity.setOnClickListener {
            val country = selectedCountry ?: run {
                Toast.makeText(requireContext(), "Select country first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val cities = country.cities
                .filter { !it.isAnyCity() }

            showPickDialog(
                title = "Choose city",
                items = cities.map { it.name }
            ) { picked ->
                val cityObj = cities.first { it.name == picked }
                selectedCity = cityObj
                binding.editCityText.text = cityObj.name
            }
        }

        binding.dodajAvatar.setOnClickListener { showImagePickerDialog() }

        binding.btnRegisterDetails.setOnClickListener {
            if (validateInputs()) {
                continueRegistration()
            }
        }

        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    // region Slike

    private fun showImagePickerDialog() {
        val options = arrayOf("Choose from Gallery", "Take a Photo")

        AlertDialog.Builder(requireContext())
            .setTitle("Select Option")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openGallery()
                    1 -> checkCameraPermissionAndOpen()
                }
            }
            .show()
    }

    private fun openCamera() {
        val imageFile = File.createTempFile(
            "camera_${System.currentTimeMillis()}",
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

    private fun checkCameraPermissionAndOpen() {
        val granted = requireContext().checkSelfPermission(
            android.Manifest.permission.CAMERA
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (granted) {
            openCamera()
        } else {
            cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
        }
    }

    private val imagePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                selectedImageUri = result.data?.data
                binding.Avatar.setImageURI(selectedImageUri)
            }
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                openCamera()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Camera permission is required to take a photo",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                selectedImageUri = cameraImageUri
                binding.Avatar.setImageURI(cameraImageUri)
            }
        }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }


    // region Cloudinary

    private fun uploadProfileImageToCloudinary(
        imageUri: Uri,
        onSuccess: (String, String) -> Unit,
        onError: (String) -> Unit
    ) {
        val cloudName = "dcyqavlug"
        val uploadPreset = "avatar_unsigned"

        val inputStream = requireContext().contentResolver.openInputStream(imageUri)
            ?: run {
                onError("Cannot open image")
                return
            }

        val bytes = inputStream.readBytes()
        inputStream.close()

        val filename = "avatar_${FirebaseAuth.getInstance().uid}.jpg"

        val requestBody = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart(
                "file",
                filename,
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
                    onError(e.message ?: "Upload failed")
                }
            }

            override fun onResponse(call: okhttp3.Call, response: okhttp3.Response) {
                if (!response.isSuccessful) {
                    requireActivity().runOnUiThread { onError("Upload error") }
                    return
                }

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
    // endregion

    // region Lokacija

    private fun continueRegistration() {

        if (selectedCity?.isAnyCity() == true) {
            Toast.makeText(requireContext(), "Please choose a specific city", Toast.LENGTH_SHORT).show()
            return
        }

        val email = requireArguments().getString("email") ?: ""
        val password = requireArguments().getString("password") ?: ""

        val name = binding.editName.text.toString().trim()
        val surname = binding.editSurname.text.toString().trim()

        val countryName = selectedCountry?.name ?: ""
        val cityName = selectedCity?.name ?: ""

        val geoPoint = GeoPoint(
            selectedCity!!.lat!!,
            selectedCity!!.lng!!
        )

        FirebaseAuth.getInstance()
            .createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->

                val uid = result.user?.uid ?: return@addOnSuccessListener

                if (selectedImageUri == null) {
                    saveUserToFirestore(
                        uid,
                        email,
                        name,
                        surname,
                        countryName,
                        cityName,
                        "",
                        "",
                        geoPoint
                    )
                } else {
                    uploadProfileImageToCloudinary(
                        selectedImageUri!!,
                        onSuccess = { imageUrl, publicId ->
                            saveUserToFirestore(
                                uid,
                                email,
                                name,
                                surname,
                                countryName,
                                cityName,
                                imageUrl,
                                publicId,
                                geoPoint
                            )
                        },
                        onError = { msg ->
                            deleteCurrentAuthUserSafely()
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(requireContext(), "Registration failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // endregion

    // region firestore
    private fun saveUserToFirestore(
        uid: String,
        email: String,
        name: String,
        surname: String,
        country: String,
        city: String,
        imageUrl: String,
        publicId: String,
        location: GeoPoint
    ) {
        val user = User(
            uid = uid,
            email = email,
            name = name,
            surname = surname,
            country = country,
            city = city,
            profileImageUrl = imageUrl,
            cloudinary_public_id = publicId,
            role = "user",
            rating = Rating(),
            //friends = emptyList(),
            friendrequests = FriendRequests(),
            galleryImageUrls = emptyList(),
            //wishlist = emptyList(),
            //packages = "",
            //packageRequests = "",
            //jobs = emptyList(),
            //jobRequests = emptyList(),
            location = location
        )

        val publicUser = PublicUser(
            uid = uid,
            name = name,
            surname = surname,
            country = country,
            city = city,
            rating = Rating(),
            //friends = emptyList(),
            profileImageUrl = imageUrl,
            galleryImageUrls = emptyList(),
            //wishlist = emptyList(),
            location = location
        )

        firestore.collection("users").document(uid).set(user)
        firestore.collection("publicUsers").document(uid).set(publicUser)
            .addOnSuccessListener {
                findNavController()
                    .navigate(R.id.action_registerDetailsFragment_to_homeFragment)
            }
            .addOnFailureListener { e ->
                deleteCurrentAuthUserSafely()
                Toast.makeText(requireContext(), e.message, Toast.LENGTH_SHORT).show()
            }

    }

    private fun deleteCurrentAuthUserSafely() {
        FirebaseAuth.getInstance().currentUser?.delete()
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

    // region dodatno
    private fun validateInputs(): Boolean {
        val nameOk = !binding.editName.text.isNullOrBlank()
        val surnameOk = !binding.editSurname.text.isNullOrBlank()
        val countryOk = selectedCountry != null
        val cityOk = selectedCity != null

        if (!nameOk || !surnameOk || !countryOk || !cityOk) {
            Toast.makeText(requireContext(), "All fields are required", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    // endregion
}
