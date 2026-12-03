package peakride.core.entitlement

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Coupon types. */
enum class CouponType { FREE_TRIAL, PRO_UNLOCK, ULTIMATE_UNLOCK, DISCOUNT, OWNER, PROMOTIONAL }

/** Coupon lifecycle. */
enum class CouponStatus { ACTIVE, EXPIRED, REVOKED, USED, LIMIT_REACHED, UNAVAILABLE }

/** Redemption result shown to user. */
enum class RedeemResult { VALID, INVALID, EXPIRED, ALREADY_USED, USAGE_LIMIT_REACHED, UNAVAILABLE, SUCCESSFULLY_REDEEMED }

/** Stored coupon — code is hashed, never plaintext. */
data class Coupon(
    val id: String,
    val codeHash: String, // salted HMAC-SHA256
    val salt: String,
    val type: CouponType,
    val entitlement: Plan,
    val createdAt: Long,
    val activatedAt: Long? = null,
    val expiresAt: Long? = null, // null = no expiry
    val maxRedemptions: Int = Int.MAX_VALUE,
    val perUserLimit: Int = 1,
    val status: CouponStatus = CouponStatus.ACTIVE,
    val usageCount: Int = 0,
    val revoked: Boolean = false
)

/** Secure HMAC-SHA256 hashing for coupon codes. */
object CouponCodes {
    fun hash(code: String, salt: String, key: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(), "HmacSHA256"))
        val input = "$salt:$code".toByteArray()
        return mac.doFinal(input).joinToString("") { "%02x".format(it) }
    }
    /** Generate a high-entropy random code (caller must NOT commit plaintext). */
    fun generate(): String {
        val bytes = java.security.SecureRandom().let { r -> ByteArray(32).also { r.nextBytes(it) } }
        return java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}

/** Redemption is server-backed in production; this interface lets us swap providers. */
interface CouponRedeemer {
    fun redeem(code: String, userId: String?): RedeemResult
    fun verifyEntitlement(result: RedeemResult): Entitlement?
}

/** Centralized coupon manager. */
class CouponManager(private val coupons: List<Coupon>, private val hmacKey: String) {
    fun redeem(code: String, userId: String?, alreadyRedeemedByUser: Boolean): Pair<RedeemResult, Entitlement?> {
        val normalized = code.trim()
        if (normalized.isEmpty()) return RedeemResult.INVALID to null
        val coupon = coupons.firstOrNull { it.codeHash == CouponCodes.hash(normalized, it.salt, hmacKey) }
            ?: return RedeemResult.INVALID to null
        if (coupon.revoked || coupon.status == CouponStatus.REVOKED) return RedeemResult.UNAVAILABLE to null
        if (coupon.status == CouponStatus.UNAVAILABLE) return RedeemResult.UNAVAILABLE to null
        val now = System.currentTimeMillis()
        if (coupon.expiresAt != null && now > coupon.expiresAt) return RedeemResult.EXPIRED to null
        if (alreadyRedeemedByUser || coupon.status == CouponStatus.USED) return RedeemResult.ALREADY_USED to null
        if (coupon.usageCount >= coupon.maxRedemptions) return RedeemResult.USAGE_LIMIT_REACHED to null
        val entitlement = Entitlement(plan = coupon.entitlement, state = SubscriptionState.ACTIVE, source = "coupon")
        return RedeemResult.SUCCESSFULLY_REDEEMED to entitlement
    }
}
