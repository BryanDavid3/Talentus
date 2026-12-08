package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;

import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** Notificações persistentes para candidaturas, mensagens e moderação. */
public final class NotificacaoServico {
    private NotificacaoServico() {}

    public static void criar(Connection c, String tipo, int id, String titulo, String mensagem, String link) throws Exception {
        if (id <= 0 || tipo == null) return;
        Bd.atualizar(c, "INSERT INTO notificacao (destinatarioTipo, destinatarioId, titulo, mensagem, link) VALUES (?, ?, ?, ?, ?)",
                tipo, id, titulo, mensagem, link);
    }

    public static Map<String, Object> listar(Usuario u) throws Exception {
        return Bd.executar(c -> {
            List<Map<String, Object>> itens = Bd.listar(c,
                    "SELECT idNotificacao, titulo, mensagem, link, lida, criadaEm FROM notificacao "
                    + "WHERE destinatarioTipo = ? AND destinatarioId = ? ORDER BY criadaEm DESC LIMIT 100",
                    rs -> Mapa.de("id", rs.getLong("idNotificacao"), "titulo", rs.getString("titulo"),
                            "mensagem", rs.getString("mensagem"), "link", rs.getString("link"),
                            "lida", rs.getBoolean("lida"), "criadaEm", rs.getTimestamp("criadaEm").toLocalDateTime().toString()),
                    u.tipo().name(), u.id());
            int naoLidas = Bd.um(c, "SELECT COUNT(*) FROM notificacao WHERE destinatarioTipo = ? AND destinatarioId = ? AND lida = 0",
                    rs -> rs.getInt(1), u.tipo().name(), u.id());
            return Mapa.de("itens", itens, "naoLidas", naoLidas);
        });
    }

    public static Map<String, Object> marcarLida(Usuario u, long id) throws Exception {
        return Bd.transacao(c -> {
            if (!Bd.existe(c, "SELECT 1 FROM notificacao WHERE idNotificacao = ? AND destinatarioTipo = ? AND destinatarioId = ?", id, u.tipo().name(), u.id()))
                throw ApiException.naoEncontrado("Notificação não encontrada.");
            Bd.atualizar(c, "UPDATE notificacao SET lida = 1 WHERE idNotificacao = ?", id);
            return Mapa.de("ok", true);
        });
    }

    public static Map<String, Object> marcarTodas(Usuario u) throws Exception {
        int n = Bd.atualizarSql("UPDATE notificacao SET lida = 1 WHERE destinatarioTipo = ? AND destinatarioId = ?",
                u.tipo().name(), u.id());
        return Mapa.de("ok", true, "atualizadas", n);
    }
}
