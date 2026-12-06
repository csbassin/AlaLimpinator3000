package org.see.repository.writer;

import org.see.Miscelaneous;
import org.see.config.StaticConfigObjects;
import org.see.exception.StringMuitoLongaException;
import org.see.security.IntegrityManager;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public class BinFileWriter implements AutoCloseable {
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int GCM_IV_LENGTH = 12;
    private static final int GCM_TAG_LENGTH = 128; // 16 bytes
    public static final int CRYPTO_OVERHEAD = GCM_IV_LENGTH + (GCM_TAG_LENGTH / 8); // +28 bytes por registro
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private final SecretKey secretKey;

    private ByteArrayOutputStream buffer;
    private RandomAccessFile raf;
    private File file;

    public BinFileWriter(File file) throws FileNotFoundException {
        this.file = file;
        this.raf = new RandomAccessFile(file, "rw");
        this.buffer = new ByteArrayOutputStream();
        this.secretKey = new SecretKeySpec(StaticConfigObjects.MASTER_KEY, "AES");
    }

    public long getLength(){
        return file.length();
    }

    public void setCursor(long cursor) throws IOException {
        raf.seek(cursor);
    }

    public void setCursorEnd() throws IOException {
        raf.seek(file.length());
    }

    public void writeBoolean(boolean value){
        if(value){
            buffer.writeBytes(new byte[]{1});
        }else{
            buffer.writeBytes(new byte[]{0});
        }
    }

    public void writeData(LocalDate data){
        /*int[] formatted = Miscelaneous.dateToArray(data);
        buffer.write((byte)formatted[0]);
        buffer.write((byte)formatted[1]);
        writeInt(formatted[2]);*/
        writeLong(data.toEpochDay());
    }

    public void writeDateTime(LocalDateTime dateTime){
        writeLong(dateTime.atZone(ZoneId.systemDefault()).toEpochSecond());
    }

    public void writeLong(long value) {
        buffer.writeBytes(ByteBuffer.allocate(8).putLong(value).array());
    }

    public void writeInt(int value) {
        buffer.writeBytes(ByteBuffer.allocate(4).putInt(value).array());
    }

    public void writeFloat(float value) {
        buffer.writeBytes(ByteBuffer.allocate(4).putFloat(value).array());
    }

    public void writeByte(byte value) {
        buffer.write(value);
    }

    public void writeBytes(byte[] values) {
        buffer.writeBytes(values);
    }

    public void writeString(String value, int length) throws StringMuitoLongaException {
        if(value.length() > length){
            throw new StringMuitoLongaException("O texto deve ter no máximo "+length+" caracteres.");
        }
        buffer.writeBytes((value + "\0".repeat((length - value.length()))).getBytes(StandardCharsets.ISO_8859_1));
    }

    public void flush() throws IOException {
        byte[] plainBytes = buffer.toByteArray();
        if (plainBytes.length == 0) return;

        try {
            byte[] encryptedRecord = encryptRecord(plainBytes);
            raf.write(encryptedRecord);
            clear();
            IntegrityManager.updateFileHash(file);
        } catch (Exception e) {
            throw new IOException("Falha ao criptografar registro antes de gravar no disco", e);
        }
    }

    public byte[] toByteArray() {
        return buffer.toByteArray();
    }

    public void clear() {
        buffer.reset();
    }

    private byte[] encryptRecord(byte[] plainData) throws Exception {
        byte[] iv = new byte[GCM_IV_LENGTH];
        SECURE_RANDOM.nextBytes(iv);

        Cipher cipher = Cipher.getInstance(ALGORITHM);
        GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec);

        byte[] cipherText = cipher.doFinal(plainData);

        ByteBuffer out = ByteBuffer.allocate(iv.length + cipherText.length);
        out.put(iv);
        out.put(cipherText);
        return out.array();
    }

    @Override
    public void close() throws IOException {
        try{
            flush();
        } catch (IOException e) {
            e.printStackTrace();
        }finally {
            buffer.close();
            raf.close();
            //IntegrityManager.updateFileHash(file);
        }
    }

}
