// productIdentityExtractorTest.kt 
package com.greenchoice.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProductIdentityExtractorTest {

    @Test
    fun amazonUrl_extractsAsinAndStripsTracking() {
        val id1 = ProductIdentityExtractor.fromSharedText(
            "Check this out! https://www.amazon.in/Bamboo-Brush/dp/B08XYZ1234/ref=cm_sw_r_cp?psc=1&tag=share123"
        )
        val id2 = ProductIdentityExtractor.fromSharedText(
            "https://amazon.in/dp/B08XYZ1234?utm_source=app"
        )
        assertEquals("Amazon", id1.retailer)
        assertEquals("amazon:B08XYZ1234", id1.retailerProductId)
        assertEquals("amazon:B08XYZ1234", id1.identityKey)
        assertEquals("https://amazon.in/dp/B08XYZ1234", id1.productUrl)
        assertEquals(id1.identityKey, id2.identityKey)
    }

    @Test
    fun flipkartUrls_preserveVariantPid() {
        val variantA = ProductIdentityExtractor.fromSharedText(
            "https://www.flipkart.com/eco-bottle/p/itm12345?pid=BTL001&lid=LST1&otracker=share"
        )
        val variantB = ProductIdentityExtractor.fromSharedText(
            "https://www.flipkart.com/eco-bottle/p/itm12345?pid=BTL002&lid=LST2&otracker=share"
        )
        assertEquals("Flipkart", variantA.retailer)
        assertEquals("flipkart:BTL001", variantA.retailerProductId)
        assertEquals("flipkart:BTL002", variantB.retailerProductId)
        assertNotEquals(variantA.identityKey, variantB.identityKey)
    }

    @Test
    fun shortLink_keepsUrlWithoutMergingIdentity() {
        val shortId = ProductIdentityExtractor.fromSharedText("Look at this https://amzn.in/d/abc1234")
        assertEquals("Amazon", shortId.retailer)
        assertEquals("https://amzn.in/d/abc1234", shortId.productUrl)
        assertNull(shortId.retailerProductId)
        assertNull(shortId.identityKey)
    }

    @Test
    fun plainTextWithoutUrl_returnsEmptyIdentity() {
        val plain = ProductIdentityExtractor.fromSharedText("Organic Bamboo Toothbrush 100% plastic free")
        assertNull(plain.retailer)
        assertNull(plain.productUrl)
        assertNull(plain.retailerProductId)
        assertNull(plain.identityKey)
    }

    @Test
    fun packageNameMapping_onlyIdentifiesKnownRetailers() {
        assertEquals("Amazon", ProductIdentityExtractor.fromPackageName("in.amazon.mShop.android.shopping"))
        assertEquals("Flipkart", ProductIdentityExtractor.fromPackageName("com.flipkart.android"))
        assertEquals("Myntra", ProductIdentityExtractor.fromPackageName("com.myntra.android"))
        assertEquals("Meesho", ProductIdentityExtractor.fromPackageName("com.meesho.supply"))
        assertNull(ProductIdentityExtractor.fromPackageName("com.android.chrome"))
        assertNull(ProductIdentityExtractor.fromPackageName(null))
    }
}
