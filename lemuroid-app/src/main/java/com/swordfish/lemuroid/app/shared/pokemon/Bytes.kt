package com.swordfish.lemuroid.app.shared.pokemon

internal fun ByteArray.u8(offset: Int): Int = this[offset].toInt() and 0xFF

internal fun ByteArray.u16(offset: Int): Int = u8(offset) or (u8(offset + 1) shl 8)

internal fun ByteArray.u32(offset: Int): Long = u16(offset).toLong() or (u16(offset + 2).toLong() shl 16)

internal fun ByteArray.big16(offset: Int): Int = (u8(offset) shl 8) or u8(offset + 1)

internal fun ByteArray.put8(
    offset: Int,
    value: Int,
) {
    this[offset] = value.toByte()
}

internal fun ByteArray.put16(
    offset: Int,
    value: Int,
) {
    put8(offset, value)
    put8(offset + 1, value shr 8)
}

internal fun ByteArray.put32(
    offset: Int,
    value: Long,
) {
    put16(offset, value.toInt())
    put16(offset + 2, (value shr 16).toInt())
}

internal fun ByteArray.putBig16(
    offset: Int,
    value: Int,
) {
    put8(offset, value shr 8)
    put8(offset + 1, value)
}

internal fun ByteArray.bit(
    offset: Int,
    index: Int,
): Boolean = (u8(offset + (index shr 3)) shr (index and 7)) and 1 == 1

internal fun ByteArray.setBit(
    offset: Int,
    index: Int,
) {
    val at = offset + (index shr 3)
    put8(at, u8(at) or (1 shl (index and 7)))
}

internal fun ByteArray.countBits(
    offset: Int,
    count: Int,
): Int = (0 until count).count { bit(offset, it) }

internal fun ByteArray.sumOfWords(range: IntRange): Int = range.step(2).sumOf { u16(it) } and 0xFFFF

/** CRC16-CCITT, what the DS and 3DS games protect their saves with. */
internal fun ByteArray.crc16(
    offset: Int,
    length: Int,
): Int {
    var crc = 0xFFFF
    for (index in offset until offset + length) {
        crc = crc xor (u8(index) shl 8)
        repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
        crc = crc and 0xFFFF
    }
    return crc
}
