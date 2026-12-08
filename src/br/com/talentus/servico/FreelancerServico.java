package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Consulta de freelancers e do Score NL (RF010 - leitura). Dados sensíveis (CPF, e-mail) nunca são expostos a terceiros. */
public final class FreelancerServico {

    private FreelancerServico() {}

    /** Lista pública, já ordenada pelo Score NL (quem não tem avaliações aparece depois). */
    public static List<Map<String, Object>> listar() throws Exception {
        return Bd.executar(c -> {
            Map<Integer, ScoreNL.Resultado> scores = ScoreNL.calcular(c, null);
            List<Object[]> base = Bd.listar(c, "SELECT f.idFreelancer, f.nome, pm.fotoPerfil, pm.videoPitch, fd.bio, fd.habilidades, fd.cidade FROM freelancer f " +
                    "LEFT JOIN perfil_freelancer pm ON pm.fk_freelancer = f.idFreelancer LEFT JOIN freelancer_detalhes fd ON fd.fk_freelancer = f.idFreelancer " +
                    "WHERE NOT EXISTS (SELECT 1 FROM status_conta sc WHERE sc.usuarioTipo = 'FREELANCER' AND sc.usuarioId = f.idFreelancer AND sc.status = 'BANIDA')",
                    rs -> new Object[]{rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7)});
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object[] b : base) {
                ScoreNL.Resultado r = scores.get((Integer) b[0]);
                Map<String, Object> m = Mapa.de("id", b[0], "nome", b[1], "fotoPerfil", b[2], "videoPitch", b[3],
                        "bio", b[4], "habilidades", b[5], "cidade", b[6]);
                m.put("score", r.json());
                m.put("areas", Bd.listar(c,"SELECT a.nome FROM freelancer_area fa JOIN area_atuacao a ON a.idArea=fa.fk_area WHERE fa.fk_freelancer=? ORDER BY a.nome",rs->rs.getString(1),(Integer)b[0]));
                out.add(m);
            }
            out.sort(Comparator
                    .comparing((Map<String, Object> m) -> scoreDe(m), Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(m -> -projetosDe(m))
                    .thenComparing(m -> String.valueOf(m.get("nome")).toLowerCase()));
            return out;
        });
    }

    @SuppressWarnings("unchecked")
    private static BigDecimal scoreDe(Map<String, Object> m) {
        return (BigDecimal) ((Map<String, Object>) m.get("score")).get("scoreNL");
    }

    @SuppressWarnings("unchecked")
    private static int projetosDe(Map<String, Object> m) {
        return (Integer) ((Map<String, Object>) m.get("score")).get("projetosConcluidos");
    }

    public static Map<String, Object> perfil(Usuario viewer, int id) throws Exception {
        return Bd.executar(c -> {
            Map<String, Object> perfil = Bd.um(c, "SELECT f.nome, pm.fotoPerfil, pm.videoPitch, fd.bio, fd.habilidades, fd.portfolioUrl, fd.cidade, fd.disponibilidade FROM freelancer f " +
                    "LEFT JOIN perfil_freelancer pm ON pm.fk_freelancer = f.idFreelancer LEFT JOIN freelancer_detalhes fd ON fd.fk_freelancer = f.idFreelancer WHERE f.idFreelancer = ? " +
                    "AND NOT EXISTS (SELECT 1 FROM status_conta sc WHERE sc.usuarioTipo = 'FREELANCER' AND sc.usuarioId = f.idFreelancer AND sc.status = 'BANIDA')",
                    rs -> Mapa.de("nome", rs.getString(1), "fotoPerfil", rs.getString(2), "videoPitch", rs.getString(3),
                            "bio", rs.getString(4), "habilidades", rs.getString(5), "portfolioUrl", rs.getString(6),
                            "cidade", rs.getString(7), "disponibilidade", rs.getString(8)), id);
            if (perfil == null) throw ApiException.naoEncontrado("Freelancer não encontrado.");
            String nome = (String) perfil.get("nome");
            Map<String, Object> m = Mapa.de("id", id, "nome", nome,
                    "fotoPerfil", perfil.get("fotoPerfil"), "videoPitch", perfil.get("videoPitch"),
                    "bio", perfil.get("bio"), "habilidades", perfil.get("habilidades"),
                    "portfolioUrl", perfil.get("portfolioUrl"), "cidade", perfil.get("cidade"),
                    "disponibilidade", perfil.get("disponibilidade"));
            m.put("score", ScoreNL.de(c, id).json());
            m.put("areas", Bd.listar(c,"SELECT a.nome FROM freelancer_area fa JOIN area_atuacao a ON a.idArea=fa.fk_area WHERE fa.fk_freelancer=? ORDER BY a.nome",rs->rs.getString(1),id));

            // RN070: a avaliação guarda apenas a nota e os identificadores
            m.put("avaliacoes", Bd.listar(c,
                    "SELECT e.idEmpresa, e.nome, a.nota FROM avalia a JOIN empresa e ON e.idEmpresa = a.fk_empresa "
                    + "WHERE a.fk_freelancer = ? ORDER BY a.idAvalia DESC",
                    rs -> Mapa.de("empresaId", rs.getInt(1), "empresa", rs.getString(2), "nota", rs.getInt(3)), id));

            m.put("projetos", Bd.listar(c,
                    "SELECT d.idDemanda, d.nome, e.nome AS empresa FROM trabalha t "
                    + "JOIN contratos k ON k.fk_demanda = t.fk_demanda AND k.status = 'Concluído' "
                    + "JOIN demanda d ON d.idDemanda = t.fk_demanda "
                    + "JOIN cria cr ON cr.fk_demanda = d.idDemanda JOIN empresa e ON e.idEmpresa = cr.fk_empresa "
                    + "WHERE t.fk_freelancer = ? ORDER BY d.idDemanda DESC",
                    rs -> Mapa.de("id", rs.getInt(1), "nome", rs.getString(2), "empresa", rs.getString(3)), id));

            if (viewer.empresa()) {
                Integer minhaNota = Bd.um(c, "SELECT nota FROM avalia WHERE fk_empresa = ? AND fk_freelancer = ?",
                        rs -> rs.getInt(1), viewer.id(), id);
                m.put("minhaNota", minhaNota);
                m.put("podeAvaliar", AvaliacaoServico.elegivel(c, viewer.id(), id));
                m.put("demandasParaContratar", Bd.listar(c,
                        "SELECT d.idDemanda, d.nome FROM demanda d JOIN cria cr ON cr.fk_demanda = d.idDemanda "
                        + "WHERE cr.fk_empresa = ? AND NOT EXISTS (SELECT 1 FROM trabalha t WHERE t.fk_demanda = d.idDemanda "
                        + "AND t.fk_freelancer = ?) ORDER BY d.idDemanda DESC",
                        rs -> Mapa.de("id", rs.getInt(1), "nome", rs.getString(2)), viewer.id(), id));
                m.put("demandasEmComum", Bd.listar(c,
                        "SELECT d.idDemanda, d.nome, (SELECT ch.idChat FROM chat ch WHERE ch.fk_demanda = d.idDemanda) AS chat "
                        + "FROM demanda d JOIN cria cr ON cr.fk_demanda = d.idDemanda "
                        + "JOIN trabalha t ON t.fk_demanda = d.idDemanda "
                        + "WHERE cr.fk_empresa = ? AND t.fk_freelancer = ? ORDER BY d.idDemanda DESC",
                        rs -> Mapa.de("id", rs.getInt(1), "nome", rs.getString(2), "chatId", rs.getObject(3) == null ? null : (Integer) rs.getInt(3)),
                        viewer.id(), id));
            }
            return m;
        });
    }
}
