package org.see.repository.reader;

import org.see.config.StaticConfigObjects;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.*;

public class BinFileReader {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128; // 16 bytes
    public static final int CRYPTO_OVERHEAD = GCM_IV_LENGTH + (GCM_TAG_LENGTH / 8); // +28 bytes

    private final SecretKey secretKey;
    private final int plainRecordSize; // Tamanho original do registro (ex: Morador.getMoradorSizeInBytes())
    private ByteBuffer recordBuffer;

    private RandomAccessFile raf;

    public BinFileReader(File file, int plainRecordSize) throws FileNotFoundException {
        this.raf = new RandomAccessFile(file, "r");
        this.secretKey = new SecretKeySpec(StaticConfigObjects.MASTER_KEY, "AES");
        this.plainRecordSize = plainRecordSize;
    }
    public void setCursor(long cursor) throws IOException {
        raf.seek(cursor);
        int encryptedRecordSize = plainRecordSize + CRYPTO_OVERHEAD;
        byte[] encryptedBlock = new byte[encryptedRecordSize];
        raf.readFully(encryptedBlock); // Garante a leitura completa do bloco

        try {
            byte[] plainBytes = decryptRecord(encryptedBlock);
            this.recordBuffer = ByteBuffer.wrap(plainBytes);
        } catch (Exception e) {
            e.printStackTrace();
            throw new IOException("Falha ao descriptografar registro (arquivo corrompido ou adulterado)", e);
        }
    }

    private byte[] decryptRecord(byte[] encryptedBlock) throws Exception {
        ByteBuffer input = ByteBuffer.wrap(encryptedBlock);
        byte[] iv = new byte[GCM_IV_LENGTH];
        input.get(iv);

        byte[] cipherText = new byte[input.remaining()];
        input.get(cipherText);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec);

        return cipher.doFinal(cipherText);
    }

    public boolean readBoolean() {
        return recordBuffer.get() != 0;
    }

    public LocalDate readLocalDate() {
        return LocalDate.ofEpochDay(recordBuffer.getLong());
    }

    public LocalDateTime readLocalDateTime() {
        long epochSecond = recordBuffer.getLong();
        ZoneOffset offset = ZoneId.systemDefault().getRules().getOffset(Instant.now());
        return LocalDateTime.ofEpochSecond(epochSecond, 0, offset);
    }

    public int readInt() {
        return recordBuffer.getInt();
    }

    public byte[] readBytes(int n) {
        byte[] bytes = new byte[n];
        recordBuffer.get(bytes);
        return bytes;
    }

    public long getCursor() {
        return recordBuffer != null ? recordBuffer.position() : 0;
    }

    public String readString(boolean resetCursor, long start, long length) {
        if (resetCursor) {
            recordBuffer.position((int) start);
        }
        byte[] strBytes = new byte[(int) length];
        recordBuffer.get(strBytes);

        // Converte usando ISO-8859-1 como no seu original e remove os '\0' à direita
        String raw = new String(strBytes, StandardCharsets.ISO_8859_1);
        int nullIndex = raw.indexOf('\0');
        return nullIndex != -1 ? raw.substring(0, nullIndex) : raw;
    }

    public long getLength() throws IOException {
        return raf.length();
    }
    public int getEncryptedRecordSize() {
        return plainRecordSize + CRYPTO_OVERHEAD;
    }

    public long getRecordCount() throws IOException {
        return raf.length() / getEncryptedRecordSize();
    }
    public void close() throws IOException {
        raf.close();
    }
}
