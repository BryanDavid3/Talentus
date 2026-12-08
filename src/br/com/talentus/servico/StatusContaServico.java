package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;

import java.sql.Connection;
import java.sql.SQLException;

/** Estado de contas de usuários para suspensões administrativas. */
public final class StatusContaServico {
    private StatusContaServico() {}

    public static void exigirAtiva(Connection c, Tipo tipo, int id) throws SQLException {
        if (tipo == Tipo.ADMIN) return;
        String status = Bd.um(c, "SELECT status FROM status_conta WHERE usuarioTipo = ? AND usuarioId = ?",
                rs -> rs.getString(1), tipo.name(), id);
        if ("BANIDA".equals(status)) throw new ApiException(403, "Esta conta está suspensa. Entre em contato com o suporte do Talentus.");
    }
}
