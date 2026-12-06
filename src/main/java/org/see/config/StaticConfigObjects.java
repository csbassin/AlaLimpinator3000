package org.see.config;

import org.see.annotation.FakeSize;
import org.see.modelo.Morador;
import org.see.security.KeyGen;

import javax.swing.*;
import java.io.IOException;

public class StaticConfigObjects {
    public static final String EMAIL_DESTINO = "dirme.proaes@id.uff.br";
    public static final String HOME_DIR = System.getProperty("user.home");
    public static final int MAX_MORADOR_NAME_LEN = 50;
    public static final int MAX_EMAIL_LEN = 100;
    public static final int MAX_TAREFA_NAME_LEN = 30;
    public static final int MAX_TAREFA_DESCRICAO_LEN = 300;
    public static final int PRAZO_REALIZACAO_TAREFA_DIAS = 7;
    public static final int PORTA_SERVIDOR_EMAIL = 587;
    public static final String EMAIL = "getiondo@gmail.com";
    public static String password = null;
    public static final int MAX_SENHA_SIZE = 50;
    public static final String SMTP_MAIL_SERVER = "smtp.gmail.com" ;
    public static final byte[] MASTER_KEY;
    public static final String HIDDEN_FOLDER_NAME = ".alalimpinator";

    static {
        byte[] tempKey = null;
        try {
            tempKey = KeyGen.getOrCreateMasterKey();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Erro crítico ao carregar ou gerar a chave mestra de criptografia: " + e.getMessage(), "Erro", JOptionPane.ERROR_MESSAGE);
            System.exit(-1);
        }finally {
            MASTER_KEY = tempKey;
        }
    }

}
