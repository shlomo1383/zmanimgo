package com.zmanimapp.app

data class ZmanConfig(
    val key: String,
    val label: String,
    val settingsLabel: String
)

object ZmanimConfig {

    val ALL_ZMANIM: List<ZmanConfig> = listOf(
        ZmanConfig("alosBaalHatanya", "Dawn", "Alos (Baal HaTanya)"),
        ZmanConfig("alotHaShachar", "Alos HaShachar (GRA)", "Alos HaShachar (GRA)"),
        ZmanConfig("misheyakirMachmir", "Earliest Tallis and Tefillin", "Misheyakir (Machmir)"),
        ZmanConfig("misheyakir", "Misheyakir", "Misheyakir"),
        ZmanConfig("sunrise", "Sunrise", "HaNetz HaChama (Sunrise)"),
        ZmanConfig("sofZmanShmaBaalHatanya", "Latest Shema", "Sof Zman Shema (Alter Rebbe)"),
        ZmanConfig("sofZmanShmaMGA", "Sof Zman K'rias Shema (MGA)", "Sof Zman K'rias Shema (MGA)"),
        ZmanConfig("sofZmanShma", "Sof Zman K'rias Shema (GRA)", "Sof Zman K'rias Shema (GRA)"),
        ZmanConfig("sofZmanTfilaBaalHatanya", "Latest Shacharis", "Sof Zman Tefilla (Alter Rebbe)"),
        ZmanConfig("sofZmanTfillaMGA", "Sof Zman Tefillah (MGA)", "Sof Zman Tefillah (MGA)"),
        ZmanConfig("sofZmanTfilla", "Sof Zman Tefillah (GRA)", "Sof Zman Tefillah (GRA)"),
        ZmanConfig("chatzot", "Midday", "Chatzos"),
        ZmanConfig("chatzotNight", "Chatzos Layla", "Chatzos Layla (Midnight)"),
        ZmanConfig("minchaGedolaBaalHatanya", "Earliest Mincha", "Mincha Gedolah (Alter Rebbe)"),
        ZmanConfig("minchaGedola", "Mincha Gedolah (GRA)", "Mincha Gedolah (GRA)"),
        ZmanConfig("minchaKetanaBaalHatanya", "Mincha Ketana", "Mincha Ketanah (Alter Rebbe)"),
        ZmanConfig("minchaKetana", "Mincha Ketanah (GRA)", "Mincha Ketanah (GRA)"),
        ZmanConfig("plagHaminchaBaalHatanya", "Plag HaMincha", "Plag HaMincha (Alter Rebbe)"),
        ZmanConfig("plagHaMincha", "Plag HaMincha (GRA)", "Plag HaMincha (GRA)"),
        ZmanConfig("candleLighting", "Candle Lighting", "Candle Lighting (Erev Shabbos)"),
        ZmanConfig("sunset", "Sunset", "Shkiah (Sunset)"),
        ZmanConfig("beinHaShmashos", "Bein Hashmashos", "Bein Hashmashos"),
        ZmanConfig("tzeit85deg", "Nightfall", "Tzeis (8.5°)"),
        ZmanConfig("tzaisBaalHatanya", "Tzeis (Alter Rebbe)", "Tzeis (Alter Rebbe)"),
        ZmanConfig("tzeit7083deg", "Tzeis Hakochavim", "Tzeis Hakochavim (3 Stars)"),
        ZmanConfig("tzeit72min", "Tzeis (72 Min)", "Tzeis (72 Min)")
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