package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.sql.Connection;
import java.util.Map;

/** Fluxo real de candidatura: o freelancer solicita e a empresa responsável decide. */
public final class CandidaturaServico {
    private CandidaturaServico() {}

    public static Map<String, Object> candidatar(Usuario u, int demandaId, Map<String, Object> dados) throws Exception {
        u.exigirFreelancer("Somente freelancers podem se candidatar a demandas.");
        String mensagem = Validador.texto(dados.get("mensagem"));
        if (mensagem.length() > 2000) throw ApiException.invalido("A apresentação deve ter no máximo 2.000 caracteres.");

        int id = Bd.transacao(c -> {
            if (!Bd.existe(c, "SELECT 1 FROM demanda WHERE idDemanda = ?", demandaId))
                throw ApiException.naoEncontrado("Demanda não encontrada.");
            Integer empresaId = Bd.um(c, "SELECT fk_empresa FROM cria WHERE fk_demanda = ?", rs -> rs.getInt(1), demandaId);
            if (empresaId == null) throw ApiException.regra("Esta demanda ainda não possui uma empresa responsável.");
            String freelaNome = Bd.um(c, "SELECT nome FROM freelancer WHERE idFreelancer = ?", rs -> rs.getString(1), u.id());
            String demandaNome = Bd.um(c, "SELECT nome FROM demanda WHERE idDemanda = ?", rs -> rs.getString(1), demandaId);
            if (DemandaServico.associado(c, u.id(), demandaId))
                throw ApiException.conflito("Você já está associado a esta demanda.");
            boolean modoSquad = Bd.um(c, "SELECT modoSquad FROM demanda WHERE idDemanda = ?", rs -> rs.getBoolean(1), demandaId);
            if (modoSquad && !Bd.existe(c, "SELECT 1 FROM assinatura_squad WHERE fk_freelancer = ? AND status = 'ATIVA' AND (fim IS NULL OR fim >= CURRENT_DATE)", u.id()))
                throw ApiException.regra("Esta demanda aceita equipes pelo Modo Squad. Ative sua assinatura Squad antes de se candidatar.");
            if (!modoSquad && Bd.existe(c, "SELECT 1 FROM trabalha WHERE fk_demanda = ?", demandaId))
                throw ApiException.conflito("Esta demanda já possui um freelancer responsável.");

            Integer atual = Bd.um(c,
                    "SELECT idCandidatura FROM candidatura WHERE fk_freelancer = ? AND fk_demanda = ? FOR UPDATE",
                    rs -> rs.getInt(1), u.id(), demandaId);
            if (atual != null) {
                String status = Bd.um(c, "SELECT status FROM candidatura WHERE idCandidatura = ?", rs -> rs.getString(1), atual);
                if ("PENDENTE".equals(status) || "ACEITA".equals(status))
                    throw ApiException.conflito("Você já enviou uma candidatura para esta demanda.");
                Bd.atualizar(c, "UPDATE candidatura SET mensagem = ?, status = 'PENDENTE', atualizadaEm = CURRENT_TIMESTAMP WHERE idCandidatura = ?",
                        mensagem, atual);
                NotificacaoServico.criar(c, Tipo.EMPRESA.name(), empresaId, "Nova candidatura recebida",
                        freelaNome + " se candidatou à demanda " + demandaNome + ".", "/mural");
                return atual;
            }
            int novo = Bd.inserir(c,
                    "INSERT INTO candidatura (fk_freelancer, fk_demanda, mensagem, status) VALUES (?, ?, ?, 'PENDENTE')",
                    u.id(), demandaId, mensagem);
            NotificacaoServico.criar(c, Tipo.EMPRESA.name(), empresaId, "Nova candidatura recebida",
                    freelaNome + " se candidatou à demanda " + demandaNome + ".", "/mural");
            return novo;
        });
        return Mapa.de("id", id, "status", "PENDENTE", "mensagem", "Candidatura enviada para análise da empresa.");
    }

    public static Map<String, Object> aceitar(Usuario u, int candidaturaId) throws Exception {
        u.exigirEmpresa("Somente empresas podem aceitar candidaturas.");
        Bd.transacao(c -> {
            Linha l = carregarEAutorizar(c, u, candidaturaId);
            if (!"PENDENTE".equals(l.status())) throw ApiException.regra("Esta candidatura já foi analisada.");
            boolean squad = Bd.um(c, "SELECT modoSquad FROM demanda WHERE idDemanda = ? FOR UPDATE", rs -> rs.getBoolean(1), l.demandaId());
            int limite = squad ? Integer.MAX_VALUE : 1;
            int atuais = Bd.um(c, "SELECT COUNT(*) FROM trabalha WHERE fk_demanda = ?", rs -> rs.getInt(1), l.demandaId());
            if (atuais >= limite) throw ApiException.regra(squad ? "A demanda está indisponível para novas candidaturas." : "Esta demanda já possui um freelancer responsável. Ative o Modo Squad para permitir uma equipe.");
            if (squad && !Bd.existe(c, "SELECT 1 FROM assinatura_squad WHERE fk_freelancer = ? AND status='ATIVA' AND (fim IS NULL OR fim >= CURRENT_DATE)", l.freelancerId()))
                throw ApiException.regra("O candidato não possui uma assinatura Squad ativa.");
            if (!DemandaServico.associado(c, l.freelancerId(), l.demandaId())) {
                Bd.atualizar(c, "INSERT INTO trabalha (fk_freelancer, fk_demanda) VALUES (?, ?)", l.freelancerId(), l.demandaId());
            }
            if (!Bd.existe(c, "SELECT 1 FROM contrata WHERE fk_empresa = ? AND fk_freelancer = ?", u.id(), l.freelancerId())) {
                Bd.atualizar(c, "INSERT INTO contrata (fk_empresa, fk_freelancer) VALUES (?, ?)", u.id(), l.freelancerId());
            }
            Integer chat = Bd.um(c, "SELECT idChat FROM chat WHERE fk_demanda = ?", rs -> rs.getInt(1), l.demandaId());
            if (chat != null && !Bd.existe(c, "SELECT 1 FROM tem WHERE fk_freelancer = ? AND fk_chat = ?", l.freelancerId(), chat)) {
                Bd.atualizar(c, "INSERT INTO tem (fk_freelancer, fk_chat) VALUES (?, ?)", l.freelancerId(), chat);
            }
            Bd.atualizar(c, "UPDATE candidatura SET status = 'ACEITA', atualizadaEm = CURRENT_TIMESTAMP WHERE idCandidatura = ?", candidaturaId);
            String demandaNome = Bd.um(c, "SELECT nome FROM demanda WHERE idDemanda = ?", rs -> rs.getString(1), l.demandaId());
            NotificacaoServico.criar(c, Tipo.FREELANCER.name(), l.freelancerId(), "Candidatura aceita",
                    "Sua candidatura para " + demandaNome + " foi aceita. Você foi associado à demanda.", "/mural");
            return null;
        });
        return Mapa.de("id", candidaturaId, "status", "ACEITA", "mensagem", "Freelancer associado à demanda com sucesso.");
    }

    public static Map<String, Object> recusar(Usuario u, int candidaturaId) throws Exception {
        u.exigirEmpresa("Somente empresas podem recusar candidaturas.");
        Bd.transacao(c -> {
            Linha l = carregarEAutorizar(c, u, candidaturaId);
            if (!"PENDENTE".equals(l.status())) throw ApiException.regra("Esta candidatura já foi analisada.");
            Bd.atualizar(c, "UPDATE candidatura SET status = 'RECUSADA', atualizadaEm = CURRENT_TIMESTAMP WHERE idCandidatura = ?", candidaturaId);
            String demandaNome = Bd.um(c, "SELECT nome FROM demanda WHERE idDemanda = ?", rs -> rs.getString(1), l.demandaId());
            NotificacaoServico.criar(c, Tipo.FREELANCER.name(), l.freelancerId(), "Atualização da candidatura",
                    "Sua candidatura para " + demandaNome + " não foi selecionada desta vez.", "/mural");
            return null;
        });
        return Mapa.de("id", candidaturaId, "status", "RECUSADA", "mensagem", "Candidatura recusada.");
    }

    private record Linha(int demandaId, int freelancerId, String status) {}

    private static Linha carregarEAutorizar(Connection c, Usuario u, int candidaturaId) throws Exception {
        Linha l = Bd.um(c,
                "SELECT ca.fk_demanda, ca.fk_freelancer, ca.status FROM candidatura ca " +
                "JOIN cria cr ON cr.fk_demanda = ca.fk_demanda WHERE ca.idCandidatura = ? AND cr.fk_empresa = ? FOR UPDATE",
                rs -> new Linha(rs.getInt(1), rs.getInt(2), rs.getString(3)), candidaturaId, u.id());
        if (l == null) throw ApiException.naoEncontrado("Candidatura não encontrada para uma demanda da sua empresa.");
        return l;
    }
}
