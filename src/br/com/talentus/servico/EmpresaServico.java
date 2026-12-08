package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;

import java.util.List;
import java.util.Map;

/** Perfil público da empresa e catálogo de oportunidades publicadas por ela. */
public final class EmpresaServico {
    private EmpresaServico() {}

    /** Diretório público de empresas para a barra de pesquisa. */
    public static List<Map<String,Object>> listar(String termo) throws Exception {
        String q = termo == null ? "" : termo.trim();
        return Bd.executar(c -> Bd.listar(c,
                "SELECT e.idEmpresa,e.nome,pm.fotoPerfil,ed.bio,ed.setor,ed.cidade,(SELECT COUNT(*) FROM demanda d JOIN cria cr ON cr.fk_demanda=d.idDemanda LEFT JOIN contratos k ON k.fk_demanda=d.idDemanda WHERE cr.fk_empresa=e.idEmpresa AND (k.status IS NULL OR k.status NOT IN ('Concluído','Cancelado'))) qtdDemandas " +
                "FROM empresa e LEFT JOIN perfil_empresa pm ON pm.fk_empresa=e.idEmpresa LEFT JOIN empresa_detalhes ed ON ed.fk_empresa=e.idEmpresa " +
                "WHERE (?='' OR e.nome LIKE ? OR COALESCE(ed.setor,'') LIKE ? OR COALESCE(ed.cidade,'') LIKE ?) " +
                "AND NOT EXISTS (SELECT 1 FROM status_conta sc WHERE sc.usuarioTipo='EMPRESA' AND sc.usuarioId=e.idEmpresa AND sc.status='BANIDA') ORDER BY e.nome LIMIT 100",
                rs->Mapa.de("id",rs.getInt(1),"nome",rs.getString(2),"fotoPerfil",rs.getString(3),"bio",rs.getString(4),"setor",rs.getString(5),"cidade",rs.getString(6),"demandasAtivas",rs.getInt(7)),q,"%"+q+"%","%"+q+"%","%"+q+"%"));
    }

    public static Map<String, Object> perfil(Usuario viewer, int id) throws Exception {
        if (viewer.tipo() == Tipo.ADMIN) throw ApiException.proibido("Administradores não acessam perfis públicos por esta rota.");
        return Bd.executar(c -> {
            Map<String, Object> perfil = Bd.um(c,
                    "SELECT e.idEmpresa, e.nome, pm.fotoPerfil, ed.bio, ed.descricao, ed.setor, ed.cidade, ed.site "
                    + "FROM empresa e LEFT JOIN perfil_empresa pm ON pm.fk_empresa = e.idEmpresa "
                    + "LEFT JOIN empresa_detalhes ed ON ed.fk_empresa = e.idEmpresa WHERE e.idEmpresa = ? "
                    + "AND NOT EXISTS (SELECT 1 FROM status_conta sc WHERE sc.usuarioTipo = 'EMPRESA' AND sc.usuarioId = e.idEmpresa AND sc.status = 'BANIDA')",
                    rs -> Mapa.de("id", rs.getInt("idEmpresa"), "tipo", "EMPRESA", "nome", rs.getString("nome"),
                            "fotoPerfil", rs.getString("fotoPerfil"), "bio", rs.getString("bio"),
                            "descricao", rs.getString("descricao"), "setor", rs.getString("setor"),
                            "cidade", rs.getString("cidade"), "site", rs.getString("site")), id);
            if (perfil == null) throw ApiException.naoEncontrado("Empresa não encontrada.");
            perfil.put("areas", Bd.listar(c,"SELECT a.nome FROM empresa_area ea JOIN area_atuacao a ON a.idArea=ea.fk_area WHERE ea.fk_empresa=? ORDER BY a.nome",rs->rs.getString(1),id));
            List<Map<String, Object>> demandas = Bd.listar(c,
                    "SELECT d.idDemanda, d.nome, d.dataInicio, d.dataFim, d.valor, d.fotoExemplo, d.areaAtuacao, COALESCE(k.status, 'Sem contrato') AS contrato, "
                    + "(SELECT COUNT(*) FROM trabalha t WHERE t.fk_demanda = d.idDemanda) AS qtdFreelancers "
                    + "FROM demanda d JOIN cria cr ON cr.fk_demanda = d.idDemanda LEFT JOIN contratos k ON k.fk_demanda = d.idDemanda "
                    + "WHERE cr.fk_empresa = ? ORDER BY d.idDemanda DESC LIMIT 100",
                    rs -> Mapa.de("id", rs.getInt("idDemanda"), "nome", rs.getString("nome"),
                            "dataInicio", rs.getDate("dataInicio").toLocalDate(), "dataFim", rs.getDate("dataFim").toLocalDate(),
                            "valor", rs.getBigDecimal("valor"), "fotoExemplo", rs.getString("fotoExemplo"), "areaAtuacao", rs.getString("areaAtuacao"), "contrato", rs.getString("contrato"), "qtdFreelancers", rs.getInt("qtdFreelancers")), id);
            perfil.put("demandas", demandas);
            perfil.put("totalDemandas", demandas.size());
            return perfil;
        });
    }
}
