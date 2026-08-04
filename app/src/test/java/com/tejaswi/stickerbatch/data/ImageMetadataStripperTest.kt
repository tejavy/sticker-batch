package com.tejaswi.stickerbatch.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.CRC32

class ImageMetadataStripperTest {
    @Test
    fun webpRemovesAllNonImageChunksAndClearsMetadataFlags() {
        val source = webp(
            chunk("VP8X", byteArrayOf(0x3C) + ByteArray(9)),
            chunk("ICCP", "profile".bytes()),
            chunk("EXIF", "gps and camera".bytes()),
            chunk("XMP ", "timestamp".bytes()),
            chunk("VP8 ", byteArrayOf(1, 2, 3, 4))
        )

        val clean = ImageMetadataStripper.stripWebp(source)
        val text = String(clean, StandardCharsets.ISO_8859_1)

        assertTrue(text.contains("VP8X"))
        assertTrue(text.contains("VP8 "))
        assertFalse(text.contains("ICCP"))
        assertFalse(text.contains("EXIF"))
        assertFalse(text.contains("XMP "))
        assertEquals(0x10, clean[20].toInt() and 0xFF) // Alpha remains; metadata flags do not.
        assertEquals(clean.size - 8, clean.littleEndianInt(4))
    }

    @Test
    fun pngKeepsOnlyCriticalPixelChunks() {
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        val source = ByteArrayOutputStream().apply {
            write(signature)
            write(pngChunk("IHDR", ByteArray(13)))
            write(pngChunk("eXIf", "location".bytes()))
            write(pngChunk("tEXt", "comment".bytes()))
            write(pngChunk("iCCP", "profile".bytes()))
            write(pngChunk("IDAT", byteArrayOf(1, 2, 3)))
            write(pngChunk("IEND", byteArrayOf()))
        }.toByteArray()

        val clean = ImageMetadataStripper.stripPng(source)
        val text = String(clean, StandardCharsets.ISO_8859_1)

        assertTrue(text.contains("IHDR"))
        assertTrue(text.contains("IDAT"))
        assertTrue(text.contains("IEND"))
        assertFalse(text.contains("eXIf"))
        assertFalse(text.contains("tEXt"))
        assertFalse(text.contains("iCCP"))
    }

    private fun webp(vararg chunks: ByteArray): ByteArray {
        val body = ByteArrayOutputStream().apply {
            write("WEBP".bytes())
            chunks.forEach(::write)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write("RIFF".bytes())
            writeLittleEndian(body.size)
            write(body)
        }.toByteArray()
    }

    private fun chunk(type: String, payload: ByteArray) = ByteArrayOutputStream().apply {
        write(type.bytes())
        writeLittleEndian(payload.size)
        write(payload)
        if (payload.size % 2 == 1) write(0)
    }.toByteArray()

    private fun pngChunk(type: String, payload: ByteArray): ByteArray {
        val typeBytes = type.bytes()
        val crc = CRC32().apply {
            update(typeBytes)
            update(payload)
        }.value.toInt()
        return ByteArrayOutputStream().apply {
            writeBigEndian(payload.size)
            write(typeBytes)
            write(payload)
            writeBigEndian(crc)
        }.toByteArray()
    }

    private fun String.bytes() = toByteArray(StandardCharsets.US_ASCII)

    private fun ByteArrayOutputStream.writeLittleEndian(value: Int) {
        repeat(4) { write((value ushr (it * 8)) and 0xFF) }
    }

    private fun ByteArrayOutputStream.writeBigEndian(value: Int) {
        for (offset in 3 downTo 0) write((value ushr (offset * 8)) and 0xFF)
    }

    private fun ByteArray.littleEndianInt(start: Int) =
        (this[start].toInt() and 0xFF) or
            ((this[start + 1].toInt() and 0xFF) shl 8) or
            ((this[start + 2].toInt() and 0xFF) shl 16) or
            ((this[start + 3].toInt() and 0xFF) shl 24)
}
