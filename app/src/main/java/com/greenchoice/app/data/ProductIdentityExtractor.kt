package com.greenchoice.app.data

import java.net.URI

data class ProductIdentity(
    val retailer: String? = null,
    val productUrl: String? = null,
    val retailerProductId: String? = null,
    val identityKey: String? = null
)

/**
 * Extracts retailer, canonical product URL, and stable variant identifiers strictly
 * from explicitly supplied package names or shared URLs. Never merges by product title.
 */
object ProductIdentityExtractor {

    private val URL_REGEX = Regex("""https?://[^\s<>"'()]+""", RegexOption.IGNORE_CASE)
    private val AMAZON_ASIN_REGEX = Regex("""/(?:dp|gp/product)/([A-Z0-9]{10})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)
    private val MYNTRA_STYLE_REGEX = Regex("""/(\d{5,})/buy(?:/|$)""", RegexOption.IGNORE_CASE)
    private val MEESHO_CODE_REGEX = Regex("""/p/([a-z0-9]{4,})(?:[/?#]|$)""", RegexOption.IGNORE_CASE)

    private val SHORTENER_HOSTS = setOf(
        "amzn.in", "amzn.to", "amzn.eu", "a.co",
        "dl.flipkart.com", "fkrt.it", "fkrt.cc",
        "bit.ly", "tinyurl.com", "t.co", "goo.gl"
    )

    private val TRACKING_PARAM_EXACT = setOf(
        "ref", "ref_", "tag", "linkcode", "camp", "creative", "creativeasin",
        "qid", "sr", "keywords", "s", "sprefix", "crid", "dib", "dib_tag",
        "psc", "th", "fbclid", "gclid", "igsh", "share_source", "sharesource",
        "otracker", "otracker1", "fm", "iid", "ppt", "ppn", "ssid", "qh",
        "marketplace", "content-id", "source", "smid", "sp_csd", "ie"
    )

    private val VARIANT_PARAM_NAMES = setOf(
        "pid", "lid", "sku", "skuid", "variant", "variantid",
        "color", "colour", "size", "style", "option"
    )

    fun fromPackageName(packageName: String?): String? = when (packageName) {
        "in.amazon.mShop.android.shopping" -> "Amazon"
        "com.flipkart.android" -> "Flipkart"
        "com.myntra.android" -> "Myntra"
        "com.meesho.supply" -> "Meesho"
        else -> null
    }

    fun fromSharedText(sharedText: String?): ProductIdentity {
        if (sharedText.isNullOrBlank()) return ProductIdentity()
        val rawUrl = URL_REGEX.find(sharedText)?.value
            ?.trimEnd('.', ',', ';', '!', '?')
            ?: return ProductIdentity()

        val uri = try {
            URI(rawUrl)
        } catch (_: Exception) {
            return ProductIdentity()
        }

        val rawHost = uri.host?.lowercase()?.trimEnd('.') ?: return ProductIdentity()
        val host = rawHost.removePrefix("www.").removePrefix("m.")
        val retailer = inferRetailerFromHost(host)
        val path = uri.rawPath.orEmpty()
        val queryMap = parseQuery(uri.rawQuery)

        if (host in SHORTENER_HOSTS) {
            // Shortened links cannot be resolved to a stable variant offline.
            // Store the link URL & retailer if known, but leave identityKey null so separate scans never collide.
            return ProductIdentity(
                retailer = retailer,
                productUrl = rawUrl,
                retailerProductId = null,
                identityKey = null
            )
        }

        // 1. Amazon canonical ASIN
        if (host.contains("amazon.")) {
            val asinMatch = AMAZON_ASIN_REGEX.find(path)
            if (asinMatch != null) {
                val asin = asinMatch.groupValues[1].uppercase()
                val canonicalUrl = "https://$host/dp/$asin"
                return ProductIdentity(
                    retailer = "Amazon",
                    productUrl = canonicalUrl,
                    retailerProductId = "amazon:$asin",
                    identityKey = "amazon:$asin"
                )
            }
        }

        // 2. Flipkart canonical PID (preserves exact variant)
        if (host.contains("flipkart.com")) {
            val pid = queryMap["pid"]?.firstOrNull()?.takeIf { it.isNotBlank() }?.uppercase()
            if (pid != null) {
                val cleanPath = path.trimEnd('/')
                val lid = queryMap["lid"]?.firstOrNull()?.takeIf { it.isNotBlank() }
                val params = buildList {
                    add("pid=$pid")
                    if (lid != null) add("lid=$lid")
                }.joinToString("&")
                val canonicalUrl = "https://$host$cleanPath?$params"
                return ProductIdentity(
                    retailer = "Flipkart",
                    productUrl = canonicalUrl,
                    retailerProductId = "flipkart:$pid",
                    identityKey = "flipkart:$pid"
                )
            }
        }

        // 3. Myntra canonical style ID
        if (host.contains("myntra.com")) {
            val styleMatch = MYNTRA_STYLE_REGEX.find(path)
            if (styleMatch != null) {
                val styleId = styleMatch.groupValues[1]
                val cleanPath = path.trimEnd('/')
                return ProductIdentity(
                    retailer = "Myntra",
                    productUrl = "https://$host$cleanPath",
                    retailerProductId = "myntra:$styleId",
                    identityKey = "myntra:$styleId"
                )
            }
        }

        // 4. Meesho canonical product code
        if (host.contains("meesho.com")) {
            val meeshoMatch = MEESHO_CODE_REGEX.find(path)
            if (meeshoMatch != null) {
                val code = meeshoMatch.groupValues[1].lowercase()
                return ProductIdentity(
                    retailer = "Meesho",
                    productUrl = "https://$host/p/$code",
                    retailerProductId = "meesho:$code",
                    identityKey = "meesho:$code"
                )
            }
        }

        // 5. Generic non-shortener URL with non-trivial product path and preserved variant params
        val cleanPath = path.trimEnd('/')
        val variantParams = queryMap.entries
            .filter { (k, _) ->
                val kl = k.lowercase()
                kl in VARIANT_PARAM_NAMES || (!kl.startsWith("utm_") && !kl.startsWith("pf_rd_") && !kl.startsWith("pd_rd_") && kl !in TRACKING_PARAM_EXACT)
            }
            .sortedBy { it.key.lowercase() }
            .flatMap { (k, vals) -> vals.map { v -> "$k=$v" } }

        val querySuffix = if (variantParams.isNotEmpty()) "?${variantParams.joinToString("&")}" else ""
        val cleanUrl = "https://$host$cleanPath$querySuffix"

        val isGenericProductPath = cleanPath.isNotEmpty() && cleanPath != "/s" && cleanPath != "/search"
        return ProductIdentity(
            retailer = retailer,
            productUrl = cleanUrl,
            retailerProductId = null,
            identityKey = if (isGenericProductPath) "url:$cleanUrl" else null
        )
    }

    private fun inferRetailerFromHost(host: String): String? = when {
        host.contains("amazon.") || host == "amzn.in" || host == "amzn.to" || host == "amzn.eu" || host == "a.co" -> "Amazon"
        host.contains("flipkart.com") || host == "fkrt.it" || host == "fkrt.cc" -> "Flipkart"
        host.contains("myntra.com") -> "Myntra"
        host.contains("meesho.com") -> "Meesho"
        else -> null
    }

    private fun parseQuery(rawQuery: String?): Map<String, List<String>> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = linkedMapOf<String, MutableList<String>>()
        for (pair in rawQuery.split('&')) {
            if (pair.isBlank()) continue
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val value = if (idx >= 0) pair.substring(idx + 1) else ""
            if (key.isNotBlank()) {
                result.getOrPut(key) { mutableListOf() }.add(value)
            }
        }
        return result
    }
}
