package br.com.talentus.db;

import br.com.talentus.config.Config;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Executa database/talentus_db.sql (CREATE DATABASE / CREATE TABLE IF NOT EXISTS) via JDBC.
 * É idempotente: se o banco já existir (por exemplo, criado pelo MySQL Workbench), nada é alterado.
 */
public final class SchemaInit {

    private SchemaInit() {}

    public static void executar() throws Exception {
        Path script = Paths.get(Config.texto("db.scriptSql", "database/talentus_db.sql")).toAbsolutePath();
        if (!Files.isRegularFile(script)) {
            throw new SQLException("Script SQL não encontrado: " + script);
        }
        String sql = Files.readString(script, StandardCharsets.UTF_8);
        List<String> comandos = dividir(sql);
        try (Connection c = Conexao.obterServidor(); Statement st = c.createStatement()) {
            for (String cmd : comandos) st.execute(cmd);
        }
        migrarColunasLegadas();
    }


    /** Migra colunas adicionais de forma idempotente para bases que já existiam. */
    private static void migrarColunasLegadas() throws SQLException {
        try (Connection c = Conexao.obter()) {
            adicionarColuna(c, "demanda", "fotoExemplo", "VARCHAR(500) NULL");
            adicionarColuna(c, "demanda", "areaAtuacao", "VARCHAR(120) NULL");
            adicionarColuna(c, "demanda", "modoSquad", "TINYINT(1) NOT NULL DEFAULT 0");
            adicionarColuna(c, "cofre", "status", "VARCHAR(32) NOT NULL DEFAULT 'AGUARDANDO_DEPOSITO'");
            adicionarColuna(c, "cofre", "depositadaEm", "TIMESTAMP NULL");
            adicionarColuna(c, "cofre", "liberadaEm", "TIMESTAMP NULL");
            adicionarColuna(c, "cofre", "responsavelFreelancer", "INT NULL");
            adicionarColuna(c, "assinatura_squad", "pedidoEm", "TIMESTAMP NULL");
            try (Statement st = c.createStatement()) { st.execute("ALTER TABLE chat MODIFY fk_demanda INT NULL"); }
        }
    }

    private static void adicionarColuna(Connection c, String tabela, String coluna, String definicao) throws SQLException {
        try (java.sql.PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = ? AND column_name = ?")) {
            ps.setString(1, tabela); ps.setString(2, coluna);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) == 0) try (Statement st = c.createStatement()) {
                    st.execute("ALTER TABLE `" + tabela + "` ADD COLUMN `" + coluna + "` " + definicao);
                }
            }
        }
    }

    /** Divide o script em comandos, respeitando aspas simples e comentários "--" e "/* *\/". */
    public static List<String> dividir(String sql) {
        List<String> out = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean aspas = false;
        for (int i = 0; i < sql.length(); i++) {
            char ch = sql.charAt(i);
            if (!aspas && ch == '-' && i + 1 < sql.length() && sql.charAt(i + 1) == '-') {
                while (i < sql.length() && sql.charAt(i) != '\n') i++;
                atual.append('\n');
                continue;
            }
            if (!aspas && ch == '/' && i + 1 < sql.length() && sql.charAt(i + 1) == '*') {
                int fim = sql.indexOf("*/", i + 2);
                i = fim < 0 ? sql.length() : fim + 1;
                continue;
            }
            if (ch == '\'') aspas = !aspas;
            if (ch == ';' && !aspas) {
                String cmd = atual.toString().trim();
                if (!cmd.isEmpty()) out.add(cmd);
                atual.setLength(0);
            } else {
                atual.append(ch);
            }
        }
        String resto = atual.toString().trim();
        if (!resto.isEmpty()) out.add(resto);
        return out;
    }
}
