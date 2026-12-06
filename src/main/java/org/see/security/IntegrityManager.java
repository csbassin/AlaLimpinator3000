package org.see.security;

import org.see.config.StaticConfigObjects;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class IntegrityManager {

    private static final String MANIFEST_FILE_NAME = "integrity.manifest";

    // Cache em memória (lido apenas uma vez do disco)
    private static final Map<String, String> MANIFEST_CACHE = new ConcurrentHashMap<>();

    // Fila única em thread separada (daemon) para persistir o manifesto sem travar o app
    private static final ExecutorService DISK_WRITER_THREAD = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "IntegrityManifestWriterThread");
        t.setDaemon(true);
        return t;
    });

    static {
        loadManifestIntoMemory();
    }

    private static Path getManifestPath() {
        return Paths.get(StaticConfigObjects.HOME_DIR, StaticConfigObjects.HIDDEN_FOLDER_NAME, MANIFEST_FILE_NAME);
    }

    /**
     * Carrega o manifesto do disco para a memória uma única vez na inicialização.
     */
    private static void loadManifestIntoMemory() {
        Path path = getManifestPath();
        if (!Files.exists(path)) {
            return;
        }
        try {
            for (String line : Files.readAllLines(path)) {
                String[] parts = line.split("=", 2);
                if (parts.length == 2) {
                    MANIFEST_CACHE.put(parts[0].trim(), parts[1].trim());
                }
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError("Falha ao carregar integrity.manifest: " + e.getMessage());
        }
    }

    /**
     * Atualiza o SHA-256 na memória imediatamente e agenda a gravação no disco em thread separada.
     */
    public static void updateFileHash(File targetFile) throws IOException {
        if (targetFile == null || !targetFile.exists()) return;

        String newHash = computeSha256(targetFile.toPath());
        MANIFEST_CACHE.put(targetFile.getName(), newHash);

        // Tira um snapshot imutável do mapa atual para a thread gravar com segurança
        Map<String, String> snapshot = new LinkedHashMap<>(MANIFEST_CACHE);
        DISK_WRITER_THREAD.submit(() -> saveSnapshotToDisk(snapshot));
    }

    /**
     * Verifica em memória (O(1)) se o arquivo está registrado como criptografado.
     */
    public static boolean isRegistered(File targetFile) {
        return targetFile != null && MANIFEST_CACHE.containsKey(targetFile.getName());
    }

    /**
     * Compara o SHA-256 atual do arquivo no disco com o hash esperado na memória.
     */
    public static boolean isFileIntact(File targetFile) throws IOException {
        if (targetFile == null || !targetFile.exists()) {
            return false;
        }
        String expectedHash = MANIFEST_CACHE.get(targetFile.getName());
        if (expectedHash == null) {
            return false;
        }
        String actualHash = computeSha256(targetFile.toPath());
        return expectedHash.equalsIgnoreCase(actualHash);
    }

    private static void saveSnapshotToDisk(Map<String, String> snapshot) {
        try {
            Path path = getManifestPath();
            if (path.getParent() != null && !Files.exists(path.getParent())) {
                Files.createDirectories(path.getParent());
            }

            List<String> lines = new ArrayList<>();
            for (Map.Entry<String, String> entry : snapshot.entrySet()) {
                lines.add(entry.getKey() + "=" + entry.getValue());
            }

            // Grava em .tmp e move atomicamente para evitar corrupção se o app fechar no meio
            Path tempPath = path.resolveSibling(MANIFEST_FILE_NAME + ".tmp");
            Files.write(tempPath, lines, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            Files.move(tempPath, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);

            try {
                Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"));
            } catch (UnsupportedOperationException | IOException ignored) {}

        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static String computeSha256(Path file) throws IOException {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream is = Files.newInputStream(file);
                 DigestInputStream dis = new DigestInputStream(is, digest)) {
                byte[] buffer = new byte[8192];
                while (dis.read(buffer) != -1) {
                    // Alimenta o SHA-256 em blocos de 8KB
                }
            }
            byte[] hashBytes = digest.digest();
            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IOException("Erro ao calcular SHA-256 de " + file, e);
        }
    }
}
