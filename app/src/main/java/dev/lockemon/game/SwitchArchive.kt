package dev.lockemon.game

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal sealed interface SwitchMod

// Inline structs. EnableTable has five booleans. BringItem is eight bytes aligned to four.
private const val ENABLE = 5
private const val ITEM = -8

// Read only the FlatBuffers subset used by Switch tables. Every offset is
// bounded before arithmetic. Shared vtables are legal, overlapping objects are not.
internal class SwitchArchive(data: ByteArray) {
    val buffer: ByteBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
    private val regions = java.util.TreeMap<Int, Int>()
    private val vtables = mutableSetOf<Int>()

    private fun claim(start: Int, size: Int) {
        require(start >= 0 && size > 0 && start <= buffer.limit() - size)
        val end = start + size
        require((regions.lowerEntry(end)?.value ?: 0) <= start)
        regions[start] = end
    }

    private fun pointer(pos: Int): Int {
        require(pos % 4 == 0 && pos in 0..buffer.limit() - 4)
        val offset = buffer.getInt(pos)
        require(offset in 4..buffer.limit() - pos - 4 && offset % 4 == 0)
        return pos + offset
    }

    private fun fields(pos: Int, widths: List<Int>): List<Int> {
        val delta = buffer.getInt(pos)
        require(delta in (pos - buffer.limit() + 4)..pos)
        val vt = pos - delta
        val length = buffer.getShort(vt).toInt()
        val size = buffer.getShort(vt + 2).toInt()
        require(vt % 2 == 0 && length % 2 == 0 && length in 4..4 + widths.size * 2 && size >= 4)
        if (vtables.add(vt)) claim(vt, length)
        claim(pos, size)
        val used = mutableSetOf<Int>()
        return widths.mapIndexed { i, type ->
            val width = kotlin.math.abs(type)
            val offset = if (4 + 2 * i < length) buffer.getShort(vt + 4 + 2 * i).toInt() else 0
            if (offset == 0) 0 else {
                require(offset in 4..size - width && (pos + offset) % (when (type) { ENABLE -> 1; ITEM -> 4; else -> width }) == 0)
                for (j in offset until offset + width) require(used.add(j))
                pos + offset
            }
        }
    }

    private fun rows(counts: IntRange, widths: List<Int>): List<List<Int>> {
        claim(0, 4)
        val root = fields(pointer(0), listOf(4)).single()
        require(root != 0)
        val vector = pointer(root)
        val count = buffer.getInt(vector)
        require(count in counts)
        claim(vector, 4 + count * 4)
        return List(count) { fields(pointer(vector + 4 + it * 4), widths) }
    }

    fun starters(): List<Int> {
        val widths = listOf(4,1,1,4,1,8,1,4,1,4,1,1,2,1,1,8,4,4,4,1,1,1,1,1,1,1,4,4)
        val gifts = rows(5..512, widths)
        return listOf(0 to 810, 3 to 813, 4 to 816).map { (index, species) ->
            val gift = gifts[index]
            require(gift[9] != 0 && buffer.getInt(gift[9]) == species)
            require(gift[1] == 0 || buffer.get(gift[1]).toInt() == 0)
            require(gift[8] != 0 && buffer.get(gift[8]).toInt() == 5)
            gift[9]
        }
    }
    private val strings = mutableSetOf<Int>()
    private fun stringLength(field: Int): Int {
        require(field != 0)
        val start = pointer(field)
        val length = buffer.getInt(start)
        require(length in 0..65536)
        if (strings.add(start)) {
            claim(start, 5 + length)
            require(buffer.get(start + length + 4).toInt() == 0)
        }
        return length
    }

    private val nested = mutableMapOf<Int, List<Int>>()
    private fun flags(field: Int, count: Int): Int {
        require(field != 0)
        val pos = pointer(field)
        val offsets = nested.getOrPut(pos) { fields(pos, List(count) { 1 }) }
        require(offsets.size == count)
        return mask(offsets)
    }

    private fun mask(offsets: List<Int>): Int = offsets.fold(0) { bits, pos ->
        val bit = if (pos == 0) 0 else buffer.get(pos).toInt()
        require(bit in 0..1)
        bits * 2 + bit
    }

    fun wildGroups(): List<List<Int>> {
        val widths = listOf(2,4,1,2,2,2,2,2,2,2,2,2,2,2,4,4,4,4,ENABLE,4,4,2,2,2,4,1,1,4,4,ITEM)
        val groups = linkedMapOf<Pair<Int, Int>, MutableList<Int>>()
        for (row in rows(2..8192, widths)) {
            fun short(i: Int) = if (row[i] == 0) 0 else buffer.getShort(row[i]).toInt()
            fun byte(i: Int) = if (row[i] == 0) 0 else buffer.get(row[i]).toInt()
            fun int(i: Int) = if (row[i] == 0) 0 else buffer.getInt(row[i])
            stringLength(row[14])
            stringLength(row[15])
            val story = stringLength(row[20])
            stringLength(row[27])
            require(row[18] != 0)
            val habitat = mask(List(5) { row[18] + it })
            flags(row[19], 4)
            val version = if (row[28] == 0) -1 else flags(row[28], 2)
            require(short(0) in 0..1025 && int(1) in 0..2)
            if (story != 0 || habitat == 0 || short(0) == 0 || int(1) != 0 || byte(2) != 0 ||
                short(3) !in 1..100 || short(4) !in short(3)..100 || short(21) != 0 ||
                short(22) != 0 || short(23) != 0) continue
            groups.getOrPut(habitat to version) { mutableListOf() }.add(row[0])
        }
        return groups.values.toList()
    }
}

internal fun readSwitchTable(input: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val block = ByteArray(4096)
    while (true) {
        val n = input.read(block)
        if (n == -1) break
        require(n > 0 && n <= limit - out.size())
        out.write(block, 0, n)
    }
    return out.toByteArray()
}
