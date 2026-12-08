package br.com.talentus.db;

import br.com.talentus.config.Config;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Classe de conexão com o MySQL usando somente JDBC (sem frameworks).
 *
 * Para "linkar" o sistema ao seu banco basta editar config/application.properties
 * (db.host, db.port, db.name, db.user, db.password).
 */
public final class Conexao {

    /** Tabelas do modelo original e dos módulos sociais, de segurança e administração. */
    public static final List<String> TABELAS = List.of(
            "empresa", "freelancer", "perfil_freelancer", "perfil_empresa", "demanda",
            "cria", "trabalha", "candidatura", "contrata", "contratos",
            "cofre", "chat", "tem", "retem", "avalia",
            "administrador", "notificacao", "empresa_detalhes", "freelancer_detalhes",
            "chat_direto", "chat_oculto", "denuncia", "status_conta", "chat_anexo",
            "assinatura_squad", "chat_solicitacao", "contratacao_direta", "area_atuacao",
            "empresa_area", "freelancer_area", "cofre_movimentacao");

    private Conexao() {}

    // ------------------------------------------------------------------ configuração

    public static String host()     { return Config.texto("db.host", "localhost"); }
    public static int porta()       { return Config.inteiro("db.port", 3306); }
    public static String banco()    { return Config.texto("db.name", "talentus_db"); }
    public static String usuario()  { return Config.texto("db.user", "root"); }
    private static String senha()   { return Config.bruto("db.password", ""); }

    private static String parametros() {
        return Config.texto("db.params",
                "useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=UTF-8&serverTimezone=UTC");
    }

    /** URL JDBC apontando para o banco do Talentus. */
    public static String url() {
        return "jdbc:mysql://" + host() + ":" + porta() + "/" + banco() + "?" + parametros();
    }

    /** URL JDBC apontando apenas para o servidor (usada para criar o banco quando ele ainda não existe). */
    public static String urlServidor() {
        return "jdbc:mysql://" + host() + ":" + porta() + "/?" + parametros();
    }

    // ------------------------------------------------------------------ conexões

    /** Abre uma conexão com o banco configurado (quem chama deve fechá-la). */
    public static Connection obter() throws SQLException {
        carregarDriver();
        return DriverManager.getConnection(url(), usuario(), senha());
    }

    /** Abre uma conexão com o servidor MySQL, sem selecionar banco. */
    public static Connection obterServidor() throws SQLException {
        carregarDriver();
        return DriverManager.getConnection(urlServidor(), usuario(), senha());
    }

    private static void carregarDriver() throws SQLException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            // aceita também outro driver compatível que esteja no classpath
            try {
                DriverManager.getDriver(urlServidor());
            } catch (SQLException semDriver) {
                throw new SQLException("Driver JDBC do MySQL não encontrado em lib/. Execute: npm run setup", semDriver);
            }
        }
    }

    // ------------------------------------------------------------------ testar conexão

    /**
     * Testa a conexão com o banco de dados do Talentus, imprimindo um relatório no console.
     *
     * @return true somente se o sistema conseguiu conectar no banco configurado e as tabelas essenciais existem.
     */
    public static boolean testarConexao() {
        Map<String, Object> r = diagnostico();
        System.out.println();
        System.out.println("[Talentus] Testando conexão com o MySQL (JDBC)...");
        System.out.println("  URL ........: " + r.get("url"));
        System.out.println("  Usuário ....: " + r.get("usuario"));
        if (Boolean.TRUE.equals(r.get("conectado"))) {
            System.out.println("  Servidor ...: " + r.get("servidor"));
            System.out.println("  Banco ......: " + r.get("banco"));
            System.out.println("  Tabelas ....: " + r.get("tabelasEncontradas") + "/" + TABELAS.size() + " encontradas");
            if (!((List<?>) r.get("tabelasFaltando")).isEmpty()) {
                System.out.println("  Faltando ...: " + r.get("tabelasFaltando"));
            }
        }
        System.out.println("  Resultado ..: " + (Boolean.TRUE.equals(r.get("ok")) ? "[OK] " : "[FALHOU] ") + r.get("mensagem"));
        System.out.println();
        return Boolean.TRUE.equals(r.get("ok"));
    }

    /** Mesmo teste de {@link #testarConexao()}, devolvendo os dados (usado por GET /api/health). */
    public static Map<String, Object> diagnostico() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("url", url());
        r.put("usuario", usuario());
        r.put("conectado", false);
        r.put("ok", false);
        try (Connection c = obter()) {
            DatabaseMetaData md = c.getMetaData();
            r.put("conectado", true);
            r.put("servidor", md.getDatabaseProductName() + " " + md.getDatabaseProductVersion());
            try (PreparedStatement ps = c.prepareStatement("SELECT 1");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
            }
            String banco;
            try (PreparedStatement ps = c.prepareStatement("SELECT DATABASE()");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                banco = rs.getString(1);
            }
            r.put("banco", banco);

            java.util.List<String> faltando = new java.util.ArrayList<>(TABELAS);
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE()");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    final String existente = rs.getString(1);
                    faltando.removeIf(t -> t.equalsIgnoreCase(existente));
                }
            }
            r.put("tabelasEncontradas", TABELAS.size() - faltando.size());
            r.put("tabelasFaltando", faltando);
            if (faltando.isEmpty()) {
                r.put("ok", true);
                r.put("mensagem", "Conectado ao banco '" + banco + "' e todas as tabelas do Talentus foram encontradas.");
            } else {
                r.put("mensagem", "Conectado, mas faltam tabelas. Execute database/talentus_db.sql no MySQL Workbench "
                        + "(ou deixe db.criarSchema=true).");
            }
        } catch (SQLException e) {
            r.put("tabelasEncontradas", 0);
            r.put("tabelasFaltando", TABELAS);
            r.put("mensagem", explicar(e));
        }
        return r;
    }

    /** Traduz erros comuns de conexão em mensagens úteis. */
    public static String explicar(SQLException e) {
        String m = String.valueOf(e.getMessage());
        int codigo = e.getErrorCode();
        if (m.contains("Driver JDBC")) return m;
        if (codigo == 1045) return "Usuário ou senha do MySQL incorretos (db.user / db.password).";
        if (codigo == 1049) return "O banco '" + banco() + "' não existe. Execute database/talentus_db.sql no MySQL Workbench.";
        if (m.contains("Communications link failure") || m.contains("Connection refused") || m.contains("CommunicationsException")) {
            return "Não foi possível alcançar o MySQL em " + host() + ":" + porta()
                    + ". Verifique se o servidor está ligado e se host/porta estão corretos.";
        }
        return m;
    }
}
