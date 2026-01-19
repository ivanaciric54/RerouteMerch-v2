package elfak.diplomski.reroutemerch.Adapters
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import elfak.diplomski.reroutemerch.R
import android.widget.TextView
import android.widget.ImageButton


class TagAdapter(
    private val tags: MutableList<String>,
    private val onRemove: (String) -> Unit
) : RecyclerView.Adapter<TagAdapter.TagViewHolder>() {

    inner class TagViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tagText: TextView = itemView.findViewById(R.id.hashtag_text)
        val removeBtn: ImageButton = itemView.findViewById(R.id.hashtag_button)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TagViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.hashtag_list_item, parent, false)
        return TagViewHolder(view)
    }

    override fun onBindViewHolder(holder: TagViewHolder, position: Int) {
        val tag = tags[position]
        holder.tagText.text = "#$tag"

        holder.removeBtn.setOnClickListener {
            onRemove(tag)
        }
    }

    override fun getItemCount(): Int = tags.size
}
