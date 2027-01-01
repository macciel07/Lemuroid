package com.swordfish.lemuroid.app.shared.pokemon

/** How the games hide their Pokémon: four blocks in one of 24 orders, and a stream of numbers over them. */
internal object Scramble {
    private val ORDERS =
        listOf(
            "0123", "0132", "0213", "0312", "0231", "0321", "1023", "1032", "2013", "3012", "2031", "3021",
            "1203", "1302", "2103", "3102", "2301", "3201", "1230", "1320", "2130", "3120", "2310", "3210",
        ).map { order -> order.map { it - '0' } }

    fun decryptGba(data: ByteArray) {
        maskGba(data)
        sort(data, 32, 12, (data.u32(0) % 24).toInt())
    }

    fun encryptGba(data: ByteArray) {
        shuffle(data, 32, 12, (data.u32(0) % 24).toInt())
        maskGba(data)
    }

    fun decryptDs(data: ByteArray) {
        mask(data, 8, 136, data.u16(6).toLong())
        mask(data, 136, data.size, data.u32(0))
        sort(data, 8, 32, order(data))
    }

    fun encryptDs(data: ByteArray) {
        shuffle(data, 8, 32, order(data))
        mask(data, 8, 136, data.u16(6).toLong())
        mask(data, 136, data.size, data.u32(0))
    }

    fun decrypt3ds(data: ByteArray) {
        mask(data, 8, 232, data.u32(0))
        mask(data, 232, data.size, data.u32(0))
        sort(data, 8, 56, order(data))
    }

    private fun order(data: ByteArray) = (data.u32(0) shr 13 and 31).toInt() % 24

    private fun maskGba(data: ByteArray) {
        val key = data.u32(0) xor data.u32(4)
        for (offset in 32 until 80 step 4) data.put32(offset, data.u32(offset) xor key)
    }

    private fun mask(
        data: ByteArray,
        from: Int,
        until: Int,
        seed: Long,
    ) {
        var state = seed
        for (offset in from until until step 2) {
            state = (state * 0x41C64E6DL + 0x6073L) and 0xFFFFFFFFL
            data.put16(offset, data.u16(offset) xor (state shr 16).toInt())
        }
    }

    private fun sort(
        data: ByteArray,
        start: Int,
        size: Int,
        order: Int,
    ) {
        val source = data.copyOf()
        ORDERS[order].forEachIndexed { block, from ->
            source.copyInto(data, start + block * size, start + from * size, start + (from + 1) * size)
        }
    }

    private fun shuffle(
        data: ByteArray,
        start: Int,
        size: Int,
        order: Int,
    ) {
        val source = data.copyOf()
        ORDERS[order].forEachIndexed { block, to ->
            source.copyInto(data, start + to * size, start + block * size, start + (block + 1) * size)
        }
    }
}
