package br.com.talentus.config;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/**
 * Configuração da aplicação.
 * Ordem de prioridade: variável de ambiente (TALENTUS_DB_HOST, ...) > config/application.properties > padrão.
 */
public final class Config {

    private static final Properties PROPS = new Properties();
    private static Path arquivo;

    private Config() {}

    public static synchronized void carregar() {
        String caminho = System.getProperty("talentus.config", "config/application.properties");
        arquivo = Paths.get(caminho).toAbsolutePath();
        PROPS.clear();
        if (Files.isRegularFile(arquivo)) {
            try (Reader r = new InputStreamReader(Files.newInputStream(arquivo), StandardCharsets.UTF_8)) {
                PROPS.load(r);
            } catch (IOException e) {
                System.err.println("[Talentus] Não foi possível ler " + arquivo + ": " + e.getMessage());
            }
        } else {
            System.err.println("[Talentus] Arquivo de configuração não encontrado (" + arquivo + "). Usando valores padrão.");
        }
    }

    public static Path arquivoConfig() {
        return arquivo;
    }

    public static String texto(String chave, String padrao) {
        String env = System.getenv("TALENTUS_" + chave.toUpperCase().replace('.', '_'));
        if (env != null && !env.isBlank()) return env.trim();
        String v = PROPS.getProperty(chave);
        return (v == null || v.isBlank()) ? padrao : v.trim();
    }

    /** Igual a texto(), mas preserva espaços (senhas podem começar/terminar com espaço). */
    public static String bruto(String chave, String padrao) {
        String env = System.getenv("TALENTUS_" + chave.toUpperCase().replace('.', '_'));
        if (env != null) return env;
        String v = PROPS.getProperty(chave);
        return v == null ? padrao : v;
    }

    public static int inteiro(String chave, int padrao) {
        try {
            return Integer.parseInt(texto(chave, String.valueOf(padrao)));
        } catch (NumberFormatException e) {
            return padrao;
        }
    }

    public static boolean logico(String chave, boolean padrao) {
        return Boolean.parseBoolean(texto(chave, String.valueOf(padrao)));
    }
}
