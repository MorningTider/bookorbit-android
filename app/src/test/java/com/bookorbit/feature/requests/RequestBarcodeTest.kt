package com.bookorbit.feature.requests

import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.oned.EAN13Writer
import org.junit.Assert.*
import org.junit.Test

class RequestBarcodeTest {
    @Test
    fun generatedBookBarcodeDecodesAndPassesIsbnValidation() {
        val code = "9780306406157"
        val matrix = EAN13Writer().encode(code, BarcodeFormat.EAN_13, 600, 200)
        val pixels =
            IntArray(matrix.width * matrix.height) { index ->
                if (matrix[index % matrix.width, index / matrix.width]) 0xff000000.toInt()
                else 0xffffffff.toInt()
            }
        val result =
            MultiFormatReader()
                .decode(
                    BinaryBitmap(
                        HybridBinarizer(RGBLuminanceSource(matrix.width, matrix.height, pixels))
                    )
                )
        assertEquals(code, scannedBookIsbn(result.text))
        assertEquals(code, scannedBookIsbn("978-0-306-40615-7"))
    }

    @Test
    fun nonBookProductsInvalidChecksumsAndCancellationAreRejected() {
        listOf(null, "", "4006381333931", "9780306406158", "https://example.com", "080442957X")
            .forEach { assertNull(scannedBookIsbn(it)) }
    }
}
