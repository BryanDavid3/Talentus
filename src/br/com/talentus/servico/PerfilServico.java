package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.seguranca.Senhas;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** RF004: consulta e atualização do próprio perfil (RN021 a RN025) + resumo para a tela "Meu Perfil". */
public final class PerfilServico {

    private PerfilServico() {}

    public static Map<String, Object> obter(Usuario u) throws Exception {
        return Bd.executar(c -> {
            if (u.admin()) return AdminServico.perfil(u);
            Map<String, Object> m = u.empresa()
                    ? Bd.um(c, "SELECT e.idEmpresa, e.nome, e.cnpj, e.email, pm.fotoPerfil, ed.bio, ed.descricao, ed.setor, ed.cidade, ed.site FROM empresa e " +
                            "LEFT JOIN perfil_empresa pm ON pm.fk_empresa = e.idEmpresa LEFT JOIN empresa_detalhes ed ON ed.fk_empresa = e.idEmpresa WHERE e.idEmpresa = ?",
                            rs -> Mapa.de("id", rs.getInt("idEmpresa"), "tipo", Tipo.EMPRESA, "nome", rs.getString("nome"),
                                    "cnpj", rs.getString("cnpj"), "email", rs.getString("email"), "fotoPerfil", rs.getString("fotoPerfil"),
                                    "bio", rs.getString("bio"), "descricao", rs.getString("descricao"), "setor", rs.getString("setor"),
                                    "cidade", rs.getString("cidade"), "site", rs.getString("site")), u.id())
                    : Bd.um(c, "SELECT f.idFreelancer, f.nome, f.cpf, f.dataNasc, f.email, pm.fotoPerfil, pm.videoPitch, fd.bio, fd.habilidades, fd.portfolioUrl, fd.cidade, fd.disponibilidade FROM freelancer f " +
                            "LEFT JOIN perfil_freelancer pm ON pm.fk_freelancer = f.idFreelancer LEFT JOIN freelancer_detalhes fd ON fd.fk_freelancer = f.idFreelancer WHERE f.idFreelancer = ?",
                            rs -> Mapa.de("id", rs.getInt("idFreelancer"), "tipo", Tipo.FREELANCER, "nome", rs.getString("nome"),
                                    "cpf", rs.getString("cpf"), "dataNasc", rs.getObject("dataNasc", LocalDate.class),
                                    "email", rs.getString("email"), "fotoPerfil", rs.getString("fotoPerfil"),
                                    "videoPitch", rs.getString("videoPitch"), "bio", rs.getString("bio"),
                                    "habilidades", rs.getString("habilidades"), "portfolioUrl", rs.getString("portfolioUrl"),
                                    "cidade", rs.getString("cidade"), "disponibilidade", rs.getString("disponibilidade")), u.id());
            if (m == null) throw ApiException.naoAutenticado("Sessão inválida. Entre novamente.");
            if (u.empresa()) m.put("areas", Bd.listar(c,"SELECT a.nome FROM empresa_area ea JOIN area_atuacao a ON a.idArea=ea.fk_area WHERE ea.fk_empresa=? ORDER BY a.nome",rs->rs.getString(1),u.id()));
            else m.put("areas", Bd.listar(c,"SELECT a.nome FROM freelancer_area fa JOIN area_atuacao a ON a.idArea=fa.fk_area WHERE fa.fk_freelancer=? ORDER BY a.nome",rs->rs.getString(1),u.id()));
            return m;
        });
    }

    /** RN021: só o próprio cadastro. RN022/RN023: CNPJ e CPF não são editáveis. RN024: e-mail único. RN025: troca de senha. */
    public static Map<String, Object> atualizar(Usuario u, Map<String, Object> d) throws Exception {
        if (u.admin()) throw ApiException.proibido("Administradores não editam perfis de empresa ou freelancer.");
        String tabela = u.empresa() ? "empresa" : "freelancer";
        String colId = u.empresa() ? "idEmpresa" : "idFreelancer";
        String nome = Validador.nome(d.get("nome"), u.empresa() ? "O nome da empresa" : "O nome do freelancer");
        if (u.freelancer() && nome.trim().split("\\s+").length < 2) throw ApiException.invalido("Informe nome e sobrenome.");
        String email = Validador.email(d.get("email"));
        LocalDate nasc = null;
        if (u.freelancer()) {
            nasc = Validador.data(d.get("dataNasc"), "A data de nascimento");
            if (nasc.isAfter(LocalDate.now())) throw ApiException.invalido("A data de nascimento não pode ser futura.");
        }
        String senhaNova = d.get("senhaNova") == null ? "" : String.valueOf(d.get("senhaNova"));
        String senhaAtual = d.get("senhaAtual") == null ? "" : String.valueOf(d.get("senhaAtual"));
        if (!senhaNova.isEmpty()) Validador.senha(senhaNova);
        final LocalDate nascimento = nasc;
        String bio = Validador.texto(d.get("bio"));
        String descricao = Validador.texto(d.get("descricao"));
        String setor = Validador.texto(d.get("setor"));
        String cidade = Validador.texto(d.get("cidade"));
        String site = Validador.texto(d.get("site"));
        String habilidades = Validador.texto(d.get("habilidades"));
        String portfolioUrl = Validador.texto(d.get("portfolioUrl"));
        String disponibilidade = Validador.texto(d.get("disponibilidade"));
        if (bio.length() > 500 || descricao.length() > 5000 || habilidades.length() > 2000
                || setor.length() > 120 || cidade.length() > 120 || site.length() > 255
                || portfolioUrl.length() > 255 || disponibilidade.length() > 80)
            throw ApiException.invalido("Um dos campos do perfil excedeu o limite permitido.");
        if (!site.isEmpty() && !site.matches("(?i)^https?://.{3,250}$")) throw ApiException.invalido("O site deve começar com http:// ou https://.");
        if (!portfolioUrl.isEmpty() && !portfolioUrl.matches("(?i)^https?://.{3,250}$")) throw ApiException.invalido("O portfólio deve começar com http:// ou https://.");

        Bd.transacao(c -> {
            String digest = Bd.um(c, "SELECT senha FROM " + tabela + " WHERE " + colId + " = ? FOR UPDATE",
                    rs -> rs.getString(1), u.id());
            if (digest == null) throw ApiException.naoAutenticado("Sessão inválida. Entre novamente.");
            if (Bd.existe(c, "SELECT 1 FROM " + tabela + " WHERE email = ? AND " + colId + " <> ?", email, u.id()))
                throw ApiException.conflito("Este e-mail já está em uso por outra conta.");
            String novoDigest = digest;
            if (!senhaNova.isEmpty()) {
                if (!Senhas.conferir(senhaAtual, digest)) throw ApiException.proibido("A senha atual está incorreta.");
                novoDigest = Senhas.gerar(senhaNova);
            }
            if (u.empresa()) {
                Bd.atualizar(c, "UPDATE empresa SET nome = ?, email = ?, senha = ? WHERE idEmpresa = ?",
                        nome, email, novoDigest, u.id());
            } else {
                Bd.atualizar(c, "UPDATE freelancer SET nome = ?, dataNasc = ?, email = ?, senha = ? WHERE idFreelancer = ?",
                        nome, nascimento, email, novoDigest, u.id());
            }
            if (u.empresa() && (d.containsKey("bio") || d.containsKey("descricao") || d.containsKey("setor") || d.containsKey("cidade") || d.containsKey("site"))) {
                Bd.atualizar(c, "INSERT INTO empresa_detalhes (fk_empresa, bio, descricao, setor, cidade, site) VALUES (?, ?, ?, ?, ?, ?) " +
                        "ON DUPLICATE KEY UPDATE bio = VALUES(bio), descricao = VALUES(descricao), setor = VALUES(setor), cidade = VALUES(cidade), site = VALUES(site)",
                        u.id(), bio.isBlank() ? null : bio, descricao.isBlank() ? null : descricao, setor.isBlank() ? null : setor,
                        cidade.isBlank() ? null : cidade, site.isBlank() ? null : site);
            } else if (u.freelancer() && (d.containsKey("bio") || d.containsKey("habilidades") || d.containsKey("portfolioUrl") || d.containsKey("cidade") || d.containsKey("disponibilidade"))) {
                Bd.atualizar(c, "INSERT INTO freelancer_detalhes (fk_freelancer, bio, habilidades, portfolioUrl, cidade, disponibilidade) VALUES (?, ?, ?, ?, ?, ?) " +
                        "ON DUPLICATE KEY UPDATE bio = VALUES(bio), habilidades = VALUES(habilidades), portfolioUrl = VALUES(portfolioUrl), cidade = VALUES(cidade), disponibilidade = VALUES(disponibilidade)",
                        u.id(), bio.isBlank() ? null : bio, habilidades.isBlank() ? null : habilidades, portfolioUrl.isBlank() ? null : portfolioUrl,
                        cidade.isBlank() ? null : cidade, disponibilidade.isBlank() ? null : disponibilidade);
            }
            return null;
        });
        return obter(u);
    }

    /** Números exibidos na tela "Meu Perfil" (todos calculados a partir do banco). */
    public static Map<String, Object> resumo(Usuario u) throws Exception {
        return Bd.executar(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            Map<String, Integer> status = new LinkedHashMap<>();
            for (String s : ContratoServico.STATUS) status.put(s, 0);
            if (u.empresa()) {
                m.put("demandas", Bd.um(c, "SELECT COUNT(*) FROM cria WHERE fk_empresa = ?", rs -> rs.getInt(1), u.id()));
                m.put("freelancersAssociados", Bd.um(c,
                        "SELECT COUNT(DISTINCT t.fk_freelancer) FROM trabalha t JOIN cria cr ON cr.fk_demanda = t.fk_demanda "
                                + "WHERE cr.fk_empresa = ?", rs -> rs.getInt(1), u.id()));
                Bd.listar(c, "SELECT k.status, COUNT(*) AS n FROM contratos k JOIN cria cr ON cr.fk_demanda = k.fk_demanda "
                        + "WHERE cr.fk_empresa = ? GROUP BY k.status",
                        rs -> status.put(rs.getString("status"), rs.getInt("n")), u.id());
                BigDecimal cofre = Bd.um(c, "SELECT COALESCE(SUM(cf.quantia), 0) FROM cofre cf JOIN cria cr ON cr.fk_demanda = cf.fk_demanda "
                        + "WHERE cr.fk_empresa = ?", rs -> rs.getBigDecimal(1), u.id());
                m.put("cofreTotal", cofre);
                m.put("avaliacoesFeitas", Bd.um(c, "SELECT COUNT(*) FROM avalia WHERE fk_empresa = ?", rs -> rs.getInt(1), u.id()));
            } else {
                m.put("demandas", Bd.um(c, "SELECT COUNT(*) FROM trabalha WHERE fk_freelancer = ?", rs -> rs.getInt(1), u.id()));
                Bd.listar(c, "SELECT k.status, COUNT(*) AS n FROM contratos k JOIN trabalha t ON t.fk_demanda = k.fk_demanda "
                        + "WHERE t.fk_freelancer = ? GROUP BY k.status",
                        rs -> status.put(rs.getString("status"), rs.getInt("n")), u.id());
                m.put("score", ScoreNL.de(c, u.id()).json());
            }
            m.put("contratos", status);
            return m;
        });
    }
}
