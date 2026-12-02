package dev.lockemon.share

import com.google.zxing.BinaryBitmap
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.RGBLuminanceSource
import org.junit.Assert.assertEquals
import org.junit.Test

class InviteTest {
    @Test
    fun linkAndText() {
        assertEquals("https://lockemon.es/s/ZX987Q", inviteLink("ZX987Q"))
        assertEquals("¡Únete a mi locke «PILOTO» en Lockemon! Código: ZX987Q https://lockemon.es/s/ZX987Q",
            inviteText("PILOTO", "ZX987Q"))
    }

    @Test
    fun qrReadsBack() {
        val link = inviteLink("ZX987Q")
        val m = qrMatrix(link)
        val scale = 4
        val w = m.width * scale; val h = m.height * scale
        val px = IntArray(w * h) { i -> if (m[(i % w) / scale, (i / w) / scale]) 0xFF000000.toInt() else -1 }
        val bitmap = BinaryBitmap(HybridBinarizer(RGBLuminanceSource(w, h, px)))
        assertEquals(link, QRCodeReader().decode(bitmap).text)
    }
}
