package ai.nexus.mobile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStorageTest {
    @Test
    fun acceptsValidGgufMagicHeader() {
        assertTrue(ModelStorage.hasGgufMagic("GGUF".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun rejectsNonGgufHeader() {
        assertFalse(ModelStorage.hasGgufMagic("GGML".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun rejectsTruncatedHeader() {
        assertFalse(ModelStorage.hasGgufMagic(byteArrayOf('G'.code.toByte(), 'G'.code.toByte())))
    }

    @Test
    fun acceptsHeaderWithTrailingBytes() {
        assertTrue(ModelStorage.hasGgufMagic(byteArrayOf(
            'G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte(), 0
        )))
    }
}
