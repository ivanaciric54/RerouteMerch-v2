package elfak.diplomski.reroutemerch.Models

data class Country(
    val code: String,
    val name: String,
    val cities: List<City>
)
{
    fun isEU(): Boolean = code.equals("EU", ignoreCase = true)
}