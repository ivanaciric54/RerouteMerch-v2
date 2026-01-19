package elfak.diplomski.reroutemerch

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Process.myUid
import android.provider.MediaStore
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import elfak.diplomski.reroutemerch.Adapters.ChatMessageAdapter
import elfak.diplomski.reroutemerch.Adapters.FriendRequestAdapter
import elfak.diplomski.reroutemerch.databinding.FragmentMessagesBinding
import elfak.diplomski.reroutemerch.Models.Message
import  android.util.Log
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.RecyclerView
import coil.load
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import org.json.JSONObject
import java.io.File
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.firebase.Timestamp
import elfak.diplomski.reroutemerch.Models.ChatItem
import elfak.diplomski.reroutemerch.Models.ImageStatus
import java.io.IOException
import java.util.UUID


// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [MessagesFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class MessagesFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null
    private var _binding: FragmentMessagesBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: FirebaseFirestore
    private var otherUserId: String? = null
    private lateinit var adapter: ChatMessageAdapter
    private lateinit var myUid: String
    private var adapterItems: List<ChatItem> = emptyList()
    private var cameraImageUri: Uri? = null
    private val selectedImageUris = mutableListOf<Uri>()
    private var currentChatId: String? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            param1 = it.getString(ARG_PARAM1)
            param2 = it.getString(ARG_PARAM2)
        }

        myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        otherUserId = arguments?.getString("otherUserId")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {

        _binding = FragmentMessagesBinding.inflate(inflater, container, false)
        db = FirebaseFirestore.getInstance()

        val myUid = FirebaseAuth.getInstance().currentUser!!.uid
        val otherUid = otherUserId ?: return binding.root


        db.collection("publicUsers").document(otherUid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) return@addSnapshotListener
                val name = snapshot.getString("name") ?: "Unknown"
                val surname = snapshot.getString("surname") ?: ""
                val imageUrl = snapshot.getString("profileImageUrl")

                binding.chatMessagesAvatar.load(imageUrl){
                    placeholder(R.drawable.baseline_account_circle_24)
                    error(R.drawable.baseline_account_circle_24)
                    crossfade(true)
                }
                binding.chatMessagesName.text = "$name $surname"
            }

        adapter = ChatMessageAdapter(
            emptyList(),
            myUid
        ) { imageItem ->
            retryImageUpload(imageItem)
        }

        binding.chatMessagesRecyclerView.adapter = adapter

        binding.chatMessagesRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        binding.chatMessagesRecyclerView.adapter = adapter

        findChatId(myUid, otherUid) { chatId ->
            if (chatId != null) {
                Log.d("CHAT_CHECK", "Postojeci chat pronadjen = $chatId")
                currentChatId = chatId
                listenForMessages(chatId)
            } else {
                Log.d("CHAT_CHECK", "Chat ne postoji jos")
            }
        }

        // slanje poruke

        binding.chatMessagesSend.setOnClickListener {


            val text = binding.chatMessagesInput.text.toString().trim()

            if (text.isEmpty() && selectedImageUris.isEmpty()) {
                return@setOnClickListener
            }

            findChatId(myUid, otherUid) { chatId ->

                if (chatId == null) {
                    createNewChat(myUid, otherUid) { newChatId ->
                        currentChatId = newChatId
                        uploadImagesThenSend(newChatId, text)

                        binding.chatMessagesInput.setText("")
                    }
                } else {
                    uploadImagesThenSend(chatId, text)
                    binding.chatMessagesInput.setText("")
                }
            }
        }

        // more menu
        binding.messagesMoreButton.setOnClickListener { view ->
            val popup = PopupMenu(requireContext(), view)

            popup.menuInflater.inflate(R.menu.messages_more_menu, popup.menu)

            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {

                    R.id.action_view_profile -> {
                        val other_bundle = Bundle().apply {
                            putString("otherUserId", otherUid)
                        }
                        findNavController().navigate(R.id.action_messagesFragment_to_otherProfileFragment, other_bundle)
                        true
                    }


                    R.id.action_messages_delete -> {
                        findChatId(myUid, otherUid) { chatId ->

                            if (chatId != null) {
                                deleteWholeChat(chatId) {
                                    findNavController().popBackStack()
                                }
                            } else {
                                Log.d("delete test", "Chat ID = null nema ga u Firestore")
                            }
                        }
                        true
                    }


                    else -> false
                }
            }

            popup.show()
        }

        // kamera
        binding.chatMessagesCamera.setOnClickListener {
            checkCameraPermissionAndOpen()
        }

        // galerija
        binding.chatMessagesGallery.setOnClickListener{
            imagePickerLauncher.launch(
                PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        }

        return binding.root
    }


    private fun findChatId(myUid: String, otherUid: String, callback: (String?) -> Unit) {
        db.collection("chats")
            .whereEqualTo("user1", myUid)
            .whereEqualTo("user2", otherUid)
            .get()
            .addOnSuccessListener { result ->
                if (!result.isEmpty) {
                    callback(result.documents.first().id)
                } else {
                    // obrnut redosled usera
                    db.collection("chats")
                        .whereEqualTo("user1", otherUid)
                        .whereEqualTo("user2", myUid)
                        .get()
                        .addOnSuccessListener { result2 ->
                            if (!result2.isEmpty) {
                                callback(result2.documents.first().id)
                            } else callback(null)
                        }
                }
            }
    }

    private fun createNewChat(myUid: String, otherUid: String, callback: (String) -> Unit) {
        val ref = db.collection("chats").document()

        val chatData = mapOf(
            "user1" to myUid,
            "user2" to otherUid
        )

        ref.set(chatData)
            .addOnSuccessListener { callback(ref.id) }
    }

    private fun markMessagesAsSeen(chatId: String) {
        val myUid = FirebaseAuth.getInstance().currentUser!!.uid

        db.collection("chats").document(chatId)
            .collection("messages")
            .whereEqualTo("seen", false)
            .get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()

                for (doc in snapshot.documents) {
                    if (doc.getString("senderId") != myUid) {
                        batch.update(doc.reference, "seen", true)
                    }
                }
                batch.commit().addOnSuccessListener {
                    (requireActivity() as? MainActivity)?.setChatBadge(false)
                }
            }
    }

    private fun listenForMessages(chatId: String) {

        Log.d("MSG_LISTEN", "Listening for chatId=$chatId")

        db.collection("chats")
            .document(chatId)
            .collection("messages")
            .orderBy("timestamp")
            .addSnapshotListener { snapshot, error ->


                if (error != null) {
                    return@addSnapshotListener
                }

                if (snapshot == null) {
                    return@addSnapshotListener
                }

                val chatItems = mutableListOf<ChatItem>()

                for (doc in snapshot.documents) {

                    val senderId = doc.getString("senderId") ?: ""
                    val text = doc.getString("text") ?: ""
                    val imageUrl = doc.getString("imageUrl")
                    val timestamp = doc.getTimestamp("timestamp")

                    if (timestamp == null) {
                        Log.e(
                            "msg listen",
                            "message no timestamp. docId=${doc.id}, data=${doc.data}"
                        )
                        continue
                    }

                    val clientId = doc.getString("clientId")

                    if (text.isNotBlank()) {
                        chatItems.add(
                            ChatItem.Text(
                                Message(
                                    senderId = senderId,
                                    timestamp = timestamp,
                                    text = text,
                                    imageUrl = null,
                                    seen = doc.getBoolean("seen") ?: false
                                )
                            )
                        )
                    }

                    if (imageUrl != null) {

                        val existingIndex = chatItems.indexOfFirst {
                            it is ChatItem.Image && it.id == clientId
                        }

                        val imageItem = ChatItem.Image(
                            id = clientId ?: UUID.randomUUID().toString(),
                            imageUrl = imageUrl,
                            localUri = null,
                            senderId = senderId,
                            status = ImageStatus.SENT
                        )

                        if (existingIndex != -1) {
                            chatItems[existingIndex] = imageItem
                        } else {
                            chatItems.add(imageItem)
                        }
                    }
                }

                adapterItems = chatItems
                adapter.submitItems(chatItems)

                if (chatItems.isNotEmpty()) {
                    binding.chatMessagesRecyclerView.scrollToPosition(chatItems.size - 1)
                }
            }
    }

    private fun deleteWholeChat(chatId: String, onDone: () -> Unit) {

        val chatRef = db.collection("chats").document(chatId)
        val messagesRef = chatRef.collection("messages")

        messagesRef.get()
            .addOnSuccessListener { snapshot ->
                val batch = db.batch()

                for (doc in snapshot.documents) {
                    batch.delete(messagesRef.document(doc.id))
                }

                // obrisi chat dokument
                batch.delete(chatRef)

                batch.commit()
                    .addOnSuccessListener {
                        onDone()
                    }
                    .addOnFailureListener {
                        onDone() // da ne pikne app
                    }
            }
            .addOnFailureListener {
                onDone()
            }
    }

    override fun onResume() {
        super.onResume()

        val otherUid = otherUserId ?: return
        val myUid = FirebaseAuth.getInstance().currentUser?.uid ?: return

        findChatId(myUid, otherUid) { chatId ->
            if (chatId != null) {
                markMessagesAsSeen(chatId)
            }
        }
    }

    // region Slike

    // region kamera
    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) openCamera()
            else Toast.makeText(requireContext(), "Camera permission required", Toast.LENGTH_SHORT).show()
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                cameraImageUri?.let {
                    selectedImageUris.add(it)
                    updateImagePreview()
                }
            }
        }

    private fun openCamera() {
        val imageFile = File.createTempFile(
            "chat_${System.currentTimeMillis()}",
            ".jpg", requireContext().cacheDir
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
        if (requireContext().checkSelfPermission(android.Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED
        ) openCamera()
        else cameraPermissionLauncher.launch(android.Manifest.permission.CAMERA)
    }

    // endregion

    // region galerija

    private fun updateImagePreview() {
        if (selectedImageUris.isEmpty()) {
            binding.chatImagePreviewContainer.visibility = View.GONE
            return
        }

        binding.chatImagePreviewContainer.visibility = View.VISIBLE
        binding.chatImagePreview.setImageURI(selectedImageUris.first())

        val extraCount = selectedImageUris.size - 1
        if (extraCount > 0) {
            binding.chatImageCount.text = "+$extraCount"
            binding.chatImageCount.visibility = View.VISIBLE
        } else {
            binding.chatImageCount.visibility = View.GONE
        }
    }

    private val imagePickerLauncher =
        registerForActivityResult(
            ActivityResultContracts.PickMultipleVisualMedia(5)
        ) { uris ->
            selectedImageUris.clear()
            selectedImageUris.addAll(uris)
            updateImagePreview()
        }

    // endregion

    // region Cloudinary

    private fun uploadChatImageToCloudinary(
        imageUri: Uri,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {

        val cloudName = "dcyqavlug"
        val uploadPreset = "chat_unsigned"

        val inputStream = requireContext().contentResolver.openInputStream(imageUri)
            ?: run {
                onError("Cannot open image")
                return
            }

        val bytes = inputStream.readBytes()
        inputStream.close()

        val filename = "chat_${System.currentTimeMillis()}.jpg"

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
            override fun onFailure(call: okhttp3.Call, e: IOException) {
                Log.e("UPLOAD_FAIL", "Upload failed", e)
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

                requireActivity().runOnUiThread {
                    onSuccess(imageUrl)
                }
            }
        })
    }

    private fun uploadImagesThenSend(chatId: String, text: String) {

        if (text.isNotBlank()) {
            sendMessage(chatId, text)
        }

        for (uri in selectedImageUris) {

            val tempItem = ChatItem.Image(
                localUri = uri.toString(),
                imageUrl = null,
                senderId = myUid,
                status = ImageStatus.SENDING
            )

            addTempImageItem(tempItem)

            uploadChatImageToCloudinary(
                uri,
                onSuccess = { url ->
                    updateImageItem(
                        tempItem.copy(
                            imageUrl = url,
                            status = ImageStatus.SENT
                        )
                    )
                    saveImageMessageToFirestore(
                        chatId = chatId,
                        imageUrl = url,
                        clientId = tempItem.id
                    )
                },
                onError = {
                    updateImageItem(
                        tempItem.copy(status = ImageStatus.FAILED)
                    )
                    Toast.makeText(
                        requireContext(),
                        "Image upload failed",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
        }

        selectedImageUris.clear()
        updateImagePreview()
    }

    private fun addTempImageItem(item: ChatItem.Image) {
        val newList = adapterItems.toMutableList()
        newList.add(item)
        adapterItems = newList
        adapter.submitItems(newList)
    }

    private fun retryImageUpload(item: ChatItem.Image) {

        val chatId = currentChatId ?: return

        updateImageItem(item.copy(status = ImageStatus.SENDING))

        uploadChatImageToCloudinary(
            Uri.parse(item.localUri),
            onSuccess = { url ->
                updateImageItem(
                    item.copy(
                        imageUrl = url,
                        status = ImageStatus.SENT
                    )
                )
                saveImageMessageToFirestore(
                    chatId = chatId,
                    imageUrl = url,
                    clientId = item.id
                )
            },
            onError = {
                updateImageItem(item.copy(status = ImageStatus.FAILED))
            }
        )
    }

    private fun updateImageItem(updated: ChatItem.Image) {
        val newList = adapterItems.map {
            if (it is ChatItem.Image && it.id == updated.id) updated else it
        }
        adapterItems = newList
        adapter.submitItems(newList)
    }

    private fun saveImageMessageToFirestore(
        chatId: String,
        imageUrl: String,
        clientId: String
    ) {
        val message = mapOf(
            "senderId" to myUid,
            "text" to "",
            "imageUrl" to imageUrl,
            "clientId" to clientId,
            "timestamp" to Timestamp.now(),
            "seen" to false
        )

        db.collection("chats")
            .document(chatId)
            .collection("messages")
            .add(message)
    }

    // endregion

    // endregion

    private fun sendMessage(chatId: String, text: String) {

        val message = mapOf(
            "senderId" to myUid,
            "text" to text,
            "imageUrl" to null,
            "timestamp" to com.google.firebase.Timestamp.now(),
            "seen" to false
        )

        db.collection("chats")
            .document(chatId)
            .collection("messages")
            .add(message)
    }







    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment MessagesFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            MessagesFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }
}