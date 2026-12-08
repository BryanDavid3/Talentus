package br.com.talentus.seguranca;

import br.com.talentus.config.Config;
import org.jasypt.encryption.pbe.StandardPBEStringEncryptor;
import org.jasypt.iv.RandomIvGenerator;

/**
 * RNF008: o campo chat.historico é criptografado antes de ser gravado no MySQL, usando o Jasypt
 * StandardPBEStringEncryptor com PBEWithHMACSHA512AndAES_256 e RandomIvGenerator (IV aleatório).
 * A chave mestra vem da variável de ambiente TALENTUS_JASYPT_CHAVE (ou de config/application.properties).
 */
public final class CifraChat {

    private static final String CHAVE_PADRAO = "troque-esta-chave-mestra-antes-de-publicar";
    private static StandardPBEStringEncryptor encryptor;

    private CifraChat() {}

    private static synchronized StandardPBEStringEncryptor encryptor() {
        if (encryptor == null) {
            String chave = Config.bruto("jasypt.chave", CHAVE_PADRAO);
            if (chave.isEmpty()) chave = CHAVE_PADRAO;
            StandardPBEStringEncryptor e = new StandardPBEStringEncryptor();
            e.setAlgorithm("PBEWithHMACSHA512AndAES_256");
            e.setPassword(chave);
            e.setIvGenerator(new RandomIvGenerator());
            e.setKeyObtentionIterations(10000);
            encryptor = e;
        }
        return encryptor;
    }

    public static boolean usandoChavePadrao() {
        String chave = Config.bruto("jasypt.chave", CHAVE_PADRAO);
        return chave.isEmpty() || chave.equals(CHAVE_PADRAO);
    }

    public static String cifrar(String textoPlano) {
        return encryptor().encrypt(textoPlano);
    }

    public static String decifrar(String cifrado) {
        return encryptor().decrypt(cifrado);
    }
}
