package elfak.diplomski.reroutemerch.Models

import com.google.firebase.Timestamp

class RatingAddition (
    val raterId: String = "",
    val ratedId: String = "",
    val value: Int = 0,
    val createdAt: Timestamp? = null
)
