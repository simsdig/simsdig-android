package com.android.data.source.remote.dto.response

import com.google.gson.annotations.SerializedName

data class AnnouncementResponse(
    @SerializedName("id") val id: Int,
    @SerializedName("date") val date: String,
    @SerializedName("title") val title: Title,
    @SerializedName("content") val content: Content,
    @SerializedName("excerpt") val excerpt: Excerpt,
    @SerializedName("link") val link: String,
    @SerializedName("_embedded") val embedded: Embedded? = null
)

data class Title(
    @SerializedName("rendered") val rendered: String
)

data class Content(
    @SerializedName("rendered") val rendered: String
)

data class Excerpt(
    @SerializedName("rendered") val rendered: String
)

data class Embedded(
    @SerializedName("wp:featuredmedia") val featuredMedia: List<FeaturedMedia>? = null
)

data class FeaturedMedia(
    @SerializedName("source_url") val sourceUrl: String
)
