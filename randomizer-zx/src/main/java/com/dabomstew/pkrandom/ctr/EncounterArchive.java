package com.dabomstew.pkrandom.ctr;

import cuecompressors.BLZCoder;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;

// Gen VII shares its encounter tables with hundreds of MiB of scenery.
// Only decode edited entries. Copy all others, including padding, directly from the base.
public final class EncounterArchive {
    private final RandomAccessFile source;
    private final long offset;
    private final ByteBuffer header;
    private final int table, alignment;
    private final Map<Integer,byte[]> changes = new HashMap<>();

    public EncounterArchive(RandomAccessFile source, RomfsFile file) throws IOException {
        this.source = source;
        offset = file.offset;
        source.seek(offset);
        byte[] prefix = new byte[36];
        source.readFully(prefix);
        ByteBuffer b = ByteBuffer.wrap(prefix).order(ByteOrder.LITTLE_ENDIAN);
        int start = b.getInt(16);
        if (b.getInt(0) != 0x47415243 || b.getShort(10) != 0x600 || start < 64 || start > 1024 * 1024)
            throw new IOException("Unexpected encounter archive");
        alignment = b.getInt(32);
        if (alignment < 1 || alignment > 4096) throw new IOException("Invalid alignment");
        header = ByteBuffer.allocate(start).order(ByteOrder.LITTLE_ENDIAN);
        source.seek(offset);
        source.readFully(header.array());
        table = 36 + header.getInt(40) + 12;
        if (size() <= 0 || table + size() * 16 + 12 != start) throw new IOException("Invalid file table");
        for (int i = 0; i < size(); i++) {
            int p = table + 16 * i;
            if (header.getInt(p) != 1 || header.getInt(p + 4) < 0 ||
                    header.getInt(p + 8) > file.size - start ||
                    header.getInt(p + 12) < 0 || header.getInt(p + 12) > header.getInt(p + 8) - header.getInt(p + 4))
                throw new IOException("Invalid entry " + i);
        }
    }

    public int size() { return header.getInt(table - 4); }

    public byte[] getFile(int i) {
        if (changes.containsKey(i)) return changes.get(i);
        int p = table + 16 * i;
        byte[] bytes = new byte[header.getInt(p + 12)];
        try {
            source.seek(offset + header.capacity() + header.getInt(p + 4));
            source.readFully(bytes);
            return bytes.length > 0 && bytes[0] == 0x11 ? new BLZCoder(null).BLZ_DecodePub(bytes, "GARC") : bytes;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void setFile(int i, byte[] bytes) { changes.put(i, bytes); }

    public void write(File destination) throws IOException {
        ByteBuffer index = ByteBuffer.wrap(header.array().clone()).order(ByteOrder.LITTLE_ENDIAN);
        byte[] buffer = new byte[128 * 1024];
        try (RandomAccessFile out = new RandomAccessFile(destination, "rw")) {
            out.setLength(0);
            out.seek(header.capacity());
            int cursor = 0, largest = 0, padded = 0;
            for (int i = 0; i < size(); i++) {
                int p = table + 16 * i;
                int start = header.getInt(p + 4);
                int span = header.getInt(p + 8) - start;
                int length = header.getInt(p + 12);
                source.seek(offset + header.capacity() + start);
                if (changes.containsKey(i)) {
                    byte[] data = changes.get(i);
                    if (length > 0 && source.readUnsignedByte() == 0x11)
                        data = new BLZCoder(null).BLZ_EncodePub(data, false, false, "GARC");
                    out.write(data);
                    length = data.length;
                    span = (length + alignment - 1) / alignment * alignment;
                    for (int n = length; n < span; n++) out.write(header.get(46));
                } else {
                    for (int left = span; left > 0;) {
                        int n = Math.min(left, buffer.length);
                        source.readFully(buffer, 0, n);
                        out.write(buffer, 0, n);
                        left -= n;
                    }
                }
                index.putInt(p + 4, cursor);
                cursor = Math.addExact(cursor, span);
                index.putInt(p + 8, cursor);
                index.putInt(p + 12, length);
                largest = Math.max(largest, length);
                padded = Math.max(padded, span);
            }
            index.putInt(20, Math.addExact(header.capacity(), cursor));
            index.putInt(24, padded);
            index.putInt(28, largest);
            index.putInt(header.capacity() - 4, cursor);
            out.seek(0);
            out.write(index.array());
        }
    }
}
