package me.ash.reader.infrastructure.rss.provider.feedly

import com.google.gson.annotations.SerializedName

class FeedlyDTO {

    data class Token(
        @SerializedName("access_token") val accessToken: String? = null,
        @SerializedName("refresh_token") val refreshToken: String? = null,
        @SerializedName("expires_in") val expiresIn: Long? = null,
        @SerializedName("token_type") val tokenType: String? = null,
        val id: String? = null,
        val plan: String? = null,
        val state: String? = null,
    )

    data class TokenRequest(
        @SerializedName("grant_type") val grantType: String,
        val code: String? = null,
        @SerializedName("client_id") val clientId: String,
        @SerializedName("client_secret") val clientSecret: String,
        @SerializedName("redirect_uri") val redirectUri: String? = null,
        @SerializedName("refresh_token") val refreshToken: String? = null,
    )

    data class ErrorResponse(
        val errorCode: Int? = null,
        val errorMessage: String? = null,
        val error: String? = null,
    )

    data class Profile(
        val id: String? = null,
        val email: String? = null,
        val givenName: String? = null,
        val familyName: String? = null,
        val picture: String? = null,
    )

    data class Category(
        val id: String? = null,
        val label: String? = null,
    )

    data class CategoryRequest(val label: String)

    data class Subscription(
        val id: String? = null,
        val title: String? = null,
        val website: String? = null,
        @SerializedName("visualUrl") val visualUrl: String? = null,
        @SerializedName("iconUrl") val iconUrl: String? = null,
        val categories: List<Category>? = null,
    )

    data class SubscriptionRequest(
        val id: String,
        val title: String? = null,
        val categories: List<Category>? = null,
    )

    data class StreamIds(
        val ids: List<String>? = null,
        val continuation: String? = null,
    )

    data class Entry(
        val id: String? = null,
        val title: String? = null,
        val published: Long? = null,
        val updated: Long? = null,
        val crawled: Long? = null,
        val author: String? = null,
        val origin: Origin? = null,
        val content: Content? = null,
        val summary: Content? = null,
        val canonical: List<Link>? = null,
        val alternate: List<Link>? = null,
        val visual: Visual? = null,
        val unread: String? = null,
        val tags: List<Tag>? = null,
    )

    data class Origin(
        @SerializedName("streamId") val streamId: String? = null,
        @SerializedName("htmlUrl") val htmlUrl: String? = null,
        val title: String? = null,
    )

    data class Content(
        val content: String? = null,
        val direction: String? = null,
    )

    data class Link(
        val href: String? = null,
        val type: String? = null,
    )

    data class Visual(val url: String? = null)

    data class Tag(val id: String? = null)

    data class IdList(val ids: List<String>)

    data class FeedMarker(
        val id: String? = null,
        @SerializedName("asOf") val asOf: Long? = null,
    )

    data class MarkersRead(
        val entries: List<String>? = null,
        val unread: List<String>? = null,
        val feeds: List<FeedMarker>? = null,
        val categories: List<FeedMarker>? = null,
        val taggedEntries: Map<String, List<String>>? = null,
    )

    data class TaggedEntries(
        val taggedEntries: Map<String, List<String>>? = null,
    )

    data class EntriesMarkerRequest(
        val action: String,
        val type: String = "entries",
        val entryIds: List<String>,
    )

    data class FeedsMarkerRequest(
        val action: String = "markAsRead",
        val type: String = "feeds",
        val feedIds: List<String>,
        val asOf: Long,
    )

    data class CategoriesMarkerRequest(
        val action: String = "markAsRead",
        val type: String = "categories",
        val categoryIds: List<String>,
        val asOf: Long,
    )
}
