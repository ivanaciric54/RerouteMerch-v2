package elfak.diplomski.reroutemerch

import android.app.AlertDialog
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import elfak.diplomski.reroutemerch.databinding.FragmentEditProfileBinding
import coil.load
import com.google.firebase.firestore.GeoPoint
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import org.json.JSONObject
import com.google.firebase.auth.EmailAuthProvider


// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

private var _binding: FragmentEditProfileBinding? = null
private val binding get() = _binding!!

private lateinit var auth: FirebaseAuth
private lateinit var db: FirebaseFirestore

private var Avatar: ImageView? = null
private var AvatarURL: String? = null
private var AvatarURI: Uri? = null
private var Name: String? = null
private var Surname: String? = null
private var Email: String? = null
private var Country: String? = null
private var City: String? = null
private var Location: GeoPoint = GeoPoint(0.0, 0.0)
private var Password: String? = null
private var pendingEmailChange: String? = null
private var pendingPasswordChange: String? = null


/**
 * A simple [Fragment] subclass.
 * Use the [EditProfileFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class EditProfileFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null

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

        _binding = FragmentEditProfileBinding.inflate(inflater, container, false)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        loadData()

        binding.wishlistItemEditFromCountryValueLayout.setOnClickListener {
            showCountryPicker()
        }

        binding.wishlistItemEditFromCityValueLayout.setOnClickListener {
            showCityPicker()
        }

        binding.wishlistItemEditURLPhoto.setOnClickListener {
            editAvatar()
        }

        binding.profileEditCancelButton.root.setOnClickListener {
            findNavController().navigateUp()
        }

        binding.profileEditSaveButton.root.setOnClickListener {
            saveChangesEditProfile()
        }

        // Inflate the layout for this fragment
        return binding.root
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment EditProfileFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            EditProfileFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }

    private fun loadData() {
        val uid = auth.currentUser?.uid ?: return

        loadAvatar()

        db.collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { document ->

                val name = document.getString("name")
                val surname = document.getString("surname")
                val email = document.getString("email")
                val country = document.getString("country")
                val city = document.getString("city")

                if (!name.isNullOrEmpty()) {
                    binding.profileEditNameEdit.setText(name)
                }

                if (!surname.isNullOrEmpty()) {
                    binding.profileEditSurnameEdit.setText(surname)
                }

                if (!email.isNullOrEmpty()) {
                    binding.profileEditEmailEdit.setText(email)
                }

                if (!country.isNullOrEmpty()) {
                    binding.wishlistItemEditFromCountryValue.text = country
                }

                if (!city.isNullOrEmpty()) {
                    binding.wishlistItemEditFromCityValue.text = city
                }
            }
    }

    private fun loadAvatar() {
    val uid = auth.currentUser?.uid ?: return

    db.collection("users").document(uid).get().addOnSuccessListener { document ->

            val imageUrl = document.getString("profileImageUrl")

            if (!imageUrl.isNullOrEmpty()) {
                binding.wishlistItemEditURLPhoto.load(imageUrl) {
                    crossfade(true)
                    transformations(coil.transform.CircleCropTransformation())
                }
            }
        }
}

    // region Slika

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                openCameraInternal()
            } else {
                Toast.makeText(
                    requireContext(),
                    "Camera permission denied",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }


    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            if (success && AvatarURI != null) {
                binding.wishlistItemEditURLPhoto.setImageURI(AvatarURI)
            }
        }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            uri?.let {
                binding.wishlistItemEditURLPhoto.setImageURI(it)
            }
        }

    private fun openCamera() {
        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            openCameraInternal()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun openCameraInternal() {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.TITLE, "avatar")
            put(MediaStore.Images.Media.DESCRIPTION, "Camera image")
        }

        AvatarURI = requireContext().contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues
        )

        cameraLauncher.launch(AvatarURI)
    }

    private val imagePickerLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                AvatarURI = result.data?.data
                binding.wishlistItemEditURLPhoto.setImageURI(AvatarURI)
            }
        }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        imagePickerLauncher.launch(intent)
    }

    private fun editAvatar() {
        val options = arrayOf("Camera", "Gallery")

        AlertDialog.Builder(requireContext()).setTitle("Choose image").setItems(options)
        { _, which ->
                when (which) {
                    0 -> openCamera()
                    1 -> openGallery()
                }
        }.show()
    }

    // endregion

    private fun loadCountriesJson(): String {
        return try {
            requireContext().assets.open("countries.json").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Toast.makeText(requireContext(), "countries.json missing", Toast.LENGTH_SHORT).show()
            ""
        }
    }

    private fun showCountryPicker() {
        val json = loadCountriesJson()
        val jsonArray = org.json.JSONArray(json)

        val countries = mutableListOf<String>()

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            countries.add(obj.getString("name"))
        }

        android.app.AlertDialog.Builder(requireContext()).setTitle("Choose country").setItems(countries.toTypedArray()) { _, index ->
                val selectedCountry = countries[index]

                binding.wishlistItemEditFromCountryValue.text = selectedCountry
                binding.wishlistItemEditFromCityValue.text =
                    getString(R.string.choose_city)
            }.show()
    }

    private fun showCityPicker() {
        val selectedCountry =
            binding.wishlistItemEditFromCountryValue.text.toString()

        if (selectedCountry == getString(R.string.choose_country)) {
            Toast.makeText(
                requireContext(),
                "Select country first",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val json = loadCountriesJson()
        val jsonArray = org.json.JSONArray(json)

        for (i in 0 until jsonArray.length()) {
            val countryObj = jsonArray.getJSONObject(i)

            if (countryObj.getString("name") == selectedCountry) {

                val citiesArray = countryObj.getJSONArray("cities")
                val cities = mutableListOf<String>()

                for (j in 0 until citiesArray.length()) {
                    val cityObj = citiesArray.getJSONObject(j)
                    cities.add(cityObj.getString("name"))
                }

                android.app.AlertDialog.Builder(requireContext()).setTitle("Choose city").setItems(cities.toTypedArray()) { _, index ->
                        binding.wishlistItemEditFromCityValue.text = cities[index]
                    }.show()

                break
            }
        }
    }

    private fun saveChangesEditProfile() {

        val user = auth.currentUser ?: return
        val uid = user.uid

        val newName = binding.profileEditNameEdit.text.toString().trim()
        val newSurname = binding.profileEditSurnameEdit.text.toString().trim()
        val newEmail = binding.profileEditEmailEdit.text.toString().trim()
        val newPassword = binding.profileEditPasswordEdit.text.toString().trim()
        val newCountry = binding.wishlistItemEditFromCountryValue.text.toString()
        val newCity = binding.wishlistItemEditFromCityValue.text.toString()

        val updates = hashMapOf<String, Any>()

        if (newName.isNotEmpty()) {
            updates["name"] = newName
        }

        if (newSurname.isNotEmpty()) {
            updates["surname"] = newSurname
        }

        if (newCountry != getString(R.string.choose_country)) {
            updates["country"] = newCountry
        }

        if (newCity != getString(R.string.choose_city)) {
            updates["city"] = newCity
        }

        // location json
        if (
            newCountry != getString(R.string.choose_country) &&
            newCity != getString(R.string.choose_city)
        ) {
            val geo = getLocationForCity(newCountry, newCity)
            if (geo != null) {
                updates["location"] = geo
            }
        }

        val emailChanged = newEmail.isNotEmpty() && newEmail != user.email
        val passwordChanged = newPassword.isNotEmpty()

        if (emailChanged || passwordChanged) {

            pendingEmailChange = if (emailChanged) newEmail else null
            pendingPasswordChange = if (passwordChanged) newPassword else null

            showReauthentificationDialog(
                onSuccess = {
                    performSensitiveUpdates(uid, updates)
                }
            )
            return
        }

        continueProfileUpdate(uid, updates)
    }

    private fun continueProfileUpdate(
        uid: String,
        updates: HashMap<String, Any>
    ) {
        // avatar
        if (AvatarURI != null) {
            uploadProfileImageToCloudinary(
                imageUri = AvatarURI!!,
                onSuccess = { imageUrl, publicId ->
                    updates["profileImageUrl"] = imageUrl
                    updates["cloudinary_public_id"] = publicId

                    updateFirestoreAndAuth(uid, updates)
                },
                onError = {
                    Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show()
                }
            )
        } else {
            updateFirestoreAndAuth(uid, updates)
        }
    }


    private fun getLocationForCity(
        countryName: String,
        cityName: String
    ): GeoPoint? {

        val json = loadCountriesJson()
        if (json.isEmpty()) return null

        val jsonArray = org.json.JSONArray(json)

        for (i in 0 until jsonArray.length()) {
            val countryObj = jsonArray.getJSONObject(i)

            if (countryObj.getString("name") == countryName) {
                val citiesArray = countryObj.getJSONArray("cities")

                for (j in 0 until citiesArray.length()) {
                    val cityObj = citiesArray.getJSONObject(j)

                    if (cityObj.getString("name") == cityName) {
                        val lat = cityObj.getDouble("lat")
                        val lng = cityObj.getDouble("lng")
                        return GeoPoint(lat, lng)
                    }
                }
            }
        }

        return null
    }


    private fun updateFirestoreAndAuth(
        uid: String,
        updates: Map<String, Any>
    ) {
        val usersRef = db.collection("users").document(uid)
        val publicUsersRef = db.collection("publicUsers").document(uid)

        usersRef.update(updates)
            .continueWithTask { publicUsersRef.update(updates) }
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Profile updated", Toast.LENGTH_SHORT).show()
                findNavController().navigateUp()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
            }
    }

    private fun showReauthentificationDialog(onSuccess: () -> Unit) {

        val dialogView = layoutInflater.inflate(
            R.layout.enter_password_dialog,
            null
        )

        val passwordEdit =
            dialogView.findViewById<EditText>(R.id.enter_password_dialog_password)

        val confirmBtn =
            dialogView.findViewById<ImageView>(R.id.enter_password_confirm)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(
            ColorDrawable(Color.TRANSPARENT)
        )

        confirmBtn.setOnClickListener {
            val password = passwordEdit.text.toString()

            if (password.isBlank()) {
                Toast.makeText(requireContext(), "Enter password", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            reauthenticateUser(password,
                onSuccess = {
                    dialog.dismiss()
                    onSuccess()
                }
            )
        }

        dialog.show()
    }

    private fun reauthenticateUser(
        password: String,
        onSuccess: () -> Unit
    ) {
        val user = auth.currentUser ?: return
        val email = user.email ?: return

        val credential =
            com.google.firebase.auth.EmailAuthProvider
                .getCredential(email, password)

        user.reauthenticate(credential)
            .addOnSuccessListener {
                onSuccess()
            }
            .addOnFailureListener {
                Toast.makeText(
                    requireContext(),
                    "Wrong password",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun performSensitiveUpdates(
        uid: String,
        updates: Map<String, Any>
    ) {
        val user = auth.currentUser ?: return

        val tasks = mutableListOf<com.google.android.gms.tasks.Task<*>>()

        pendingEmailChange?.let { email ->
            tasks += user.updateEmail(email)
        }

        pendingPasswordChange?.let { password ->
            tasks += user.updatePassword(password)
        }

        com.google.android.gms.tasks.Tasks.whenAllComplete(tasks)
            .addOnSuccessListener {
                updateFirestoreAndAuth(uid, updates)
            }.addOnFailureListener {
                Toast.makeText(requireContext(), it.message, Toast.LENGTH_LONG).show()
            }
    }


    // region cloudinary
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
            .addFormDataPart("upload_preset", uploadPreset).build()

        val request = okhttp3.Request.Builder().url("https://api.cloudinary.com/v1_1/$cloudName/image/upload").post(requestBody).build()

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

}

