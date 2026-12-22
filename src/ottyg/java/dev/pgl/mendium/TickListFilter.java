package dev.pgl.mendium;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInput;
import java.io.DataInputStream;
import java.io.DataOutput;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Streams a chunk's NBT, dropping duplicate positions from the scheduled random tick lists
 * of Oh The Trees You'll Grow / CorgiLib. Never builds the NBT tree, so it copes with multi-GB chunks.
 */
public final class TickListFilter {
    static final Set<String> OWNERS = Set.of("ohthetreesyoullgrow", "corgilib");
    static final Set<String> LISTS = Set.of("scheduled_random_ticks_v2", "scheduled_random_ticks");

    /** One-character names (X, Y, Z...) without allocating a String per list entry. */
    private static final String[] ONE_CHAR = new String[128];

    static {
        for (int i = 0; i < ONE_CHAR.length; i++) ONE_CHAR[i] = String.valueOf((char) i);
    }

    private static final int CTX_NORMAL = 0, CTX_ROOT = 1, CTX_OWNER = 2, CTX_ELEMENT = 3;

    private final DataInput in;
    private final byte[] buf = new byte[8192];
    private long removed;
    private final int[] xyz = new int[3];
    private int xyzMask;

    private TickListFilter(DataInput in) {
        this.in = in;
    }

    /** A BAOS that becomes an InputStream without copying its array. */
    private static final class Buffer extends ByteArrayOutputStream {
        Buffer() {
            super(64 * 1024);
        }

        DataInputStream toInput() {
            return new DataInputStream(new ByteArrayInputStream(buf, 0, count));
        }
    }

    /** Runs the chunk read from disk through the filter and returns clean NBT, ready for the game. */
    public static DataInputStream filterChunk(DataInputStream raw, Object pos) throws IOException {
        Buffer filtered = new Buffer();
        long removed;
        // buffered: the disk stream is an Inflater, and reading it byte by byte is expensive
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(raw, 64 * 1024))) {
            removed = filter(in, new DataOutputStream(filtered));
        }
        if (removed > 0 && Config.LOG) {
            Config.LOGGER.info("[{}] chunk {}: {} duplicate random ticks removed on load", Config.MOD_ID, pos, removed);
        }
        return filtered.toInput();
    }

    /** Copies NBT from {@code in} to {@code out}; returns how many duplicate entries were removed. */
    public static long filter(DataInput in, DataOutput out) throws IOException {
        TickListFilter f = new TickListFilter(in);
        byte type = in.readByte();
        out.writeByte(type);
        if (type != 0) {
            f.name(out, false);
            f.payload(type, out, CTX_ROOT);
        }
        return f.removed;
    }

    private void copy(DataOutput out, long n) throws IOException {
        while (n > 0) {
            int c = (int) Math.min(n, buf.length);
            in.readFully(buf, 0, c);
            out.write(buf, 0, c);
            n -= c;
        }
    }

    private String name(DataOutput out, boolean decode) throws IOException {
        int n = in.readUnsignedShort();
        out.writeShort(n);
        if (decode && n == 1) {
            int c = in.readUnsignedByte();
            out.writeByte(c);
            return c < 128 ? ONE_CHAR[c] : "";
        }
        if (!decode) {
            copy(out, n);
            return null;
        }
        byte[] b = new byte[n];
        in.readFully(b);
        out.write(b);
        return new String(b, StandardCharsets.UTF_8); // only compared with ASCII names
    }

    private void payload(int t, DataOutput out, int ctx) throws IOException {
        switch (t) {
            case 1 -> out.writeByte(in.readByte());
            case 2 -> out.writeShort(in.readShort());
            case 3 -> out.writeInt(in.readInt());
            case 4 -> out.writeLong(in.readLong());
            case 5 -> out.writeInt(in.readInt());
            case 6 -> out.writeLong(in.readLong());
            case 7, 11, 12 -> {
                int n = in.readInt();
                out.writeInt(n);
                copy(out, (long) n * (t == 7 ? 1 : t == 11 ? 4 : 8));
            }
            case 8 -> copy(out, writeLen(out, in.readUnsignedShort()));
            case 9 -> {
                byte et = in.readByte();
                int n = in.readInt();
                out.writeByte(et);
                out.writeInt(n);
                for (int i = 0; i < n; i++) payload(et, out, CTX_NORMAL);
            }
            case 10 -> compound(out, ctx);
            default -> throw new IOException("Unknown NBT tag: " + t);
        }
    }

    private int writeLen(DataOutput out, int n) throws IOException {
        out.writeShort(n);
        return n;
    }

    private void compound(DataOutput out, int ctx) throws IOException {
        byte t;
        while ((t = in.readByte()) != 0) {
            out.writeByte(t);
            String name = name(out, ctx != CTX_NORMAL);
            if (ctx == CTX_ROOT && t == 10 && OWNERS.contains(name)) {
                payload(t, out, CTX_OWNER);
            } else if (ctx == CTX_OWNER && t == 9 && LISTS.contains(name)) {
                dedupeList(out);
            } else if (ctx == CTX_ELEMENT && t == 3 && name.length() == 1 && "XYZ".contains(name)) {
                int v = in.readInt();
                out.writeInt(v);
                int i = name.charAt(0) - 'X';
                xyz[i] = v;
                xyzMask |= 1 << i;
            } else {
                payload(t, out, CTX_NORMAL);
            }
        }
        out.writeByte(0);
    }

    private void dedupeList(DataOutput out) throws IOException {
        byte et = in.readByte();
        int n = in.readInt();
        if (et != 10) { // unexpected format: copy untouched
            out.writeByte(et);
            out.writeInt(n);
            for (int i = 0; i < n; i++) payload(et, out, CTX_NORMAL);
            return;
        }
        LongOpenHashSet seen = new LongOpenHashSet();
        ByteArrayOutputStream kept = new ByteArrayOutputStream();
        ByteArrayOutputStream one = new ByteArrayOutputStream(64);
        DataOutputStream oneOut = new DataOutputStream(one);
        int count = 0;
        for (int i = 0; i < n; i++) {
            one.reset();
            xyzMask = 0;
            compound(oneOut, CTX_ELEMENT);
            // entries without a full X/Y/Z are kept as they are
            if (xyzMask != 7 || seen.add(BlockPos.asLong(xyz[0], xyz[1], xyz[2]))) {
                one.writeTo(kept);
                count++;
            }
        }
        removed += n - count;
        out.writeByte(et);
        out.writeInt(count);
        out.write(kept.toByteArray());
    }
}
