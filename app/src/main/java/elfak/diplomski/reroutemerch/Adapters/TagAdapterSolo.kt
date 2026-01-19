package elfak.diplomski.reroutemerch.Adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import elfak.diplomski.reroutemerch.R

class TagSoloAdapter(
    private val tags: MutableList<String>
) : RecyclerView.Adapter<TagSoloAdapter.TagViewHolder>() {

    inner class TagViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tagText: TextView = itemView.findViewById(R.id.hashtag_solo_text)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TagViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.hashtag, parent, false)
        return TagViewHolder(view)
    }

    override fun onBindViewHolder(holder: TagViewHolder, position: Int) {
        holder.tagText.text = "#${tags[position]}"
    }

    override fun getItemCount(): Int = tags.size
}
