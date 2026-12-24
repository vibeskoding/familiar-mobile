import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

private const val PAGE_16_KB = 16_384L

/** `EM_AARCH64` and the like say nothing here: only 64-bit devices use pages of 16 KB. */
private const val ELF_CLASS_OFFSET = 4
private const val ELF_64_BIT: Byte = 2
private const val PROGRAM_TABLE_OFFSET = 32
private const val PROGRAM_ENTRY_SIZE_OFFSET = 54
private const val PROGRAM_COUNT_OFFSET = 56
private const val SEGMENT_ALIGNMENT_OFFSET = 48
private const val LOADED_SEGMENT = 1

private const val DIRECTORY_END = 0x06054b50
private const val DIRECTORY_END_SIZE = 22
private const val DIRECTORY_START_OFFSET = 16
private const val DIRECTORY_COUNT_OFFSET = 10
private const val CENTRAL_HEADER_SIZE = 46
private const val CENTRAL_METHOD_OFFSET = 10
private const val CENTRAL_NAME_LENGTH_OFFSET = 28
private const val CENTRAL_EXTRA_LENGTH_OFFSET = 30
private const val CENTRAL_COMMENT_LENGTH_OFFSET = 32
private const val CENTRAL_LOCAL_OFFSET = 42
private const val LOCAL_HEADER_SIZE = 30L
private const val LOCAL_NAME_LENGTH_OFFSET = 26
private const val LOCAL_EXTRA_LENGTH_OFFSET = 28
private const val STORED = 0

/** A file in an APK and where its bytes start. `java.util.zip` does not tell that place, so the directory is read here. */
internal class ZipFileEntry private constructor(val name: String, private val isStored: Boolean, private val dataAt: Long) {
    /**
     * A stored library is mapped from the APK, so it must start at a page and its segments must be aligned to one. A
     * compressed one is unpacked first, and only its segments count.
     */
    fun isAlignedTo16Kb(apk: File): Boolean {
        val elf = ZipFile(apk).use { zip -> zip.getInputStream(zip.getEntry(name)).use { it.readBytes() } }
        if (elf[ELF_CLASS_OFFSET] != ELF_64_BIT) return true
        return (!isStored || dataAt % PAGE_16_KB == 0L) && segmentAlignments(elf).all { it % PAGE_16_KB == 0L }
    }

    private fun segmentAlignments(elf: ByteArray): List<Long> {
        val bytes = ByteBuffer.wrap(elf).order(ByteOrder.LITTLE_ENDIAN)
        val table = bytes.getLong(PROGRAM_TABLE_OFFSET).toInt()
        val size = bytes.getShort(PROGRAM_ENTRY_SIZE_OFFSET).toInt()
        return (0 until bytes.getShort(PROGRAM_COUNT_OFFSET))
            .map { table + it * size }
            .filter { bytes.getInt(it) == LOADED_SEGMENT }
            .map { bytes.getLong(it + SEGMENT_ALIGNMENT_OFFSET) }
    }

    companion object {
        /** The files of [apk] in the order of its directory; an APK has no archive comment behind it. */
        fun of(apk: File): List<ZipFileEntry> = RandomAccessFile(apk, "r").use { file ->
            val end = file.read(file.length() - DIRECTORY_END_SIZE, DIRECTORY_END_SIZE)
            require(end.getInt(0) == DIRECTORY_END) { "${apk.name} is not a plain zip file" }
            var at = end.getInt(DIRECTORY_START_OFFSET).toLong()
            List(end.getShort(DIRECTORY_COUNT_OFFSET).toUShort().toInt()) {
                val header = file.read(at, CENTRAL_HEADER_SIZE)
                val nameLength = header.length(CENTRAL_NAME_LENGTH_OFFSET)
                val name = String(file.read(at + CENTRAL_HEADER_SIZE, nameLength).array())
                at += CENTRAL_HEADER_SIZE + nameLength + header.length(CENTRAL_EXTRA_LENGTH_OFFSET) +
                    header.length(CENTRAL_COMMENT_LENGTH_OFFSET)
                entry(file, name, header)
            }
        }

        private fun entry(file: RandomAccessFile, name: String, header: ByteBuffer): ZipFileEntry {
            val localAt = header.getInt(CENTRAL_LOCAL_OFFSET).toUInt().toLong()
            val local = file.read(localAt, LOCAL_HEADER_SIZE.toInt())
            val dataAt = localAt + LOCAL_HEADER_SIZE + local.length(LOCAL_NAME_LENGTH_OFFSET) +
                local.length(LOCAL_EXTRA_LENGTH_OFFSET)
            return ZipFileEntry(name, header.length(CENTRAL_METHOD_OFFSET) == STORED, dataAt)
        }

        private fun RandomAccessFile.read(at: Long, size: Int): ByteBuffer {
            val bytes = ByteArray(size)
            seek(at)
            readFully(bytes)
            return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        }

        private fun ByteBuffer.length(offset: Int): Int = getShort(offset).toUShort().toInt()
    }
}
