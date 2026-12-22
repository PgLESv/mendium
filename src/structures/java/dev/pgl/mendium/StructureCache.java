package dev.pgl.mendium;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Structures already converted by the DataFixer, on disk. Keyed by content, so changing a datapack makes a new entry. */
public final class StructureCache {
    private static final Path ROOT = Paths.get("cache", Config.MOD_ID, "structures");
    private static volatile Path dir;

    public static CompoundTag get(CompoundTag old, int currentVersion, Supplier<CompoundTag> convert) {
        Path file;
        try {
            file = dir(currentVersion).resolve(hash(old) + ".nbt");
        } catch (IOException | RuntimeException e) {
            Config.LOGGER.warn("[{}] structure cache unavailable", Config.MOD_ID, e);
            return convert.get();
        }
        if (Files.exists(file)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
                CompoundTag cached = NbtIo.read(in);
                if (Config.LOG) Config.LOGGER.info("[{}] structure {} read from cache", Config.MOD_ID, file.getFileName());
                return cached;
            } catch (IOException | RuntimeException e) {
                Config.LOGGER.warn("[{}] cache entry {} is corrupt, converting again", Config.MOD_ID, file.getFileName(), e);
            }
        }
        long start = System.nanoTime();
        CompoundTag converted = convert.get();
        if (Config.LOG) Config.LOGGER.info("[{}] structure {} converted in {} ms", Config.MOD_ID, file.getFileName(), (System.nanoTime() - start) / 1_000_000);
        try {
            save(file, converted);
        } catch (IOException | RuntimeException e) {
            Config.LOGGER.warn("[{}] could not cache {}", Config.MOD_ID, file.getFileName(), e);
        }
        return converted;
    }

    private static void save(Path file, CompoundTag tag) throws IOException {
        // Several worldgen threads may save the same structure: one temporary file each, then an atomic swap.
        Path tmp = Files.createTempFile(file.getParent(), "tmp", null);
        try {
            try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                NbtIo.write(tag, out);
            }
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static String hash(CompoundTag tag) throws IOException {
        MessageDigest digest = sha1();
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest)))) {
            NbtIo.write(tag, out);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    /** Mods can register their own converters, so adding, updating or removing a mod starts a new cache. */
    private static synchronized Path dir(int currentVersion) throws IOException {
        if (dir != null) return dir;
        MessageDigest digest = sha1();
        Path mods = Paths.get("mods");
        if (Files.isDirectory(mods)) {
            try (Stream<Path> files = Files.list(mods)) {
                for (Path p : files.sorted().toList()) {
                    digest.update((p.getFileName() + ":" + Files.size(p) + "\n").getBytes(StandardCharsets.UTF_8));
                }
            }
        }
        Path current = ROOT.resolve(currentVersion + "-" + HexFormat.of().formatHex(digest.digest(), 0, 8));
        Files.createDirectories(current);
        List<Path> stale;
        try (Stream<Path> all = Files.list(ROOT)) {
            stale = all.filter(p -> !p.equals(current)).toList();
        }
        for (Path old : stale) {
            try (Stream<Path> files = Files.list(old)) {
                for (Path p : files.toList()) Files.delete(p);
            }
            Files.delete(old);
        }
        return dir = current;
    }

    private static MessageDigest sha1() {
        try {
            return MessageDigest.getInstance("SHA-1");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
