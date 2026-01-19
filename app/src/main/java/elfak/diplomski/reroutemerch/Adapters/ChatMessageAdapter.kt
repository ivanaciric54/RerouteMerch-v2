package elfak.diplomski.reroutemerch.Adapters
import elfak.diplomski.reroutemerch.Models.Message
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.View
import android.widget.ImageView
import elfak.diplomski.reroutemerch.R
import android.widget.TextView
import coil.load
import elfak.diplomski.reroutemerch.Models.ChatItem
import elfak.diplomski.reroutemerch.Models.ImageStatus

class ChatMessageAdapter(
    private var items: List<ChatItem>,
    private val currentUserId: String,
    private val onRetryImage: (ChatItem.Image) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val TYPE_TEXT_SENT = 1
    private val TYPE_TEXT_RECEIVED = 2
    private val TYPE_IMAGE_SENT = 3
    private val TYPE_IMAGE_RECEIVED = 4

    override fun getItemViewType(position: Int): Int {
        val item = items[position]

        return when (item) {
            is ChatItem.Text -> {
                if (item.message.senderId == currentUserId)
                    TYPE_TEXT_SENT
                else
                    TYPE_TEXT_RECEIVED
            }

            is ChatItem.Image -> {
                if (item.senderId == currentUserId)
                    TYPE_IMAGE_SENT
                else
                    TYPE_IMAGE_RECEIVED
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {

        return when (viewType) {
            TYPE_TEXT_SENT -> {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.message_text_sent_right, parent, false)
                TextSentViewHolder(view)
            }

            TYPE_TEXT_RECEIVED -> {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.message_text_received_left, parent, false)
                TextReceivedViewHolder(view)
            }

            TYPE_IMAGE_SENT -> {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.message_image_sent, parent, false)
                ImageSentViewHolder(view)
            }

            else -> {
                val view = LayoutInflater.from(parent.context).inflate(R.layout.message_image_received, parent, false)
                ImageReceivedViewHolder(view)
            }
        }
    }

    //override fun getItemCount(): Int = messages.size
    override fun getItemCount(): Int = items.size


    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = items[position]

        when (holder) {
            is TextSentViewHolder ->
                holder.bind((item as ChatItem.Text).message)

            is TextReceivedViewHolder ->
                holder.bind((item as ChatItem.Text).message)

            is ImageSentViewHolder ->
                holder.bind(item as ChatItem.Image, onRetryImage)

            is ImageReceivedViewHolder ->
                holder.bind(item as ChatItem.Image)
        }
    }

    fun submitItems(newItems: List<ChatItem>) {
        items = newItems
        notifyDataSetChanged()
    }

    class TextSentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(msg: Message) {
            val tv = itemView.findViewById<TextView>(R.id.message_text)
            tv.text = msg.text
        }
    }

    class TextReceivedViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        fun bind(msg: Message) {
            val tv = itemView.findViewById<TextView>(R.id.message_text)
            tv.text = msg.text
        }
    }

    class ImageSentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val image = itemView.findViewById<ImageView>(R.id.message_sent_image)

        private val statusOverlay = itemView.findViewById<TextView>(R.id.chat_image_status)

        fun bind(item: ChatItem.Image, onRetry: (ChatItem.Image) -> Unit) {

            statusOverlay.visibility = View.GONE
            image.setOnClickListener(null)

            when {
                item.imageUrl != null -> {
                    image.load(item.imageUrl)
                }
                item.localUri != null -> {
                    image.load(item.localUri)
                }
            }

            when (item.status) {

                ImageStatus.SENDING -> {
                    statusOverlay.text = "Uploading…"
                    statusOverlay.visibility = View.VISIBLE
                }

                ImageStatus.FAILED -> {
                    statusOverlay.text = "Tap to retry"
                    statusOverlay.visibility = View.VISIBLE

                    image.setOnClickListener {
                        onRetry(item)
                    }
                }

                ImageStatus.SENT -> {
                    statusOverlay.visibility = View.GONE
                }
            }
        }
    }

    class ImageReceivedViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val image =
            itemView.findViewById<ImageView>(R.id.message_received_image1)

        fun bind(item: ChatItem.Image) {
            image.load(item.imageUrl)
        }
    }
}
