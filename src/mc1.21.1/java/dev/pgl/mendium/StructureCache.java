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

/** Estruturas já convertidas pelo DataFixer, em disco. A chave é o conteúdo, então mudar o datapack gera outra entrada. */
public final class StructureCache {
    private static final Path ROOT = Paths.get("cache", Config.MOD_ID, "estruturas");
    private static volatile Path dir;

    public static CompoundTag get(CompoundTag old, int currentVersion, Supplier<CompoundTag> convert) {
        Path file;
        try {
            file = dir(currentVersion).resolve(hash(old) + ".nbt");
        } catch (IOException | RuntimeException e) {
            Config.LOGGER.warn("[{}] cache de estruturas indisponível", Config.MOD_ID, e);
            return convert.get();
        }
        if (Files.exists(file)) {
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
                CompoundTag cached = NbtIo.read(in);
                if (Config.LOG) Config.LOGGER.info("[{}] estrutura {} lida do cache", Config.MOD_ID, file.getFileName());
                return cached;
            } catch (IOException | RuntimeException e) {
                Config.LOGGER.warn("[{}] entrada {} do cache está corrompida, convertendo de novo", Config.MOD_ID, file.getFileName(), e);
            }
        }
        long start = System.nanoTime();
        CompoundTag converted = convert.get();
        if (Config.LOG) Config.LOGGER.info("[{}] estrutura {} convertida em {} ms", Config.MOD_ID, file.getFileName(), (System.nanoTime() - start) / 1_000_000);
        try {
            save(file, converted);
        } catch (IOException | RuntimeException e) {
            Config.LOGGER.warn("[{}] não consegui guardar {} no cache", Config.MOD_ID, file.getFileName(), e);
        }
        return converted;
    }

    private static void save(Path file, CompoundTag tag) throws IOException {
        // Várias threads de worldgen podem gravar a mesma estrutura: cada uma no seu temporário, e troca atômica.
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

    /** Mods podem registrar conversores próprios, então trocar, atualizar ou remover um mod começa um cache novo. */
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
