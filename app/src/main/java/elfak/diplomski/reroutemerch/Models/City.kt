package elfak.diplomski.reroutemerch.Models

data class City(
    val id: String,
    val name: String,
    val lat: Double?,
    val lng: Double?
)
{
    fun isAnyCity(): Boolean = lat == null && lng == null
}
