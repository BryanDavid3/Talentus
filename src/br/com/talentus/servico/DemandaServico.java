package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** RF005 (demandas) e RF006 (associação/contratação de freelancers). */
public final class DemandaServico {

    private DemandaServico() {}

    // ------------------------------------------------------------------ utilitários compartilhados

    /** Devolve o id da empresa criadora (tabela cria) ou 404 se a demanda não existir. */
    static int empresaDaDemanda(Connection c, int demandaId) throws SQLException {
        Integer e = Bd.um(c, "SELECT fk_empresa FROM cria WHERE fk_demanda = ?", rs -> rs.getInt(1), demandaId);
        if (e == null) throw ApiException.naoEncontrado("Demanda não encontrada.");
        return e;
    }

    /** Exige que o usuário seja a empresa responsável pela demanda (tabela cria). */
    static void exigirResponsavel(Connection c, Usuario u, int demandaId, String mensagem) throws SQLException {
        int dono = empresaDaDemanda(c, demandaId);
        if (!u.empresa() || u.id() != dono) throw ApiException.proibido(mensagem);
    }

    static boolean associado(Connection c, int freelancerId, int demandaId) throws SQLException {
        return Bd.existe(c, "SELECT 1 FROM trabalha WHERE fk_freelancer = ? AND fk_demanda = ?", freelancerId, demandaId);
    }

    private static boolean rsBool(Object v) { return Boolean.TRUE.equals(v); }

    private static long dias(LocalDate ini, LocalDate fim) {
        return ChronoUnit.DAYS.between(ini, fim) + 1;
    }

    private record Campos(String nome, LocalDate inicio, LocalDate fim, BigDecimal valor, String foto, String area, boolean squad) {}

    /** RN027 a RN030. */
    private static Campos validar(Map<String, Object> d) throws Exception {
        String nome = Validador.nome(d.get("nome"), "O nome da demanda");
        LocalDate ini = Validador.data(d.get("dataInicio"), "A data de início");
        LocalDate fim = Validador.data(d.get("dataFim"), "A data de término");
        if (fim.isBefore(ini)) throw ApiException.invalido("A data de término deve ser igual ou posterior à data de início.");
        BigDecimal valor = Validador.dinheiro(d.get("valor"), "O valor");
        if (valor.signum() <= 0) throw ApiException.invalido("O valor da demanda deve ser maior que zero.");
        String foto = Validador.texto(d.get("fotoExemplo"));
        if (!foto.isBlank() && !foto.startsWith("/uploads/demandas/") && !foto.startsWith("/media/demands/"))
            throw ApiException.invalido("A imagem da demanda deve ser enviada pelo formulário.");
        String area = Validador.texto(d.get("areaAtuacao"));
        if (area.isBlank()) throw ApiException.invalido("Selecione a área de atuação da demanda.");
        boolean areaExiste = false;
        try (Connection c = br.com.talentus.db.Conexao.obter(); java.sql.PreparedStatement ps = c.prepareStatement("SELECT 1 FROM area_atuacao WHERE nome = ?")) {
            ps.setString(1, area); try (java.sql.ResultSet rs = ps.executeQuery()) { areaExiste = rs.next(); }
        }
        if (!areaExiste) throw ApiException.invalido("A área selecionada não existe no catálogo.");
        boolean squad = Boolean.TRUE.equals(d.get("modoSquad")) || "true".equalsIgnoreCase(String.valueOf(d.get("modoSquad")));
        return new Campos(nome, ini, fim, valor, foto, area, squad);
    }

    // ------------------------------------------------------------------ RF005

    /** RN026, RN031, RN032: só empresa cadastra; grava demanda + cria na mesma transação. */
    public static Map<String, Object> criar(Usuario u, Map<String, Object> d) throws Exception {
        u.exigirEmpresa("Somente empresas podem cadastrar demandas.");
        Campos f = validar(d);
        if (f.foto().isBlank()) throw ApiException.invalido("Envie uma foto de exemplo para publicar a demanda.");
        return Bd.transacao(c -> {
            int id = Bd.inserir(c, "INSERT INTO demanda (nome, dataInicio, dataFim, valor, fotoExemplo, areaAtuacao, modoSquad) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    f.nome(), f.inicio(), f.fim(), f.valor(), f.foto(), f.area(), f.squad());
            Bd.atualizar(c, "INSERT INTO cria (fk_empresa, fk_demanda) VALUES (?, ?)", u.id(), id);
            // O cofre é criado junto da demanda; o depósito só pode ser confirmado após conferência do pagamento.
            int cofre = Bd.inserir(c, "INSERT INTO cofre (quantia, fk_demanda, status) VALUES (?, ?, 'AGUARDANDO_DEPOSITO')", f.valor(), id);
            Bd.atualizar(c, "INSERT INTO cofre_movimentacao (fk_cofre, tipo, quantia, observacao) VALUES (?, 'RESERVA_CRIADA', ?, ?)", cofre, f.valor(), "Valor da demanda reservado no Cofre Talentus; aguardando confirmação do depósito.");
            return Mapa.de("id", id, "cofre", "AGUARDANDO_DEPOSITO");
        });
    }

    /** RN033/RN034: todos os autenticados consultam; "minhas" filtra pela empresa (cria) ou pelo freelancer (trabalha). */
    public static List<Map<String, Object>> listar(Usuario u, boolean minhas) throws Exception {
        return Bd.executar(c -> {
            StringBuilder sql = new StringBuilder(
                    "SELECT d.idDemanda, d.nome, d.dataInicio, d.dataFim, d.valor, d.fotoExemplo, d.areaAtuacao, d.modoSquad, e.idEmpresa, e.nome AS empresa, pm.fotoPerfil AS empresaFoto, "
                    + "k.status AS contrato, "
                    + "(SELECT COUNT(*) FROM trabalha t WHERE t.fk_demanda = d.idDemanda) AS qtdFree, "
                    + "(SELECT COUNT(*) FROM candidatura ca WHERE ca.fk_demanda = d.idDemanda AND ca.status = 'PENDENTE') AS qtdCandidaturas, "
                    + "EXISTS (SELECT 1 FROM chat ch WHERE ch.fk_demanda = d.idDemanda) AS temChat "
                    + "FROM demanda d "
                    + "JOIN cria cr ON cr.fk_demanda = d.idDemanda "
                     + "JOIN empresa e ON e.idEmpresa = cr.fk_empresa "
                    + "LEFT JOIN perfil_empresa pm ON pm.fk_empresa = e.idEmpresa "
                    + "LEFT JOIN contratos k ON k.fk_demanda = d.idDemanda "
                    + "WHERE NOT EXISTS (SELECT 1 FROM status_conta sc WHERE sc.usuarioTipo = 'EMPRESA' AND sc.usuarioId = e.idEmpresa AND sc.status = 'BANIDA') ");
            List<Object> args = new ArrayList<>();
            if (minhas) {
                if (u.empresa()) {
                    sql.append("AND cr.fk_empresa = ? ");
                } else {
                    sql.append("AND EXISTS (SELECT 1 FROM trabalha t2 WHERE t2.fk_demanda = d.idDemanda AND t2.fk_freelancer = ?) ");
                }
                args.add(u.id());
            }
            sql.append("ORDER BY d.idDemanda DESC");
            List<Map<String, Object>> itens = Bd.listar(c, sql.toString(), rs -> {
                LocalDate ini = rs.getObject("dataInicio", LocalDate.class);
                LocalDate fim = rs.getObject("dataFim", LocalDate.class);
                return Mapa.de(
                        "id", rs.getInt("idDemanda"),
                        "nome", rs.getString("nome"), "fotoExemplo", rs.getString("fotoExemplo"), "areaAtuacao", rs.getString("areaAtuacao"), "modoSquad", rs.getBoolean("modoSquad"),
                        "dataInicio", ini, "dataFim", fim, "dias", dias(ini, fim),
                        "valor", rs.getBigDecimal("valor"),
                        "empresa", Mapa.de("id", rs.getInt("idEmpresa"), "nome", rs.getString("empresa"), "fotoPerfil", rs.getString("empresaFoto")),
                        "contrato", rs.getString("contrato"),
                        "qtdFreelancers", rs.getInt("qtdFree"),
                        "qtdCandidaturas", rs.getInt("qtdCandidaturas"),
                        "temChat", rs.getInt("temChat") == 1,
                        "souResponsavel", u.empresa() && u.id() == rs.getInt("idEmpresa"),
                        "freelancers", new ArrayList<String>());
            }, args.toArray());

            // nomes dos primeiros freelancers de cada demanda (para os avatares do card)
            Map<Integer, Map<String, Object>> porId = new HashMap<>();
            for (Map<String, Object> it : itens) porId.put((Integer) it.get("id"), it);
            Bd.listar(c, "SELECT t.fk_demanda, f.nome FROM trabalha t JOIN freelancer f ON f.idFreelancer = t.fk_freelancer "
                    + "ORDER BY f.nome", rs -> {
                Map<String, Object> it = porId.get(rs.getInt(1));
                if (it != null) {
                    @SuppressWarnings("unchecked")
                    List<String> nomes = (List<String>) it.get("freelancers");
                    if (nomes.size() < 4) nomes.add(rs.getString(2));
                }
                return null;
            });
            return itens;
        });
    }

    public static Map<String, Object> detalhar(Usuario u, int id) throws Exception {
        return Bd.executar(c -> {
            Map<String, Object> d = Bd.um(c,
                    "SELECT d.idDemanda, d.nome, d.dataInicio, d.dataFim, d.valor, d.fotoExemplo, d.areaAtuacao, d.modoSquad, e.idEmpresa, e.nome AS empresa, pm.fotoPerfil AS empresaFoto "
                    + "FROM demanda d JOIN cria cr ON cr.fk_demanda = d.idDemanda JOIN empresa e ON e.idEmpresa = cr.fk_empresa "
                    + "LEFT JOIN perfil_empresa pm ON pm.fk_empresa = e.idEmpresa WHERE d.idDemanda = ? "
                    + "AND NOT EXISTS (SELECT 1 FROM status_conta sc WHERE sc.usuarioTipo = 'EMPRESA' AND sc.usuarioId = e.idEmpresa AND sc.status = 'BANIDA')", rs -> {
                        LocalDate ini = rs.getObject("dataInicio", LocalDate.class);
                        LocalDate fim = rs.getObject("dataFim", LocalDate.class);
                        return Mapa.de("id", rs.getInt("idDemanda"), "nome", rs.getString("nome"),
                                "dataInicio", ini, "dataFim", fim, "dias", dias(ini, fim),
                                "valor", rs.getBigDecimal("valor"), "fotoExemplo", rs.getString("fotoExemplo"), "areaAtuacao", rs.getString("areaAtuacao"), "modoSquad", rs.getBoolean("modoSquad"),
                                "empresa", Mapa.de("id", rs.getInt("idEmpresa"), "nome", rs.getString("empresa"), "fotoPerfil", rs.getString("empresaFoto")));
                    }, id);
            if (d == null) throw ApiException.naoEncontrado("Demanda não encontrada.");

            @SuppressWarnings("unchecked")
            int donoId = (Integer) ((Map<String, Object>) d.get("empresa")).get("id");
            boolean responsavel = u.empresa() && u.id() == donoId;
            boolean eAssociado = u.freelancer() && associado(c, u.id(), id);

            // freelancers associados (RN040) com Score NL
            List<Integer> ids = new ArrayList<>();
            List<Map<String, Object>> frees = Bd.listar(c,
                    "SELECT f.idFreelancer, f.nome, pm.fotoPerfil FROM trabalha t JOIN freelancer f ON f.idFreelancer = t.fk_freelancer "
                    + "LEFT JOIN perfil_freelancer pm ON pm.fk_freelancer = f.idFreelancer "
                    + "WHERE t.fk_demanda = ? ORDER BY f.nome", rs -> {
                        ids.add(rs.getInt(1));
                        return Mapa.de("id", rs.getInt(1), "nome", rs.getString(2), "fotoPerfil", rs.getString(3));
                    }, id);
            Map<Integer, ScoreNL.Resultado> scores = ScoreNL.calcular(c, ids);
            for (Map<String, Object> f : frees) f.put("score", scores.get((Integer) f.get("id")).json());
            d.put("freelancers", frees);

            // A empresa responsável vê as candidaturas pendentes; o freelancer vê apenas a própria.
            if (responsavel) {
                List<Map<String, Object>> candidaturas = Bd.listar(c,
                        "SELECT ca.idCandidatura, ca.mensagem, ca.criadaEm, f.idFreelancer, f.nome, pm.fotoPerfil, pm.videoPitch " +
                        "FROM candidatura ca JOIN freelancer f ON f.idFreelancer = ca.fk_freelancer " +
                        "LEFT JOIN perfil_freelancer pm ON pm.fk_freelancer = f.idFreelancer " +
                        "WHERE ca.fk_demanda = ? AND ca.status = 'PENDENTE' ORDER BY ca.criadaEm ASC",
                        rs -> Mapa.de("id", rs.getInt("idCandidatura"), "mensagem", rs.getString("mensagem"),
                                "criadaEm", rs.getTimestamp("criadaEm"), "freelancerId", rs.getInt("idFreelancer"),
                                "nome", rs.getString("nome"), "fotoPerfil", rs.getString("fotoPerfil"),
                                "videoPitch", rs.getString("videoPitch")), id);
                d.put("candidaturas", candidaturas);
            } else {
                d.put("candidaturas", List.of());
            }
            Map<String, Object> minhaCandidatura = null;
            if (u.freelancer()) {
                minhaCandidatura = Bd.um(c, "SELECT idCandidatura, status, mensagem FROM candidatura WHERE fk_demanda = ? AND fk_freelancer = ?",
                        rs -> Mapa.de("id", rs.getInt(1), "status", rs.getString(2), "mensagem", rs.getString(3)), id, u.id());
            }
            d.put("minhaCandidatura", minhaCandidatura);

            Map<String, Object> contrato = Bd.um(c, "SELECT idContrato, status FROM contratos WHERE fk_demanda = ?",
                    rs -> Mapa.de("id", rs.getInt(1), "status", rs.getString(2)), id);
            String status = contrato == null ? null : (String) contrato.get("status");
            if (contrato != null) contrato.put("proximos", responsavel ? ContratoServico.proximos(status) : List.of());
            d.put("contrato", contrato);

            Map<String, Object> cofre = null;
            if (responsavel || eAssociado) {
                cofre = Bd.um(c, "SELECT idCofre, quantia, status, depositadaEm, liberadaEm FROM cofre WHERE fk_demanda = ?",
                        rs -> Mapa.de("id", rs.getInt(1), "quantia", rs.getBigDecimal(2), "status", rs.getString(3),
                                "depositadaEm", rs.getTimestamp(4), "liberadaEm", rs.getTimestamp(5)), id);
            }
            d.put("cofre", cofre);

            Integer chat = null;
            if (responsavel) {
                chat = Bd.um(c, "SELECT idChat FROM chat WHERE fk_demanda = ?", rs -> rs.getInt(1), id);
            } else if (eAssociado) {
                chat = Bd.um(c, "SELECT ch.idChat FROM chat ch JOIN tem t ON t.fk_chat = ch.idChat "
                        + "WHERE ch.fk_demanda = ? AND t.fk_freelancer = ?", rs -> rs.getInt(1), id, u.id());
            }
            d.put("chatId", chat);

            d.put("permissoes", Mapa.de(
                    "responsavel", responsavel,
                    "associado", eAssociado,
                    "podeEditar", responsavel && contrato == null,                       // RN035
                    "podeAssociar", false,                                         // RN037
                    "podeCandidatar", u.freelancer() && !eAssociado && frees.size() < (rsBool(d.get("modoSquad")) ? 20 : 1) && (minhaCandidatura == null ||
                            !("PENDENTE".equals(minhaCandidatura.get("status")) || "ACEITA".equals(minhaCandidatura.get("status")))),
                    "podeCriarContrato", responsavel && contrato == null && !frees.isEmpty(), // RN045/RN046/RN047
                    "podeCofre", responsavel));                                          // RN056
            return d;
        });
    }

    /** RN035: só a empresa responsável edita, e somente enquanto não houver contrato. */
    public static Map<String, Object> editar(Usuario u, int id, Map<String, Object> d) throws Exception {
        u.exigirEmpresa("Somente a empresa responsável pode editar a demanda.");
        Campos f = validar(d);
        Bd.transacao(c -> {
            exigirResponsavel(c, u, id, "Somente a empresa responsável pode editar a demanda.");
            if (Bd.existe(c, "SELECT 1 FROM contratos WHERE fk_demanda = ?", id))
                throw ApiException.regra("A demanda não pode ser editada porque já possui contrato.");
            BigDecimal cofre = Bd.um(c, "SELECT quantia FROM cofre WHERE fk_demanda = ?", rs -> rs.getBigDecimal(1), id);
            if (cofre != null && f.valor().compareTo(cofre) < 0)
                throw ApiException.regra("O valor não pode ficar abaixo da quantia já registrada no Cofre (R$ " + cofre + ").");
            String fotoAtual = Bd.um(c, "SELECT fotoExemplo FROM demanda WHERE idDemanda = ?", rs -> rs.getString(1), id);
            String novaFoto = f.foto().isBlank() ? fotoAtual : f.foto();
            Bd.atualizar(c, "UPDATE demanda SET nome = ?, dataInicio = ?, dataFim = ?, valor = ?, fotoExemplo = ?, areaAtuacao = ?, modoSquad = ? WHERE idDemanda = ?",
                    f.nome(), f.inicio(), f.fim(), f.valor(), novaFoto, f.area(), f.squad(), id);
            return null;
        });
        return detalhar(u, id);
    }

    // ------------------------------------------------------------------ RF006

    /** Associação direta foi desativada: a empresa só pode aceitar uma candidatura criada pelo freelancer. */
    @Deprecated
    public static Map<String, Object> associar(Usuario u, int demandaId, Map<String, Object> d) {
        throw ApiException.proibido("A empresa não pode associar freelancers diretamente. Aguarde uma candidatura do próprio freelancer e aceite-a pela tela da demanda.");
    }

    /** Lista usada pela tela do Cofre: demandas da empresa (ou do freelancer) com a quantia registrada. */
    public static List<Map<String, Object>> cofres(Usuario u) throws Exception {
        return Bd.executar(c -> {
            String filtro = u.empresa()
                    ? "WHERE cr.fk_empresa = ? "
                    : "WHERE EXISTS (SELECT 1 FROM trabalha t WHERE t.fk_demanda = d.idDemanda AND t.fk_freelancer = ?) ";
            return Bd.listar(c,
                    "SELECT d.idDemanda, d.nome, d.valor, e.nome AS empresa, k.status AS contrato, cf.quantia, cf.status "
                    + "FROM demanda d JOIN cria cr ON cr.fk_demanda = d.idDemanda JOIN empresa e ON e.idEmpresa = cr.fk_empresa "
                    + "LEFT JOIN contratos k ON k.fk_demanda = d.idDemanda LEFT JOIN cofre cf ON cf.fk_demanda = d.idDemanda "
                    + filtro + "ORDER BY d.idDemanda DESC",
                    rs -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", rs.getInt("idDemanda"));
                        m.put("nome", rs.getString("nome"));
                        m.put("valor", rs.getBigDecimal("valor"));
                        m.put("empresa", rs.getString("empresa"));
                        m.put("contrato", rs.getString("contrato"));
                        m.put("quantia", rs.getBigDecimal("quantia"));
                        m.put("status", rs.getString("status"));
                        return m;
                    }, u.id());
        });
    }
}
