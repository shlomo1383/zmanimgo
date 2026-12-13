package com.zmanimapp.app

data class ZmanConfig(
    val key: String,
    val label: String,
    val note: String,
    val group: String
)

object ZmanimConfig {

    val ALL_ZMANIM: List<ZmanConfig> = listOf(
        ZmanConfig("alosBaalHatanya", "Dawn", "Alos, Alter Rebbe", "Morning"),
        ZmanConfig("alotHaShachar", "Dawn (16.1°)", "Alos, 16.1 degrees", "Morning"),
        ZmanConfig("misheyakirMachmir", "Earliest Tallis & Tefillin", "Misheyakir, 11.5 degrees", "Morning"),
        ZmanConfig("misheyakir", "Tallis & Tefillin (10.2°)", "Misheyakir, more stringent", "Morning"),
        ZmanConfig("sunrise", "Sunrise", "HaNetz HaChama", "Morning"),
        ZmanConfig("sofZmanShmaBaalHatanya", "Latest Shema", "Alter Rebbe", "Morning"),
        ZmanConfig("sofZmanShmaMGA", "Latest Shema (MGA)", "Magen Avraham", "Morning"),
        ZmanConfig("sofZmanShma", "Latest Shema (GRA)", "Vilna Gaon", "Morning"),
        ZmanConfig("sofZmanTfilaBaalHatanya", "Latest Shacharis", "Alter Rebbe", "Morning"),
        ZmanConfig("sofZmanTfillaMGA", "Latest Shacharis (MGA)", "Magen Avraham", "Morning"),
        ZmanConfig("sofZmanTfilla", "Latest Shacharis (GRA)", "Vilna Gaon", "Morning"),
        ZmanConfig("chatzot", "Midday", "Chatzos", "Afternoon"),
        ZmanConfig("minchaGedolaBaalHatanya", "Earliest Mincha", "Mincha Gedolah, Alter Rebbe", "Afternoon"),
        ZmanConfig("minchaGedola", "Earliest Mincha (GRA)", "Mincha Gedolah, Vilna Gaon", "Afternoon"),
        ZmanConfig("minchaKetanaBaalHatanya", "Mincha Ketana", "Alter Rebbe", "Afternoon"),
        ZmanConfig("minchaKetana", "Mincha Ketana (GRA)", "Vilna Gaon", "Afternoon"),
        ZmanConfig("plagHaminchaBaalHatanya", "Plag HaMincha", "Alter Rebbe", "Afternoon"),
        ZmanConfig("plagHaMincha", "Plag HaMincha (GRA)", "Vilna Gaon", "Afternoon"),
        ZmanConfig("candleLighting", "Candle Lighting", "Erev Shabbos", "Evening and night"),
        ZmanConfig("sunset", "Sunset", "Shkiah", "Evening and night"),
        ZmanConfig("beinHaShmashos", "Bein Hashmashos", "Halfway from Shkiah to Tzeis", "Evening and night"),
        ZmanConfig("tzeit85deg", "Nightfall", "Tzeis, 8.5 degrees", "Evening and night"),
        ZmanConfig("tzaisBaalHatanya", "Nightfall (Alter Rebbe)", "Tzeis", "Evening and night"),
        ZmanConfig("tzeit7083deg", "Nightfall (3 stars)", "Tzeis Hakochavim, 7.08 degrees", "Evening and night"),
        ZmanConfig("tzeit72min", "Nightfall (72 min)", "Tzeis, 72 minutes", "Evening and night"),
        ZmanConfig("chatzotNight", "Midnight", "Chatzos Layla", "Evening and night")
    )

    val DEFAULT_MAIN_SCREEN_ZMANIM: List<String> = listOf(
        "alosBaalHatanya",
        "sunrise",
        "sofZmanShmaBaalHatanya",
        "sofZmanTfilaBaalHatanya",
        "chatzot",
        "minchaGedolaBaalHatanya",
        "minchaKetanaBaalHatanya",
        "plagHaminchaBaalHatanya",
        "sunset",
        "tzeit85deg"
    )

    fun labelFor(key: String): String =
        ALL_ZMANIM.find { it.key == key }?.label ?: key
}