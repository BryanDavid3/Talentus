package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.seguranca.Senhas;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Gestão administrativa: criação inicial fora do cadastro público, denúncias e estado de contas. */
public final class AdminServico {
    private AdminServico() {}

    public static Map<String, Object> criarAdministrador(String nomeBruto, String emailBruto, String senhaBruta) throws Exception {
        String nome = Validador.nome(nomeBruto, "O nome do administrador");
        String email = Validador.email(emailBruto);
        String senha = Validador.senha(senhaBruta);
        return Bd.transacao(c -> {
            if (Bd.existe(c, "SELECT 1 FROM administrador WHERE email = ?", email)) throw ApiException.conflito("Já existe um administrador com este e-mail.");
            int id = Bd.inserir(c, "INSERT INTO administrador (nome, email, senha) VALUES (?, ?, ?)", nome, email, Senhas.gerar(senha));
            return Mapa.de("id", id, "nome", nome, "email", email);
        });
    }

    public static Usuario autenticar(String emailBruto, String senhaBruta) throws Exception {
        String email = Validador.email(emailBruto);
        String senha = senhaBruta == null ? "" : String.valueOf(senhaBruta);
        return Bd.executar(c -> {
            Object[] linha = Bd.um(c, "SELECT idAdmin, senha FROM administrador WHERE email = ?",
                    rs -> new Object[]{rs.getInt(1), rs.getString(2)}, email);
            boolean ok = Senhas.conferir(senha, linha == null ? null : (String) linha[1]);
            if (!ok || linha == null) throw ApiException.naoAutenticado("E-mail ou senha inválidos.");
            return new Usuario((Integer) linha[0], Tipo.ADMIN);
        });
    }

    public static Map<String, Object> perfil(Usuario u) throws Exception {
        u.exigirAdmin("Acesso exclusivo para administradores.");
        return Bd.executar(c -> Bd.um(c, "SELECT idAdmin AS id, nome, email FROM administrador WHERE idAdmin = ?",
                rs -> Mapa.de("id", rs.getInt("id"), "tipo", "ADMIN", "nome", rs.getString("nome"), "email", rs.getString("email")), u.id()));
    }

    public static Map<String, Object> dashboard(Usuario u) throws Exception {
        u.exigirAdmin("Acesso exclusivo para administradores.");
        return Bd.executar(c -> Mapa.de(
                "abertas", Bd.um(c, "SELECT COUNT(*) FROM denuncia WHERE status = 'ABERTA'", rs -> rs.getInt(1)),
                "emAnalise", Bd.um(c, "SELECT COUNT(*) FROM denuncia WHERE status = 'EM_ANALISE'", rs -> rs.getInt(1)),
                "resolvidas", Bd.um(c, "SELECT COUNT(*) FROM denuncia WHERE status = 'RESOLVIDA'", rs -> rs.getInt(1)),
                "contasBanidas", Bd.um(c, "SELECT COUNT(*) FROM status_conta WHERE status = 'BANIDA'", rs -> rs.getInt(1)),
                "empresas", Bd.um(c, "SELECT COUNT(*) FROM empresa", rs -> rs.getInt(1)),
                "freelancers", Bd.um(c, "SELECT COUNT(*) FROM freelancer", rs -> rs.getInt(1))));
    }

    public static List<Map<String, Object>> denuncias(Usuario u, String filtro) throws Exception {
        u.exigirAdmin("Acesso exclusivo para administradores.");
        final String filtroStatus = filtro == null ? "" : filtro.toUpperCase(Locale.ROOT);
        final String where = (!filtroStatus.isBlank() && !filtroStatus.equals("TODAS")) ? " WHERE d.status = ?" : "";
        String sql = "SELECT d.idDenuncia, d.denuncianteTipo, d.denuncianteId, d.alvoTipo, d.alvoId, d.categoria, d.descricao, d.status, d.respostaAdmin, d.criadaEm, d.atualizadaEm, "
                + "CASE WHEN d.alvoTipo = 'EMPRESA' THEN e.nome ELSE f.nome END AS alvoNome, "
                + "CASE WHEN d.alvoTipo = 'EMPRESA' THEN e.email ELSE f.email END AS alvoEmail, "
                + "CASE WHEN d.denuncianteTipo = 'EMPRESA' THEN de.nome ELSE df.nome END AS denuncianteNome "
                + "FROM denuncia d LEFT JOIN empresa e ON d.alvoTipo = 'EMPRESA' AND e.idEmpresa = d.alvoId "
                + "LEFT JOIN freelancer f ON d.alvoTipo = 'FREELANCER' AND f.idFreelancer = d.alvoId "
                + "LEFT JOIN empresa de ON d.denuncianteTipo = 'EMPRESA' AND de.idEmpresa = d.denuncianteId "
                + "LEFT JOIN freelancer df ON d.denuncianteTipo = 'FREELANCER' AND df.idFreelancer = d.denuncianteId"
                + where + " ORDER BY FIELD(d.status, 'ABERTA','EM_ANALISE','RESOLVIDA','ARQUIVADA'), d.criadaEm DESC LIMIT 300";
        return Bd.executar(c -> Bd.listar(c, sql, rs -> Mapa.de(
                "id", rs.getLong("idDenuncia"), "denuncianteTipo", rs.getString("denuncianteTipo"),
                "denuncianteId", rs.getInt("denuncianteId"), "denuncianteNome", rs.getString("denuncianteNome"),
                "alvoTipo", rs.getString("alvoTipo"), "alvoId", rs.getInt("alvoId"),
                "alvoNome", rs.getString("alvoNome"), "alvoEmail", rs.getString("alvoEmail"),
                "categoria", rs.getString("categoria"), "descricao", rs.getString("descricao"),
                "status", rs.getString("status"), "respostaAdmin", rs.getString("respostaAdmin"),
                "criadaEm", rs.getTimestamp("criadaEm").toLocalDateTime().toString()),
                where.isEmpty() ? new Object[]{} : new Object[]{filtroStatus}));
    }

    /** Pesquisa de contas para que a equipe possa suspender ou reativar mesmo sem uma denúncia aberta. */
    public static List<Map<String, Object>> contas(Usuario admin, String termo, String filtroStatus) throws Exception {
        admin.exigirAdmin("Acesso exclusivo para administradores.");
        String busca = termo == null ? "" : termo.trim();
        if (busca.length() > 120) throw ApiException.invalido("A busca deve ter até 120 caracteres.");
        String status = filtroStatus == null || filtroStatus.isBlank() ? "TODAS" : filtroStatus.trim().toUpperCase(Locale.ROOT);
        if (!List.of("TODAS", "ATIVA", "BANIDA").contains(status)) throw ApiException.invalido("Filtro de status inválido.");
        String like = "%" + busca + "%";
        return Bd.executar(c -> {
            List<Map<String, Object>> resultado = new java.util.ArrayList<>();
            resultado.addAll(Bd.listar(c,
                    "SELECT e.idEmpresa AS id, e.nome, e.email, COALESCE(sc.status, 'ATIVA') AS status, sc.motivo "
                    + "FROM empresa e LEFT JOIN status_conta sc ON sc.usuarioTipo = 'EMPRESA' AND sc.usuarioId = e.idEmpresa "
                    + "WHERE (? = '' OR e.nome LIKE ? OR e.email LIKE ?) AND (? = 'TODAS' OR COALESCE(sc.status, 'ATIVA') = ?) "
                    + "ORDER BY e.nome LIMIT 200",
                    rs -> Mapa.de("id", rs.getInt("id"), "tipo", "EMPRESA", "nome", rs.getString("nome"),
                            "email", rs.getString("email"), "status", rs.getString("status"), "motivo", rs.getString("motivo")),
                    busca, like, like, status, status));
            resultado.addAll(Bd.listar(c,
                    "SELECT f.idFreelancer AS id, f.nome, f.email, COALESCE(sc.status, 'ATIVA') AS status, sc.motivo "
                    + "FROM freelancer f LEFT JOIN status_conta sc ON sc.usuarioTipo = 'FREELANCER' AND sc.usuarioId = f.idFreelancer "
                    + "WHERE (? = '' OR f.nome LIKE ? OR f.email LIKE ?) AND (? = 'TODAS' OR COALESCE(sc.status, 'ATIVA') = ?) "
                    + "ORDER BY f.nome LIMIT 200",
                    rs -> Mapa.de("id", rs.getInt("id"), "tipo", "FREELANCER", "nome", rs.getString("nome"),
                            "email", rs.getString("email"), "status", rs.getString("status"), "motivo", rs.getString("motivo")),
                    busca, like, like, status, status));
            return resultado;
        });
    }

    public static Map<String, Object> analisar(Usuario admin, long id, Map<String, Object> d) throws Exception {
        admin.exigirAdmin("Acesso exclusivo para administradores.");
        String status = String.valueOf(d.getOrDefault("status", "EM_ANALISE")).trim().toUpperCase(Locale.ROOT);
        if (!List.of("EM_ANALISE", "RESOLVIDA", "ARQUIVADA").contains(status)) throw ApiException.invalido("Status de análise inválido.");
        String resposta = d.get("respostaAdmin") == null ? "" : String.valueOf(d.get("respostaAdmin")).trim();
        if (resposta.length() > 1000) throw ApiException.invalido("A resposta deve ter até 1.000 caracteres.");
        return Bd.transacao(c -> {
            Object[] r = Bd.um(c, "SELECT denuncianteTipo, denuncianteId FROM denuncia WHERE idDenuncia = ? FOR UPDATE",
                    rs -> new Object[]{rs.getString(1), rs.getInt(2)}, id);
            if (r == null) throw ApiException.naoEncontrado("Denúncia não encontrada.");
            Bd.atualizar(c, "UPDATE denuncia SET status = ?, adminResponsavel = ?, respostaAdmin = ? WHERE idDenuncia = ?",
                    status, admin.id(), resposta.isBlank() ? null : resposta, id);
            NotificacaoServico.criar(c, (String) r[0], (Integer) r[1], "Atualização da sua denúncia",
                    status.equals("RESOLVIDA") ? "A equipe concluiu a análise da sua denúncia." : "Sua denúncia teve o status atualizado para " + status + ".", "/notificacoes");
            return Mapa.de("id", id, "status", status);
        });
    }

    public static Map<String, Object> alterarStatusConta(Usuario admin, String tipoBruto, int id, Map<String, Object> d) throws Exception {
        admin.exigirAdmin("Acesso exclusivo para administradores.");
        String tipo = String.valueOf(tipoBruto).trim().toUpperCase(Locale.ROOT);
        if (!tipo.equals("EMPRESA") && !tipo.equals("FREELANCER")) throw ApiException.invalido("Tipo de conta inválido.");
        String acao = String.valueOf(d.getOrDefault("acao", "BANIR")).trim().toUpperCase(Locale.ROOT);
        if (!acao.equals("BANIR") && !acao.equals("DESBANIR")) throw ApiException.invalido("Ação inválida.");
        String motivo = d.get("motivo") == null ? "" : String.valueOf(d.get("motivo")).trim();
        if (acao.equals("BANIR") && motivo.length() < 8) throw ApiException.invalido("Informe um motivo com pelo menos 8 caracteres para banir a conta.");
        if (motivo.length() > 1000) throw ApiException.invalido("O motivo deve ter até 1.000 caracteres.");
        return Bd.transacao(c -> {
            String tabela = tipo.equals("EMPRESA") ? "empresa" : "freelancer";
            String chave = tipo.equals("EMPRESA") ? "idEmpresa" : "idFreelancer";
            Object[] conta = Bd.um(c, "SELECT " + chave + ", email FROM " + tabela + " WHERE " + chave + " = ? FOR UPDATE",
                    rs -> new Object[]{rs.getInt(1), rs.getString(2)}, id);
            if (conta == null) throw ApiException.naoEncontrado("Conta não encontrada.");
            if (acao.equals("BANIR")) {
                Bd.atualizar(c, "INSERT INTO status_conta (usuarioTipo, usuarioId, status, motivo) VALUES (?, ?, 'BANIDA', ?) "
                        + "ON DUPLICATE KEY UPDATE status = 'BANIDA', motivo = VALUES(motivo), atualizadoEm = CURRENT_TIMESTAMP", tipo, id, motivo);
                NotificacaoServico.criar(c, tipo, id, "Conta suspensa", "Sua conta foi suspensa pela equipe de moderação. Motivo: " + motivo, null);
            } else {
                Bd.atualizar(c, "INSERT INTO status_conta (usuarioTipo, usuarioId, status, motivo) VALUES (?, ?, 'ATIVA', NULL) "
                        + "ON DUPLICATE KEY UPDATE status = 'ATIVA', motivo = NULL, atualizadoEm = CURRENT_TIMESTAMP", tipo, id);
                NotificacaoServico.criar(c, tipo, id, "Conta reativada", "Sua conta foi reativada pela equipe de moderação.", null);
            }
            return Mapa.de("tipo", tipo, "id", id, "status", acao.equals("BANIR") ? "BANIDA" : "ATIVA");
        });
    }
}
