package br.com.talentus.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** Pequenos utilitários JDBC: sempre SQL explícito e parametrizado (PreparedStatement). */
public final class Bd {

    private Bd() {}

    @FunctionalInterface
    public interface Mapeador<T> {
        T mapear(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface Operacao<T> {
        T executar(Connection c) throws Exception;
    }

    private static void vincular(PreparedStatement ps, Object... p) throws SQLException {
        for (int i = 0; i < p.length; i++) ps.setObject(i + 1, p[i]);
    }

    public static <T> List<T> listar(Connection c, String sql, Mapeador<T> m, Object... p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            vincular(ps, p);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) out.add(m.mapear(rs));
                return out;
            }
        }
    }

    /** Primeiro resultado ou null. */
    public static <T> T um(Connection c, String sql, Mapeador<T> m, Object... p) throws SQLException {
        List<T> l = listar(c, sql, m, p);
        return l.isEmpty() ? null : l.get(0);
    }

    public static boolean existe(Connection c, String sql, Object... p) throws SQLException {
        return um(c, sql, rs -> 1, p) != null;
    }

    /** INSERT/UPDATE/DELETE; devolve o número de linhas afetadas. */
    public static int atualizar(Connection c, String sql, Object... p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            vincular(ps, p);
            return ps.executeUpdate();
        }
    }

    /** INSERT que devolve a chave gerada (AUTO_INCREMENT). */
    public static int inserir(Connection c, String sql, Object... p) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            vincular(ps, p);
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    /** Executa com uma conexão em auto-commit (consultas simples). */
    public static <T> T executar(Operacao<T> op) throws Exception {
        try (Connection c = Conexao.obter()) {
            return op.executar(c);
        }
    }

    /** UPDATE/DELETE simples em conexão própria. */
    public static int atualizarSql(String sql, Object... p) throws Exception {
        try (Connection c = Conexao.obter()) {
            return atualizar(c, sql, p);
        }
    }

    /** Executa dentro de uma transação: commit se tudo der certo, rollback em qualquer erro. */
    public static <T> T transacao(Operacao<T> op) throws Exception {
        try (Connection c = Conexao.obter()) {
            c.setAutoCommit(false);
            try {
                T r = op.executar(c);
                c.commit();
                return r;
            } catch (Exception e) {
                try {
                    c.rollback();
                } catch (SQLException ignorada) {
                    // mantém o erro original
                }
                throw e;
            }
        }
    }
}
