package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** Cofre por demanda com trilha de auditoria. A confirmação administrativa pressupõe conferência externa do pagamento. */
public final class CofreServico {
    private CofreServico() {}

    private static BigDecimal validarQuantia(Connection c, int demandaId, Object bruto) throws Exception {
        BigDecimal q = Validador.dinheiro(bruto, "A quantia");
        if (q.signum() < 0) throw ApiException.invalido("A quantia deve ser maior ou igual a zero.");
        BigDecimal valor = Bd.um(c, "SELECT valor FROM demanda WHERE idDemanda = ?", rs -> rs.getBigDecimal(1), demandaId);
        if (valor == null) throw ApiException.naoEncontrado("Demanda não encontrada.");
        if (q.compareTo(valor) > 0) throw ApiException.regra("A quantia não pode ser superior ao valor total da demanda.");
        return q;
    }

    /** Compatibilidade para instalações antigas; em novas demandas o registro nasce automaticamente com a demanda. */
    public static Map<String, Object> registrar(Usuario u, int demandaId, Object quantia) throws Exception {
        u.exigirEmpresa("Somente a empresa responsável pode registrar o valor do cofre.");
        return Bd.transacao(c -> {
            DemandaServico.exigirResponsavel(c, u, demandaId, "Somente a empresa responsável pela demanda pode registrar o valor do cofre.");
            if (Bd.existe(c, "SELECT 1 FROM cofre WHERE fk_demanda = ?", demandaId))
                throw ApiException.conflito("O cofre desta demanda já existe. O valor é definido na publicação.");
            BigDecimal q = validarQuantia(c, demandaId, quantia);
            int id = Bd.inserir(c, "INSERT INTO cofre (quantia, fk_demanda, status) VALUES (?, ?, 'AGUARDANDO_DEPOSITO')", q, demandaId);
            Bd.atualizar(c, "INSERT INTO cofre_movimentacao (fk_cofre,tipo,quantia,observacao) VALUES (?,'RESERVA_CRIADA',?,?)", id, q, "Reserva registrada; aguardando confirmação de depósito.");
            return Mapa.de("id", id, "quantia", q, "status", "AGUARDANDO_DEPOSITO");
        });
    }

    /** Ajuste de orçamento só antes de haver confirmação de depósito e contrato. */
    public static Map<String, Object> atualizar(Usuario u, int demandaId, Object quantia) throws Exception {
        u.exigirEmpresa("Somente a empresa responsável pode atualizar o valor do cofre.");
        return Bd.transacao(c -> {
            DemandaServico.exigirResponsavel(c, u, demandaId, "Somente a empresa responsável pela demanda pode atualizar o valor do cofre.");
            Object[] estado = Bd.um(c, "SELECT idCofre,status FROM cofre WHERE fk_demanda = ? FOR UPDATE", rs -> new Object[]{rs.getInt(1),rs.getString(2)}, demandaId);
            if (estado == null) throw ApiException.naoEncontrado("Cofre não encontrado.");
            if (!"AGUARDANDO_DEPOSITO".equals(estado[1]) || Bd.existe(c,"SELECT 1 FROM contratos WHERE fk_demanda=?",demandaId))
                throw ApiException.regra("O cofre não pode ser alterado depois da confirmação do depósito ou início do contrato.");
            BigDecimal q = validarQuantia(c, demandaId, quantia);
            Bd.atualizar(c, "UPDATE cofre SET quantia = ? WHERE fk_demanda = ?", q, demandaId);
            Bd.atualizar(c, "INSERT INTO cofre_movimentacao (fk_cofre,tipo,quantia,observacao) VALUES (?,'VALOR_ATUALIZADO',?,?)", estado[0], q, "Valor reservado atualizado antes do depósito.");
            return Mapa.de("quantia", q, "status", "AGUARDANDO_DEPOSITO");
        });
    }

    /** Chamado dentro da mesma transação que conclui o contrato. */
    static void prepararLiberacao(Connection c, int demandaId) throws Exception {
        Object[] cofre = Bd.um(c, "SELECT idCofre, quantia, status FROM cofre WHERE fk_demanda=? FOR UPDATE",
                rs -> new Object[]{rs.getInt(1),rs.getBigDecimal(2),rs.getString(3)}, demandaId);
        if (cofre == null) return;
        int id = (Integer) cofre[0];
        String status = (String) cofre[2];
        if (!"DEPOSITADO".equals(status)) {
            Bd.atualizar(c, "UPDATE cofre SET status='CONCLUIDO_AGUARDANDO_DEPOSITO' WHERE idCofre=?", id);
            return;
        }
        int qtd = Bd.um(c, "SELECT COUNT(*) FROM trabalha WHERE fk_demanda=?", rs -> rs.getInt(1), demandaId);
        if (qtd == 1) {
            int freelancer = Bd.um(c, "SELECT fk_freelancer FROM trabalha WHERE fk_demanda=?", rs -> rs.getInt(1), demandaId);
            Bd.atualizar(c, "UPDATE cofre SET status='LIBERADO', responsavelFreelancer=?, liberadaEm=CURRENT_TIMESTAMP WHERE idCofre=?", freelancer, id);
            Bd.atualizar(c, "INSERT INTO cofre_movimentacao (fk_cofre,tipo,quantia,observacao) VALUES (?,'LIBERACAO_REGISTRADA',?,?)", id, cofre[1], "Demanda concluída; valor destinado ao freelancer responsável. Transferência financeira externa deve ser processada pelo operador.");
        } else if (qtd > 1) {
            Bd.atualizar(c, "UPDATE cofre SET status='AGUARDANDO_DIVISAO' WHERE idCofre=?", id);
        }
    }

    /** Administrador confirma depósito após conferir a entrada fora da aplicação. */
    public static Map<String,Object> confirmarDeposito(Usuario u, int demandaId) throws Exception {
        if (!u.admin()) throw ApiException.proibido("Somente o administrador pode confirmar depósitos do Cofre.");
        return Bd.transacao(c -> {
            Object[] row = Bd.um(c,"SELECT idCofre,quantia,status FROM cofre WHERE fk_demanda=? FOR UPDATE",rs->new Object[]{rs.getInt(1),rs.getBigDecimal(2),rs.getString(3)},demandaId);
            if (row == null) throw ApiException.naoEncontrado("Cofre não encontrado.");
            if (!"AGUARDANDO_DEPOSITO".equals(row[2]) && !"CONCLUIDO_AGUARDANDO_DEPOSITO".equals(row[2]))
                throw ApiException.regra("O cofre não está aguardando confirmação de depósito.");
            int id = (Integer) row[0];
            Bd.atualizar(c,"UPDATE cofre SET status='DEPOSITADO',depositadaEm=CURRENT_TIMESTAMP WHERE idCofre=?",id);
            Bd.atualizar(c,"INSERT INTO cofre_movimentacao (fk_cofre,tipo,quantia,observacao,realizadaPor) VALUES (?,'DEPOSITO_CONFIRMADO',?,?,?)",id,row[1],"Depósito conferido pelo administrador.",u.id());
            if (Bd.existe(c,"SELECT 1 FROM contratos WHERE fk_demanda=? AND status='Concluído'",demandaId)) prepararLiberacao(c,demandaId);
            String atual = Bd.um(c,"SELECT status FROM cofre WHERE idCofre=?",rs->rs.getString(1),id);
            return Mapa.de("demandaId",demandaId,"status",atual,"quantia",row[1]);
        });
    }

    public static List<Map<String,Object>> listarAdmin(Usuario u) throws Exception {
        if (!u.admin()) throw ApiException.proibido("Somente o administrador pode consultar todos os cofres.");
        return Bd.executar(c -> Bd.listar(c,"SELECT cf.idCofre,cf.fk_demanda,d.nome,d.valor,cf.quantia,cf.status,e.nome empresa " +
                "FROM cofre cf JOIN demanda d ON d.idDemanda=cf.fk_demanda JOIN cria cr ON cr.fk_demanda=d.idDemanda JOIN empresa e ON e.idEmpresa=cr.fk_empresa ORDER BY cf.idCofre DESC",
                rs->Mapa.de("id",rs.getInt(1),"demandaId",rs.getInt(2),"demanda",rs.getString(3),"valor",rs.getBigDecimal(4),"quantia",rs.getBigDecimal(5),"status",rs.getString(6),"empresa",rs.getString(7))));
    }
}
