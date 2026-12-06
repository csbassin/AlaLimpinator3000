package org.see.security; // ajuste para o pacote do seu projeto

import org.see.config.StaticConfigObjects;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.DosFileAttributeView;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

public class KeyGen {

    private static final String KEY_FILE_NAME = "master.key";
    private static final int AES_KEY_SIZE_BITS = 256; // 32 bytes

    /**
     * Carrega a chave-mestra existente na pasta oculta da home do usuário.
     * Se ainda não existir (primeira execução), gera uma nova, salva e retorna.
     */
    public static byte[] getOrCreateMasterKey() throws IOException {
        Path keyFilePath = getKeyFilePath();

        if (Files.exists(keyFilePath)) {
            byte[] key = Files.readAllBytes(keyFilePath);
            if (key.length == 32) {
                return key;
            }
            throw new IOException("Arquivo de chave corrompido ou tamanho inválido em: " + keyFilePath);
        }

        // Primeira execução: gera e salva
        byte[] newKey = generateNewAes256Key();
        saveKeyToHiddenDir(keyFilePath, newKey);
        return newKey;
    }

    /**
     * Gera 32 bytes criptograficamente seguros para AES-256.
     */
    public static byte[] generateNewAes256Key() {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(AES_KEY_SIZE_BITS);
            SecretKey secretKey = keyGen.generateKey();
            return secretKey.getEncoded();
        } catch (NoSuchAlgorithmException e) {
            // AES-256 é obrigatório em toda JVM moderna
            throw new IllegalStateException("Algoritmo AES não suportado nesta JVM", e);
        }
    }

    /**
     * Exporta a chave atual em Base64 (44 caracteres) para o usuário guardar
     * caso precise formatar o PC ou migrar para outra máquina.
     */
    public static String exportKeyAsBase64() throws IOException {
        byte[] key = getOrCreateMasterKey();
        return Base64.getEncoder().encodeToString(key);
    }

    /**
     * Importa uma chave (em Base64) de outra máquina e sobrescreve o arquivo local.
     */
    public static void importKeyFromBase64(String base64Key) throws IOException {
        byte[] decodedKey;
        try {
            decodedKey = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException e) {
            throw new IOException("Formato de chave Base64 inválido.", e);
        }

        if (decodedKey.length != 32) {
            throw new IOException("A chave importada precisa ter 32 bytes (AES-256).");
        }

        saveKeyToHiddenDir(getKeyFilePath(), decodedKey);
    }

    private static Path getKeyFilePath() {
        // Usa a constante do seu projeto
        Path hiddenDir = Paths.get(StaticConfigObjects.HOME_DIR, StaticConfigObjects.HIDDEN_FOLDER_NAME);
        return hiddenDir.resolve(KEY_FILE_NAME);
    }

    private static void saveKeyToHiddenDir(Path keyFilePath, byte[] keyBytes) throws IOException {
        Path hiddenDir = keyFilePath.getParent();

        if (!Files.exists(hiddenDir)) {
            Files.createDirectories(hiddenDir);
            hideDirectory(hiddenDir);
        }

        Files.write(
                keyFilePath,
                keyBytes,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.WRITE
        );

        restrictFilePermissions(keyFilePath);
    }

    /**
     * Garante que a pasta fique oculta tanto no Linux/macOS (ponto no início)
     * quanto no Windows (atributo dos:hidden).
     */
    private static void hideDirectory(Path dir) {
        try {
            DosFileAttributeView dosView = Files.getFileAttributeView(
                    dir, DosFileAttributeView.class, LinkOption.NOFOLLOW_LINKS
            );
            if (dosView != null) {
                dosView.setHidden(true);
            }
        } catch (Exception ignored) {
            // Ignora em sistemas que não suportam atributos DOS (Linux/macOS já ocultam pelo '.')
        }
    }

    /**
     * No Linux/macOS, restringe a leitura/escrita apenas ao dono do arquivo (chmod 600).
     */
    private static void restrictFilePermissions(Path file) {
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException | IOException ignored) {
            // Windows não usa POSIX; a pasta do usuário já é isolada pelo perfil do Windows
        }
    }
}

