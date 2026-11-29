package com.example.gamezhukii

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AchievementAdapter(private val collection: AchievementCollection) : BaseAdapter() {
    override fun getCount() = Achievement.entries.size
    override fun getItem(position: Int) = Achievement.entries[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(parent.context)
            .inflate(R.layout.item_achievement, parent, false)
        val context = view.context
        val achievement = getItem(position)
        val unlocked = collection.unlockedAt[achievement]
        val progress = achievement.progress(collection.progress)
        view.findViewById<TextView>(R.id.achievementTitle).setText(achievement.title)
        view.findViewById<TextView>(R.id.achievementDescription).setText(achievement.description)
        view.findViewById<TextView>(R.id.achievementStatus).text = if (unlocked == null) {
            context.getString(R.string.achievement_progress, progress, achievement.target)
        } else {
            val date = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(unlocked))
            context.getString(R.string.achievement_received_at, date)
        }
        return view
    }
}
