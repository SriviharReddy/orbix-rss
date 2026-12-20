package me.ash.reader.domain.model.account.security

class FeedlySecurityKey private constructor() : SecurityKey() {

    var accessToken: String? = null
    var refreshToken: String? = null
    var userId: String? = null
    var expiresAt: Long? = null

    constructor(
        accessToken: String?,
        refreshToken: String?,
        userId: String?,
        expiresAt: Long? = null,
    ) : this() {
        this.accessToken = accessToken
        this.refreshToken = refreshToken
        this.userId = userId
        this.expiresAt = expiresAt
    }

    constructor(value: String? = DESUtils.empty) : this() {
        decode(value, FeedlySecurityKey::class.java).let {
            accessToken = it.accessToken
            refreshToken = it.refreshToken
            userId = it.userId
            expiresAt = it.expiresAt
        }
    }
}
