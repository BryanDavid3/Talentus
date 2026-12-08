package br.com.talentus.seguranca;

import org.jasypt.util.password.StrongPasswordEncryptor;

/**
 * RN007 / RN015 / RN018 / RN025 / RNF007: senhas processadas exclusivamente pelo Jasypt StrongPasswordEncryptor
 * (digest unidirecional SHA-256, salt aleatório de 16 bytes, 100.000 iterações). A senha original nunca é gravada.
 */
public final class Senhas {

    private static final StrongPasswordEncryptor ENCRYPTOR = new StrongPasswordEncryptor();

    /** Digest usado para igualar o tempo de resposta quando o e-mail não existe. */
    private static final String DIGEST_FALSO = ENCRYPTOR.encryptPassword("talentus-digest-falso");

    private Senhas() {}

    public static String gerar(String senhaPlana) {
        return ENCRYPTOR.encryptPassword(senhaPlana);
    }

    /** checkPassword do Jasypt. Se o digest for null (usuário inexistente), faz uma comparação falsa e devolve false. */
    public static boolean conferir(String senhaPlana, String digest) {
        try {
            if (digest == null) {
                ENCRYPTOR.checkPassword(senhaPlana, DIGEST_FALSO);
                return false;
            }
            return ENCRYPTOR.checkPassword(senhaPlana, digest);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
