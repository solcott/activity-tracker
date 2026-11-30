package io.github.solcott.activitytracker.atproto.crypto

import at.asitplus.io.MultiBase
import io.matthewnelson.encoding.core.EncodingException

/** RFC 4648 base32, lowercase and without padding (multibase `b`, without the prefix), as atproto writes CIDs. */
fun ByteArray.base32(): String = MultiBase.encode(MultiBase.Base.BASE32, this).substring(1)

/**
 * Inverse of [base32], dropping the bits left over past the last whole byte. Throws [IllegalArgumentException] outside the lowercase
 * alphabet, or for a truncated length no byte count encodes to (1, 3 or 6 characters past a multiple of 8).
 */
fun base32Decode(value: String): ByteArray {
    // The library's decoder takes either case; a CID is lowercase only.
    require(value.all { it in MultiBase.Base.BASE32.alphabet }) { "Not base32" }
    return decode(MultiBase.Base.BASE32, value)
}

/** Bitcoin-alphabet base58 (multibase `z`, without the prefix), as `did:key` uses. Each leading zero byte becomes a leading `1`. */
fun ByteArray.base58Btc(): String = MultiBase.encode(MultiBase.Base.BASE58_BTC, this).substring(1)

/** Inverse of [base58Btc]. Throws [IllegalArgumentException] on a character outside the alphabet. */
fun base58BtcDecode(value: String): ByteArray = decode(MultiBase.Base.BASE58_BTC, value)

private fun decode(base: MultiBase.Base, value: String): ByteArray =
    try {
        checkNotNull(MultiBase.decode(base.prefix + value))
    } catch (e: EncodingException) {
        throw IllegalArgumentException("Not ${base.name.lowercase()}", e)
    }
