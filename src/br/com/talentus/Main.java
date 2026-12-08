package br.com.talentus;

import br.com.talentus.config.Config;
import br.com.talentus.db.Conexao;
import br.com.talentus.db.SchemaInit;
import br.com.talentus.http.Rotas;
import br.com.talentus.http.Servidor;
import br.com.talentus.seguranca.CifraChat;

/**
 * Ponto de entrada.
 *   (sem argumento)    cria o schema se necessário, testa a conexão e inicia o servidor
 *   testar-conexao     apenas executa Conexao.testarConexao()
 *   seed               popula o banco com dados fictícios de demonstração
 *   auto-teste         testes unitários sem banco
 */
public final class Main {

    private Main() {}

    public static void main(String[] args) throws Exception {
        Config.carregar();
        String modo = args.length > 0 ? args[0] : "servidor";
        switch (modo) {
            case "testar-conexao" -> System.exit(Conexao.testarConexao() ? 0 : 1);
            case "seed" -> {
                prepararBanco();
                Seed.executar();
            }
            case "admin-criar" -> criarAdministrador();
            case "auto-teste" -> System.exit(AutoTeste.executar() ? 0 : 1);
            case "servidor" -> iniciar();
            default -> {
                System.err.println("Modo desconhecido: " + modo);
                System.exit(2);
            }
        }
    }

    private static void prepararBanco() {
        if (Config.logico("db.criarSchema", true)) {
            try {
                SchemaInit.executar();
            } catch (Exception e) {
                String msg = e instanceof java.sql.SQLException se ? Conexao.explicar(se) : e.getMessage();
                System.err.println("[Talentus] Não foi possível preparar o banco: " + msg);
                System.err.println("           Confira config/application.properties (db.host, db.port, db.user, db.password).");
                System.exit(1);
            }
        }
        if (!Conexao.testarConexao()) System.exit(1);
    }

    private static void criarAdministrador() throws Exception {
        prepararBanco();
        java.io.Console console = System.console();
        java.util.Scanner scanner = console == null ? new java.util.Scanner(System.in) : null;
        System.out.println("[Talentus] Cadastro inicial de administrador. Não existe registro público para este perfil.");
        System.out.print("Nome: ");
        String nome = console != null ? console.readLine() : scanner.nextLine();
        System.out.print("E-mail: ");
        String email = console != null ? console.readLine() : scanner.nextLine();
        char[] senhaChars;
        if (console != null) senhaChars = console.readPassword("Senha (mínimo 8 caracteres): ");
        else { System.out.print("Senha (mínimo 8 caracteres): "); senhaChars = scanner.nextLine().toCharArray(); }
        String senha = new String(senhaChars == null ? new char[0] : senhaChars);
        var admin = br.com.talentus.servico.AdminServico.criarAdministrador(nome, email, senha);
        if (senhaChars != null) java.util.Arrays.fill(senhaChars, '\0');
        System.out.println("[Talentus] Administrador criado: " + admin.get("email"));
    }

    private static void iniciar() throws Exception {
        System.out.println("[Talentus] Configuração: " + Config.arquivoConfig());
        prepararBanco();
        if (Config.logico("db.seedDemo", true)) {
            System.out.println("[Talentus] Verificando e completando massa persistente de demonstração...");
            Seed.executar();
        }
        if (CifraChat.usandoChavePadrao()) {
            System.out.println("[Talentus] AVISO: usando a chave Jasypt padrão. Defina TALENTUS_JASYPT_CHAVE (ou jasypt.chave) antes de publicar.");
        }
        Servidor servidor = new Servidor();
        Rotas.registrar(servidor);
        servidor.iniciar();
        Runtime.getRuntime().addShutdownHook(new Thread(servidor::parar));
        System.out.println("[Talentus] Servidor no ar: http://localhost:" + Config.inteiro("server.port", 8080));
        System.out.println("[Talentus] Pressione Ctrl+C para encerrar.");
    }
}
