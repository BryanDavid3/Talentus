package br.com.talentus.servico;

import br.com.talentus.util.Mapa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import br.com.talentus.db.Bd;

/**
 * Score NL (RN071 a RN080) - sempre calculado em tempo de consulta a partir de avalia, contratos e trabalha.
 *
 *   nota de avaliações = (média das notas / 5) x 10
 *   nota de projetos   = mínimo(demandas com contrato "Concluído" associadas ao freelancer, 10)
 *   Score NL           = nota de avaliações x 0,70 + nota de projetos x 0,30   (1 casa decimal, 0 a 10)
 *
 * Sem avaliações => "Sem avaliações" e nenhuma pontuação numérica (RN078).
 */
public final class ScoreNL {

    private static final BigDecimal PESO_AVALIACOES = new BigDecimal("0.70");
    private static final BigDecimal PESO_PROJETOS = new BigDecimal("0.30");
    private static final BigDecimal DEZ = BigDecimal.TEN;
    private static final BigDecimal CINCO = new BigDecimal("5");

    private ScoreNL() {}

    public record Resultado(BigDecimal media, int qtdAvaliacoes, int projetosConcluidos, BigDecimal score) {

        public boolean semAvaliacoes() {
            return qtdAvaliacoes == 0;
        }

        public Map<String, Object> json() {
            return Mapa.de(
                    "media", media == null ? null : media.setScale(2, RoundingMode.HALF_UP),
                    "qtdAvaliacoes", qtdAvaliacoes,
                    "projetosConcluidos", projetosConcluidos,
                    "scoreNL", score,
                    "rotulo", score == null ? "Sem avaliações" : score.toPlainString());
        }
    }

    /** Função pura do cálculo (testável sem banco). */
    public static Resultado compor(BigDecimal media, int qtdAvaliacoes, int projetosConcluidos) {
        if (qtdAvaliacoes <= 0 || media == null) {
            return new Resultado(null, 0, projetosConcluidos, null);
        }
        BigDecimal notaAvaliacoes = media.divide(CINCO, 10, RoundingMode.HALF_UP).multiply(DEZ);
        BigDecimal notaProjetos = BigDecimal.valueOf(Math.min(projetosConcluidos, 10));
        BigDecimal s = notaAvaliacoes.multiply(PESO_AVALIACOES).add(notaProjetos.multiply(PESO_PROJETOS))
                .setScale(1, RoundingMode.HALF_UP);
        if (s.compareTo(BigDecimal.ZERO) < 0) s = BigDecimal.ZERO.setScale(1);
        if (s.compareTo(DEZ) > 0) s = DEZ.setScale(1);
        return new Resultado(media, qtdAvaliacoes, projetosConcluidos, s);
    }

    /** Calcula para os freelancers informados (ids == null => todos). */
    public static Map<Integer, Resultado> calcular(Connection c, Collection<Integer> ids) throws SQLException {
        Map<Integer, Resultado> out = new HashMap<>();
        StringBuilder sql = new StringBuilder(
                "SELECT f.idFreelancer, "
                + "(SELECT AVG(a.nota) FROM avalia a WHERE a.fk_freelancer = f.idFreelancer) AS media, "
                + "(SELECT COUNT(*) FROM avalia a WHERE a.fk_freelancer = f.idFreelancer) AS qtd, "
                + "(SELECT COUNT(DISTINCT t.fk_demanda) FROM trabalha t "
                + "   JOIN contratos k ON k.fk_demanda = t.fk_demanda "
                + "  WHERE t.fk_freelancer = f.idFreelancer AND k.status = 'Concluído') AS proj "
                + "FROM freelancer f");
        Object[] args = new Object[0];
        if (ids != null) {
            if (ids.isEmpty()) return out;
            sql.append(" WHERE f.idFreelancer IN (");
            sql.append(String.join(",", java.util.Collections.nCopies(ids.size(), "?")));
            sql.append(")");
            args = ids.toArray();
        }
        Bd.listar(c, sql.toString(), rs -> {
            out.put(rs.getInt("idFreelancer"),
                    compor(rs.getBigDecimal("media"), rs.getInt("qtd"), rs.getInt("proj")));
            return null;
        }, args);
        return out;
    }

    public static Resultado de(Connection c, int freelancerId) throws SQLException {
        Resultado r = calcular(c, java.util.List.of(freelancerId)).get(freelancerId);
        return r != null ? r : compor(null, 0, 0);
    }
}
