package com.akashvani.malayalam.data

import androidx.annotation.DrawableRes

data class Station(
    val id: String,
    val name: String,
    val location: String,
    val streamUrl: String,
    @DrawableRes val logoResId: Int,
    val epgId: String = "",
    val epgUrl: String = "",
    val scrapeAliases: List<String> = emptyList()
)
