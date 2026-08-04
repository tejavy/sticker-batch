package com.tejaswi.stickerbatch.data

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

/**
 * Keeps only image-decoding chunks. Source EXIF is used for visual rotation before this stage,
 * then EXIF, XMP, color profiles, comments, timestamps, and other ancillary data are discarded.
 */
object ImageMetadataStripper {
    private val webpImageChunks = setOf("VP8 ", "VP8L", "VP8X", "ALPH")
    private val pngImageChunks = setOf("IHDR", "PLTE", "IDAT", "IEND")

    fun stripWebp(bytes: ByteArray): ByteArray {
        require(bytes.size >= 12 && bytes.ascii(0, 4) == "RIFF" && bytes.ascii(8, 4) == "WEBP") {
            "Invalid WebP output"
        }
        val output = ByteArrayOutputStream(bytes.size)
        output.write("RIFF".toByteArray(StandardCharsets.US_ASCII))
        output.write(byteArrayOf(0, 0, 0, 0))
        output.write("WEBP".toByteArray(StandardCharsets.US_ASCII))

        var position = 12
        while (position + 8 <= bytes.size) {
            val type = bytes.ascii(position, 4)
            val length = bytes.readLittleEndianInt(position + 4)
            require(length >= 0 && position + 8L + length <= bytes.size) { "Invalid WebP chunk" }
            val payloadStart = position + 8
            if (type in webpImageChunks) {
                output.write(type.toByteArray(StandardCharsets.US_ASCII))
                output.writeLittleEndianInt(length)
                if (type == "VP8X" && length > 0) {
                    // Clear ICC (bit 5), EXIF (bit 3), and XMP (bit 2) declarations.
                    output.write(bytes[payloadStart].toInt() and 0xD3)
                    output.write(bytes, payloadStart + 1, length - 1)
                } else {
                    output.write(bytes, payloadStart, length)
                }
                if (length % 2 == 1) output.write(0)
            }
            position = payloadStart + length + (length % 2)
        }

        return output.toByteArray().also { clean ->
            val riffLength = clean.size - 8
            for (offset in 0..3) clean[4 + offset] = (riffLength ushr (offset * 8)).toByte()
        }
    }

    fun stripPng(bytes: ByteArray): ByteArray {
        val signature = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
        )
        require(bytes.size >= 8 && bytes.copyOfRange(0, 8).contentEquals(signature)) {
            "Invalid PNG output"
        }
        val output = ByteArrayOutputStream(bytes.size)
        output.write(signature)
        var position = 8
        var reachedEnd = false
        while (position + 12 <= bytes.size && !reachedEnd) {
            val length = bytes.readBigEndianInt(position)
            require(length >= 0 && position + 12L + length <= bytes.size) { "Invalid PNG chunk" }
            val type = bytes.ascii(position + 4, 4)
            val chunkSize = 12 + length
            if (type in pngImageChunks) output.write(bytes, position, chunkSize)
            reachedEnd = type == "IEND"
            position += chunkSize
        }
        require(reachedEnd) { "Incomplete PNG output" }
        return output.toByteArray()
    }

    private fun ByteArray.ascii(start: Int, length: Int) =
        String(this, start, length, StandardCharsets.US_ASCII)

    private fun ByteArray.readLittleEndianInt(start: Int): Int =
        (this[start].toInt() and 0xFF) or
            ((this[start + 1].toInt() and 0xFF) shl 8) or
            ((this[start + 2].toInt() and 0xFF) shl 16) or
            ((this[start + 3].toInt() and 0xFF) shl 24)

    private fun ByteArray.readBigEndianInt(start: Int): Int =
        ((this[start].toInt() and 0xFF) shl 24) or
            ((this[start + 1].toInt() and 0xFF) shl 16) or
            ((this[start + 2].toInt() and 0xFF) shl 8) or
            (this[start + 3].toInt() and 0xFF)

    private fun ByteArrayOutputStream.writeLittleEndianInt(value: Int) {
        write(value and 0xFF)
        write((value ushr 8) and 0xFF)
        write((value ushr 16) and 0xFF)
        write((value ushr 24) and 0xFF)
    }
}
