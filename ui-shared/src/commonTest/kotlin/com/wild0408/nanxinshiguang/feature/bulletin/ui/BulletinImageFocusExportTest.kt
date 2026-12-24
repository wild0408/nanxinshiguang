package com.wild0408.nanxinshiguang.feature.bulletin.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class BulletinImageFocusExportTest {

    @Test
    fun detectsImageExtensionByMagicBytesBeforeUrlSuffix() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val gif = "GIF89a".encodeToByteArray()
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".encodeToByteArray()
        val bmp = "BM".encodeToByteArray()

        assertEquals("png", detectBulletinImageExtension("https://a.test/x.jpg", png))
        assertEquals("jpg", detectBulletinImageExtension("https://a.test/x.png", jpeg))
        assertEquals("gif", detectBulletinImageExtension("https://a.test/x", gif))
        assertEquals("webp", detectBulletinImageExtension("https://a.test/x", webp))
        assertEquals("bmp", detectBulletinImageExtension("https://a.test/x", bmp))
    }

    @Test
    fun fallsBackToUrlExtensionWhenBytesDoNotMatchKnownMagic() {
        val unknown = byteArrayOf(1, 2, 3)

        assertEquals("png", detectBulletinImageExtension("https://a.test/a/b/IMAGE.PNG?x=1#frag", unknown))
        assertEquals("jpg", detectBulletinImageExtension("https://a.test/a/b/pic.jpeg", unknown))
        assertEquals("webp", detectBulletinImageExtension("https://a.test/pic.webp", unknown))
        assertEquals("jpg", detectBulletinImageExtension("https://a.test/no-extension", unknown))
    }

    @Test
    fun exportFileNameUsesTimestampAndDetectedExtension() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())
        assertEquals(
            "nanxinshiguang_bulletin_1700000000000.jpg",
            bulletinImageExportFileName("https://a.test/a.png", jpeg, 1700000000000L),
        )
    }
}
