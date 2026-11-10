package io.github.kurdojotaro.picadoosh.feature.ai

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

class VectorIndexFormatException(message: String) : Exception(message)

class AtomicVectorIndexFile(
    private val file: File,
    override val vectorSpaceId: String,
    override val dimension: Int,
) : VectorIndexStore {
    init {
        require(vectorSpaceId.isNotBlank() && vectorSpaceId.length <= MAX_SHORT_TEXT) {
            "vectorSpaceId is outside the accepted range"
        }
        require(dimension in 8..MAX_DIMENSION) { "dimension is outside the accepted range" }
    }

    @Synchronized
    override fun loadAll(): List<VectorIndexEntry> {
        if (!file.exists()) return emptyList()
        if (!file.isFile || file.length() !in MIN_FILE_SIZE..MAX_FILE_SIZE) {
            throw VectorIndexFormatException("Index file size is invalid")
        }
        val complete = file.readBytes()
        val payloadSize = complete.size - SHA256_BYTES
        if (payloadSize <= 0) throw VectorIndexFormatException("Index checksum is missing")
        val payload = complete.copyOfRange(0, payloadSize)
        val expectedDigest = complete.copyOfRange(payloadSize, complete.size)
        val actualDigest = MessageDigest.getInstance("SHA-256").digest(payload)
        if (!MessageDigest.isEqual(expectedDigest, actualDigest)) {
            throw VectorIndexFormatException("Index checksum does not match")
        }
        try {
            DataInputStream(ByteArrayInputStream(payload)).use { input ->
                val magic = ByteArray(MAGIC.size).also(input::readFully)
                if (!magic.contentEquals(MAGIC)) throw VectorIndexFormatException("Unknown index magic")
                if (input.readInt() != FORMAT_VERSION) {
                    throw VectorIndexFormatException("Unknown index format version")
                }
                if (input.readBoundedText(MAX_SHORT_TEXT) != vectorSpaceId) {
                    throw VectorIndexFormatException("Index vector space does not match")
                }
                if (input.readInt() != dimension) {
                    throw VectorIndexFormatException("Index dimension does not match")
                }
                val count = input.readInt()
                if (count !in 0..MAX_ENTRIES) throw VectorIndexFormatException("Invalid entry count")
                val entries = ArrayList<VectorIndexEntry>(count)
                val stableKeys = hashSetOf<String>()
                repeat(count) {
                    val identity = MediaIndexIdentity(
                        contentUri = input.readBoundedText(MAX_URI_TEXT),
                        volumeName = input.readBoundedText(MAX_SHORT_TEXT),
                        mediaStoreId = input.readLong(),
                        modifiedEpochSeconds = input.readLong(),
                        sizeBytes = input.readLong(),
                    )
                    if (!stableKeys.add(identity.stableKey)) {
                        throw VectorIndexFormatException("Duplicate media identity")
                    }
                    val values = FloatArray(dimension) { input.readFloat() }
                    entries += VectorIndexEntry(
                        identity = identity,
                        vectorSpaceId = vectorSpaceId,
                        vector = EmbeddingVector.checked(values, dimension, VectorNormalization.L2),
                    )
                }
                if (input.available() != 0) throw VectorIndexFormatException("Unexpected trailing data")
                return entries
            }
        } catch (error: VectorIndexFormatException) {
            throw error
        } catch (error: Exception) {
            throw VectorIndexFormatException("Index cannot be decoded: ${error.javaClass.simpleName}")
        }
    }

    @Synchronized
    override fun replaceBatch(entries: List<VectorIndexEntry>): Int {
        require(entries.isNotEmpty()) { "An index checkpoint must not be empty" }
        entries.forEach(::validate)
        require(entries.map { it.identity.stableKey }.distinct().size == entries.size) {
            "An index checkpoint must contain unique media identities"
        }
        val existingByKey = loadAll().associateByTo(linkedMapOf()) { it.identity.stableKey }
        entries.forEach { entry -> existingByKey[entry.identity.stableKey] = entry }
        persist(existingByKey.values.toList())
        return existingByKey.size
    }

    @Synchronized
    override fun remove(stableKey: String) {
        val entries = loadAll().associateByTo(linkedMapOf()) { it.identity.stableKey }
        if (entries.remove(stableKey) != null) persist(entries.values.toList())
    }

    private fun persist(entries: List<VectorIndexEntry>) {
        require(entries.size <= MAX_ENTRIES) { "Index entry limit exceeded" }
        entries.forEach(::validate)
        val payload = ByteArrayOutputStream().use { bytes ->
            DataOutputStream(bytes).use { output ->
                output.write(MAGIC)
                output.writeInt(FORMAT_VERSION)
                output.writeBoundedText(vectorSpaceId, MAX_SHORT_TEXT)
                output.writeInt(dimension)
                output.writeInt(entries.size)
                entries.sortedBy { it.identity.stableKey }.forEach { entry ->
                    output.writeBoundedText(entry.identity.contentUri, MAX_URI_TEXT)
                    output.writeBoundedText(entry.identity.volumeName, MAX_SHORT_TEXT)
                    output.writeLong(entry.identity.mediaStoreId)
                    output.writeLong(entry.identity.modifiedEpochSeconds)
                    output.writeLong(entry.identity.sizeBytes)
                    entry.vector.copyValues().forEach(output::writeFloat)
                }
            }
            bytes.toByteArray()
        }
        require(payload.size.toLong() + SHA256_BYTES <= MAX_FILE_SIZE) { "Index file limit exceeded" }
        val digest = MessageDigest.getInstance("SHA-256").digest(payload)
        val parent = file.absoluteFile.parentFile
            ?: throw IllegalArgumentException("Index file must have a parent directory")
        check(parent.exists() || parent.mkdirs()) { "Index directory could not be created" }
        val staging = File(parent, ".${file.name}.partial")
        FileOutputStream(staging).use { stream ->
            stream.write(payload)
            stream.write(digest)
            stream.fd.sync()
        }
        java.nio.file.Files.move(
            staging.toPath(),
            file.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING,
        )
    }

    private fun validate(entry: VectorIndexEntry) {
        require(entry.vectorSpaceId == vectorSpaceId) { "Vector spaces must not be mixed" }
        require(entry.vector.dimension == dimension) { "Entry dimension does not match" }
    }

    private fun DataInputStream.readBoundedText(maxBytes: Int): String {
        val byteCount = readInt()
        if (byteCount !in 1..maxBytes) throw VectorIndexFormatException("Invalid text length")
        return ByteArray(byteCount).also(::readFully).toString(Charsets.UTF_8)
    }

    private fun DataOutputStream.writeBoundedText(value: String, maxBytes: Int) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.size in 1..maxBytes) { "Text is outside the accepted range" }
        writeInt(bytes.size)
        write(bytes)
    }

    private companion object {
        val MAGIC = "PICAIIDX".toByteArray(Charsets.US_ASCII)
        const val FORMAT_VERSION = 1
        const val SHA256_BYTES = 32
        const val MIN_FILE_SIZE = 8L + 4 + 4 + 1 + 4 + 4 + SHA256_BYTES
        const val MAX_FILE_SIZE = 64L * 1024L * 1024L
        const val MAX_ENTRIES = 10_000
        const val MAX_DIMENSION = 4_096
        const val MAX_SHORT_TEXT = 256
        const val MAX_URI_TEXT = 4_096
    }
}
