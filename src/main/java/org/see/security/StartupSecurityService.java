package org.see.security;

import org.see.config.StaticConfigObjects;
import org.see.modelo.*; // importe suas entidades (Morador, Tarefa, Sorteio, etc.)
import org.see.repository.writer.BinFileWriter;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class StartupSecurityService {

    /**
     * Deve ser chamado no início do Main, ANTES de instanciar os Readers ou carregar o Cache.
     */
    public static void verifyAndMigrateAllTables() {
        try {
            // Registre aqui cada arquivo .bin do sistema com o tamanho plano de 1 registro
            checkOrMigrateTable(new File(StaticConfigObjects.HOME_DIR+"/AlaLimpinator3000/moradores.bin"), Morador.getMoradorSizeInBytes());
            checkOrMigrateTable(new File(StaticConfigObjects.HOME_DIR+"/AlaLimpinator3000/tarefas.bin"), Tarefa.getTarefaSizeInBytes());
            checkOrMigrateTable(new File(StaticConfigObjects.HOME_DIR+"/AlaLimpinator3000/moradoresETarefas.bin"), MoradorTarefaCombinacao.getCombinacaoSizeInBytes());
            checkOrMigrateTable(new File(StaticConfigObjects.HOME_DIR+"/AlaLimpinator3000/sorteios.bin"), Sorteio.getSorteioSizeInBytes());
            checkOrMigrateTable(new File(StaticConfigObjects.HOME_DIR+"/AlaLimpinator3000/senha.bin"), StaticConfigObjects.MAX_SENHA_SIZE);

        } catch (SecurityException se) {
            JOptionPane.showMessageDialog(null, se.getMessage() + "\nO sistema será encerrado por segurança.", "Violação de Integridade Detectada", JOptionPane.ERROR_MESSAGE);
            System.exit(-1);
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(
                    null,
                    "Erro crítico na inicialização de segurança dos dados: " + e.getMessage(),
                    "Erro Crítico",
                    JOptionPane.ERROR_MESSAGE
            );
            System.exit(-1);
        }
    }

    private static void checkOrMigrateTable(File tableFile, int plainRecordSize) throws IOException {
        // Se o arquivo ainda não existe ou está vazio (0 bytes), não há nada para migrar ou validar
        if (!tableFile.exists() || tableFile.length() == 0) {
            return;
        }

        if (IntegrityManager.isRegistered(tableFile)) {
            // Cenário 1: Já está criptografado e registrado -> valida o hash SHA-256
            if (!IntegrityManager.isFileIntact(tableFile)) {
                throw new SecurityException(
                        "ALERTA: O arquivo '" + tableFile.getName() + "' falhou na verificação de integridade (SHA-256 divergente)!"
                );
            }
        } else {
            // Cenário 2: Arquivo legado em texto plano -> criptografa e registra no manifesto
            migrateLegacyPlainFile(tableFile, plainRecordSize);
        }
    }

    private static void migrateLegacyPlainFile(File legacyFile, int plainRecordSize) throws IOException {
        long fileLength = legacyFile.length();
        if (fileLength % plainRecordSize != 0) {
            throw new IOException(
                    "Não foi possível migrar '" + legacyFile.getName() + "': tamanho (" + fileLength +
                            " bytes) não é múltiplo do tamanho do registro (" + plainRecordSize + " bytes)."
            );
        }

        long totalRecords = fileLength / plainRecordSize;
        File tempEncryptedFile = new File(legacyFile.getParentFile(), legacyFile.getName() + ".enc.tmp");

        try (RandomAccessFile plainRaf = new RandomAccessFile(legacyFile, "r");
             BinFileWriter encryptedWriter = new BinFileWriter(tempEncryptedFile)) {

            byte[] recordBuffer = new byte[plainRecordSize];

            for (long i = 0; i < totalRecords; i++) {
                plainRaf.readFully(recordBuffer);
                encryptedWriter.setCursor((long) i * (plainRecordSize + BinFileWriter.CRYPTO_OVERHEAD));
                encryptedWriter.writeBytes(recordBuffer);
                encryptedWriter.flush(); // Grava o registro cifrado no .tmp
            }
        }

        // Substitui o arquivo legado pelo criptografado de forma atômica
        Files.move(
                tempEncryptedFile.toPath(),
                legacyFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
        );

        // Registra o hash final do arquivo já com o nome definitivo (ex: "moradores.bin")
        IntegrityManager.updateFileHash(legacyFile);
    }
}
