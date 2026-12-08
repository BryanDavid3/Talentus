package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.util.List;
import java.util.Map;

/** RF007: contratos (RN044 a RN051). */
public final class ContratoServico {

    public static final String AGUARDANDO = "Aguardando Início";
    public static final String ANDAMENTO = "Em Andamento";
    public static final String CONCLUIDO = "Concluído";
    public static final String CANCELADO = "Cancelado";

    /** RN048: únicos estados aceitos. */
    public static final List<String> STATUS = List.of(AGUARDANDO, ANDAMENTO, CONCLUIDO, CANCELADO);

    private ContratoServico() {}

    /** RN049: transições permitidas. Concluído e Cancelado são finais. */
    public static List<String> proximos(String atual) {
        if (AGUARDANDO.equals(atual)) return List.of(ANDAMENTO, CANCELADO);
        if (ANDAMENTO.equals(atual)) return List.of(CONCLUIDO, CANCELADO);
        return List.of();
    }

    /** RN044 a RN047, RN050: registra o contrato da demanda com o estado inicial "Aguardando Início". */
    public static Map<String, Object> criar(Usuario u, int demandaId) throws Exception {
        u.exigirEmpresa("Somente a empresa responsável pode registrar o contrato.");
        return Bd.transacao(c -> {
            DemandaServico.exigirResponsavel(c, u, demandaId, "Somente a empresa responsável pela demanda pode registrar o contrato.");
            if (!Bd.existe(c, "SELECT 1 FROM trabalha WHERE fk_demanda = ?", demandaId))           // RN046
                throw ApiException.regra("A empresa precisa aceitar uma candidatura enviada pelo freelancer antes de registrar o contrato.");
            if (Bd.existe(c, "SELECT 1 FROM contratos WHERE fk_demanda = ?", demandaId))           // RN047
                throw ApiException.conflito("Esta demanda já possui contrato.");
            int id = Bd.inserir(c, "INSERT INTO contratos (status, fk_demanda) VALUES (?, ?)", AGUARDANDO, demandaId);
            return Mapa.de("id", id, "status", AGUARDANDO);
        });
    }

    /** RN048 a RN050: atualização de estado respeitando as transições. */
    public static Map<String, Object> atualizarStatus(Usuario u, int demandaId, Object novoBruto) throws Exception {
        u.exigirEmpresa("Somente a empresa responsável pode atualizar o contrato.");
        String novo = Validador.texto(novoBruto);
        if (!STATUS.contains(novo)) throw ApiException.invalido("Estado de contrato inválido.");
        return Bd.transacao(c -> {
            DemandaServico.exigirResponsavel(c, u, demandaId, "Somente a empresa responsável pela demanda pode atualizar o contrato.");
            String atual = Bd.um(c, "SELECT status FROM contratos WHERE fk_demanda = ? FOR UPDATE",
                    rs -> rs.getString(1), demandaId);
            if (atual == null) throw ApiException.naoEncontrado("Esta demanda ainda não possui contrato.");
            if (!proximos(atual).contains(novo))
                throw ApiException.regra("Transição não permitida: de \"" + atual + "\" para \"" + novo + "\".");
            Bd.atualizar(c, "UPDATE contratos SET status = ? WHERE fk_demanda = ?", novo, demandaId);
            if (CONCLUIDO.equals(novo)) CofreServico.prepararLiberacao(c, demandaId);
            return Mapa.de("status", novo, "proximos", proximos(novo));
        });
    }
}
