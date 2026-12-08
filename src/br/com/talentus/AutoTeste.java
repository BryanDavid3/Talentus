package br.com.talentus;

import br.com.talentus.db.Conexao;
import br.com.talentus.db.SchemaInit;
import br.com.talentus.seguranca.CifraChat;
import br.com.talentus.seguranca.Senhas;
import br.com.talentus.servico.ContratoServico;
import br.com.talentus.servico.HistoricoChat;
import br.com.talentus.servico.ScoreNL;
import br.com.talentus.servico.FiltroConteudo;
import br.com.talentus.servico.Tipo;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Json;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/** Testes unitários das regras que não dependem do banco (npm test). */
final class AutoTeste {

    private static int ok;
    private static int falhas;

    private AutoTeste() {}

    private static void confere(String nome, boolean condicao) {
        if (condicao) {
            ok++;
            System.out.println("  [ok]    " + nome);
        } else {
            falhas++;
            System.out.println("  [FALHA] " + nome);
        }
    }

    private static boolean lanca(Runnable r) {
        try {
            r.run();
            return false;
        } catch (ApiException e) {
            return true;
        }
    }

    private static boolean aceitaMensagem(String texto) {
        try { FiltroConteudo.validarMensagem(texto); return true; }
        catch (ApiException e) { return false; }
    }

    static boolean executar() throws Exception {
        System.out.println("[Talentus] Auto-teste (sem banco)");

        // RN003 / RN010
        confere("CPF válido (com pontuação)", Validador.cpf("529.982.247-25").equals("52998224725"));
        confere("CPF inválido é rejeitado", lanca(() -> Validador.cpf("111.111.111-11")) && lanca(() -> Validador.cpf("529.982.247-24")));
        confere("CNPJ válido (com pontuação)", Validador.cnpj("11.222.333/0001-81").equals("11222333000181"));
        confere("CNPJ inválido é rejeitado", lanca(() -> Validador.cnpj("11.222.333/0001-80")));
        confere("completarCpf/completarCnpj geram documentos válidos",
                Validador.cpfValido(Validador.completarCpf("123456789")) && Validador.cnpjValido(Validador.completarCnpj("112223330001")));

        // RN005 / RN006 / RN002
        confere("e-mail válido/ inválido", Validador.email(" Ana@Exemplo.com ").equals("ana@exemplo.com") && lanca(() -> Validador.email("ana@")));
        confere("senha com menos de 8 caracteres é rejeitada", lanca(() -> Validador.senha("1234567")) && Validador.senha("12345678").length() == 8);
        confere("nome só com espaços é rejeitado", lanca(() -> Validador.nome("   ", "Nome")));

        // RN030 / RN054 / DECIMAL(10,2)
        confere("dinheiro: aceita 1234.56 e 1234,56", Validador.dinheiro("1234.56", "v").compareTo(new BigDecimal("1234.56")) == 0
                && Validador.dinheiro("1234,56", "v").compareTo(new BigDecimal("1234.56")) == 0);
        confere("dinheiro: rejeita 3 casas decimais", lanca(() -> Validador.dinheiro(new BigDecimal("10.123"), "v")));
        confere("dinheiro: rejeita acima do DECIMAL(10,2)", lanca(() -> Validador.dinheiro(new BigDecimal("100000000.00"), "v")));

        // RN071 a RN078: exemplo da memória de cálculo do documento
        ScoreNL.Resultado ex = ScoreNL.compor(new BigDecimal("4.5"), 3, 6);
        confere("Score NL do documento: média 4,5 e 6 projetos = 8.1", ex.score().compareTo(new BigDecimal("8.1")) == 0);
        confere("Score NL sem avaliações não tem pontuação", ScoreNL.compor(null, 0, 7).score() == null
                && ScoreNL.compor(null, 0, 7).json().get("rotulo").equals("Sem avaliações"));
        confere("Score NL limita projetos a 10 e total a 10.0",
                ScoreNL.compor(new BigDecimal("5"), 4, 50).score().compareTo(new BigDecimal("10.0")) == 0);
        confere("Score NL média 1 e 0 projetos = 1.4", ScoreNL.compor(BigDecimal.ONE, 1, 0).score().compareTo(new BigDecimal("1.4")) == 0);

        confere("tipo ADMIN reconhecido e tipos inválidos rejeitados", Tipo.de("ADMIN") == Tipo.ADMIN && lanca(() -> Tipo.de("SUPERUSER")));
        confere("filtro de chat permite mensagem profissional", aceitaMensagem("Podemos alinhar o escopo e o prazo do projeto amanhã?"));
        confere("filtro de chat evita falso positivo em nome próprio", aceitaMensagem("O contato do projeto é Paulo Pinto."));
        confere("filtro de chat bloqueia linguagem de baixo calão", lanca(() -> FiltroConteudo.validarMensagem("isso é uma merda")));
        confere("filtro de chat bloqueia termos sexuais explícitos", lanca(() -> FiltroConteudo.validarMensagem("manda nudes")));

        // RN048 / RN049
        confere("transições de contrato", ContratoServico.proximos("Aguardando Início").equals(List.of("Em Andamento", "Cancelado"))
                && ContratoServico.proximos("Em Andamento").equals(List.of("Concluído", "Cancelado"))
                && ContratoServico.proximos("Concluído").isEmpty() && ContratoServico.proximos("Cancelado").isEmpty());

        // RN007 / RN018: Jasypt StrongPasswordEncryptor
        String digest = Senhas.gerar("senha-super-secreta");
        confere("senha: digest Jasypt não é texto puro e confere", !digest.contains("senha") && Senhas.conferir("senha-super-secreta", digest)
                && !Senhas.conferir("outra-senha", digest) && !Senhas.gerar("senha-super-secreta").equals(digest));
        confere("senha: usuário inexistente (digest null) nunca autentica", !Senhas.conferir("x", null));

        // RNF008: criptografia reversível do histórico
        String claro = "Olá, ação!\nlinha 2\t(tab) — çãõ";
        String cif = CifraChat.cifrar(claro);
        confere("chat: cifra/decifra (PBEWithHMACSHA512AndAES_256, IV aleatório)",
                CifraChat.decifrar(cif).equals(claro) && !cif.equals(CifraChat.cifrar(claro)));

        // RN063: histórico acrescenta sem apagar
        String h = HistoricoChat.acrescentar(null, new HistoricoChat.Entrada("2026-12-01T10:00:00", "EMPRESA", 1, "Ana\tTeste", "linha1\nlinha2\\fim"));
        h = HistoricoChat.acrescentar(h, new HistoricoChat.Entrada("2026-12-01T10:01:00", "FREELANCER", 7, "Bia", "ok"));
        List<HistoricoChat.Entrada> lido = HistoricoChat.ler(h);
        confere("histórico: 2 entradas preservadas com quebras de linha e TAB",
                lido.size() == 2 && lido.get(0).texto().equals("linha1\nlinha2\\fim") && lido.get(0).autor().equals("Ana\tTeste")
                        && lido.get(1).tipo().equals("FREELANCER") && lido.get(1).autorId() == 7);

        // JSON
        Map<String, Object> m = Json.lerObjeto("{\"a\":1.50,\"b\":[true,null,\"x\\n\\u00e7\"],\"c\":{\"d\":\"é\"}}");
        confere("JSON: leitura", m.get("a").equals(new BigDecimal("1.50")) && ((List<?>) m.get("b")).get(2).equals("x\nç"));
        confere("JSON: escrita com escape", Json.escrever(Mapa.de("t", "a\"b\n", "n", new BigDecimal("2.50"), "z", null)).equals("{\"t\":\"a\\\"b\\n\",\"n\":2.50,\"z\":null}"));
        confere("JSON: entrada malformada é rejeitada", lanca(() -> Json.lerObjeto("{\"a\":")));

        // script SQL do documento
        String sql = Files.readString(Paths.get("database/talentus_db.sql"));
        confere("SQL: 34 comandos e 31 tabelas (24 originais + 7 módulos novos)", SchemaInit.dividir(sql).size() == 34 && Conexao.TABELAS.size() == 31);

        System.out.println("[Talentus] " + ok + " verificações ok, " + falhas + " falhas.");
        return falhas == 0;
    }
}
