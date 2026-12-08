package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/** RF010: avaliações de freelancers por empresas (RN066 a RN070). */
public final class AvaliacaoServico {

    private AvaliacaoServico() {}

    /**
     * RN067: a empresa só avalia se existir relação em contrata E ao menos uma demanda criada por ela (cria),
     * associada ao freelancer (trabalha), cujo contrato esteja "Concluído".
     */
    static boolean elegivel(Connection c, int empresaId, int freelancerId) throws SQLException {
        if (!Bd.existe(c, "SELECT 1 FROM contrata WHERE fk_empresa = ? AND fk_freelancer = ?", empresaId, freelancerId))
            return false;
        return Bd.existe(c,
                "SELECT 1 FROM cria cr JOIN trabalha t ON t.fk_demanda = cr.fk_demanda "
                + "JOIN contratos k ON k.fk_demanda = cr.fk_demanda "
                + "WHERE cr.fk_empresa = ? AND t.fk_freelancer = ? AND k.status = 'Concluído' LIMIT 1",
                empresaId, freelancerId);
    }

    /** RN066, RN068, RN069: nota inteira de 1 a 5; se o par já foi avaliado, atualiza o registro existente. */
    public static Map<String, Object> avaliar(Usuario u, int freelancerId, Object notaBruta) throws Exception {
        u.exigirEmpresa("Somente empresas podem avaliar freelancers.");
        int nota;
        try {
            nota = new BigDecimal(String.valueOf(notaBruta).trim()).intValueExact();
        } catch (RuntimeException e) {
            throw ApiException.invalido("A nota deve ser um número inteiro entre 1 e 5.");
        }
        if (nota < 1 || nota > 5) throw ApiException.invalido("A nota deve ser um número inteiro entre 1 e 5.");

        return Bd.transacao(c -> {
            if (!Bd.existe(c, "SELECT 1 FROM freelancer WHERE idFreelancer = ?", freelancerId))
                throw ApiException.naoEncontrado("Freelancer não encontrado.");
            if (!elegivel(c, u.id(), freelancerId))
                throw ApiException.regra("Você só pode avaliar um freelancer após concluir um contrato com ele.");
            Integer existente = Bd.um(c, "SELECT idAvalia FROM avalia WHERE fk_empresa = ? AND fk_freelancer = ? FOR UPDATE",
                    rs -> rs.getInt(1), u.id(), freelancerId);
            if (existente == null) {
                Bd.atualizar(c, "INSERT INTO avalia (nota, fk_empresa, fk_freelancer) VALUES (?, ?, ?)", nota, u.id(), freelancerId);
            } else {
                Bd.atualizar(c, "UPDATE avalia SET nota = ? WHERE idAvalia = ?", nota, existente);
            }
            return Mapa.de("nota", nota, "atualizada", existente != null, "score", ScoreNL.de(c, freelancerId).json());
        });
    }
}
