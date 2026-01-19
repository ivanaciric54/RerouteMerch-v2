package elfak.diplomski.reroutemerch

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import elfak.diplomski.reroutemerch.Adapters.ChatListAdapter
import elfak.diplomski.reroutemerch.databinding.FragmentChatBinding
import elfak.diplomski.reroutemerch.databinding.FragmentMessagesBinding
import androidx.recyclerview.widget.LinearLayoutManager
import elfak.diplomski.reroutemerch.Models.ChatListItem


// TODO: Rename parameter arguments, choose names that match
// the fragment initialization parameters, e.g. ARG_ITEM_NUMBER
private const val ARG_PARAM1 = "param1"
private const val ARG_PARAM2 = "param2"

/**
 * A simple [Fragment] subclass.
 * Use the [ChatFragment.newInstance] factory method to
 * create an instance of this fragment.
 */
class ChatFragment : Fragment() {
    // TODO: Rename and change types of parameters
    private var param1: String? = null
    private var param2: String? = null

    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    private lateinit var db: FirebaseFirestore
    private lateinit var chatListener1: ListenerRegistration
    private lateinit var chatListener2: ListenerRegistration
    private lateinit var adapter: ChatListAdapter
    private val items = mutableListOf<ChatListItem>()
    private val messageListeners = mutableMapOf<String, ListenerRegistration>()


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
        _binding = FragmentChatBinding.inflate(inflater, container, false)

        db = FirebaseFirestore.getInstance()
        val myUid = FirebaseAuth.getInstance().currentUser!!.uid
        val chatList = mutableSetOf<String>()

        chatListener1 = db.collection("chats")
            .whereEqualTo("user1", myUid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener

                snapshot.documents.forEach {
                    chatList.add(it.id)
                }
                rebuildChatList(chatList)
            }

        chatListener2 = db.collection("chats")
            .whereEqualTo("user2", myUid)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot == null) return@addSnapshotListener

                snapshot.documents.forEach {
                    chatList.add(it.id)
                }
                rebuildChatList(chatList)
            }

        adapter = ChatListAdapter(emptyList()) { item ->
            val bundle = Bundle().apply {
                putString("otherUserId", item.otherUserId)
                putString("from", "chat")
            }
            findNavController().navigate(R.id.messagesFragment, bundle)
        }

        binding.chatsRecyclerView.adapter = adapter
        binding.chatsRecyclerView.layoutManager = LinearLayoutManager(requireContext())

        adapter.updateList(items)

        // Inflate the layout for this fragment
        return binding.root
    }

    private fun rebuildChatList(chatIds: Set<String>) {

        val myUid = FirebaseAuth.getInstance().currentUser!!.uid

        if (chatIds.isEmpty()) {
            items.clear()
            adapter.updateList(emptyList())
            return
        }

        for (chatId in chatIds) {

            if (messageListeners.containsKey(chatId)) continue

            val listener = db.collection("chats")
                .document(chatId)
                .collection("messages")
                .addSnapshotListener { snapshot, error ->

                    if (error != null || snapshot == null) return@addSnapshotListener

                    db.collection("chats").document(chatId).get()
                        .addOnSuccessListener { chatDoc ->

                            val user1 = chatDoc.getString("user1") ?: return@addOnSuccessListener
                            val user2 = chatDoc.getString("user2") ?: return@addOnSuccessListener
                            val otherId = if (user1 == myUid) user2 else user1

                            val unread = snapshot.documents.any {
                                it.getString("senderId") != myUid && it.getBoolean("seen") == false
                            }

                            val lastMessageDoc = snapshot.documents.maxByOrNull { it.getTimestamp("timestamp")?.toDate()?.time ?: 0 }

                            val lastMsg = lastMessageDoc?.getString("text") ?: ""
                            val lastTime = lastMessageDoc?.getTimestamp("timestamp")?.toDate()?.toString() ?: ""

                            db.collection("publicUsers").document(otherId)
                                .get()
                                .addOnSuccessListener { userDoc ->

                                    val name = userDoc.getString("name") ?: "Unknown"
                                    val surname = userDoc.getString("surname") ?: ""
                                    val avatar = userDoc.getString("profileImageUrl")

                                    items.removeAll { it.chatId == chatId }

                                    items.add(
                                        ChatListItem(
                                            chatId = chatId,
                                            otherUserId = otherId,
                                            otherUserName = "$name $surname",
                                            otherUserAvatarUrl = avatar,
                                            lastMessage = lastMsg,
                                            lastMessageDate = lastTime,
                                            unread = unread
                                        )
                                    )

                                    items.sortByDescending { it.lastMessageDate }

                                    adapter.updateList(items)
                                }
                        }
                }

            messageListeners[chatId] = listener
        }
    }


    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment ChatFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            ChatFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_PARAM1, param1)
                    putString(ARG_PARAM2, param2)
                }
            }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        chatListener1.remove()
        chatListener2.remove()
        messageListeners.values.forEach { listener ->
            listener.remove()
        }
        messageListeners.clear()
    }

}