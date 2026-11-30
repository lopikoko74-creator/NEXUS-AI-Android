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

    @Test
    fun allowsFinalChunkSmallerThanOldFixedReserve() {
        assertTrue(ModelStorage.hasSpaceForChunk(5L * 1024L * 1024L, 4 * 1024 * 1024))
    }

    @Test
    fun rejectsChunkLargerThanAvailableSpace() {
        assertFalse(ModelStorage.hasSpaceForChunk(1024L, 2048))
    }

    @Test
    fun acceptsZeroByteChunkAtEndOfStream() {
        assertTrue(ModelStorage.hasSpaceForChunk(0L, 0))
    }

    @Test
    fun acceptsUnknownSourceSize() {
        assertTrue(ModelStorage.matchesExpectedSize(-1L, 1234L))
        assertTrue(ModelStorage.matchesExpectedSize(0L, 1234L))
    }

    @Test
    fun requiresCopiedSizeToMatchKnownSourceSize() {
        assertTrue(ModelStorage.matchesExpectedSize(1234L, 1234L))
        assertFalse(ModelStorage.matchesExpectedSize(1234L, 1233L))
        assertFalse(ModelStorage.matchesExpectedSize(1234L, 1235L))
    }
}