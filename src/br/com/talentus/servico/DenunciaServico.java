package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Recebe denúncias de usuários e empresas para revisão administrativa. */
public final class DenunciaServico {
    private static final Set<String> CATEGORIAS = Set.of(
            "ASSÉDIO", "FRAUDE", "SPAM", "CONTEÚDO INADEQUADO", "FALSA IDENTIDADE", "NÃO PAGAMENTO", "OUTRO");
    private DenunciaServico() {}

    public static Map<String, Object> criar(Usuario u, Map<String, Object> d) throws Exception {
        if (u.tipo() == Tipo.ADMIN) throw ApiException.proibido("Administradores não podem denunciar contas por este formulário.");
        String alvoTipo = Validador.texto(d.get("alvoTipo")).toUpperCase(Locale.ROOT);
        if (!alvoTipo.equals("EMPRESA") && !alvoTipo.equals("FREELANCER")) throw ApiException.invalido("Tipo de conta denunciada inválido.");
        int alvoId;
        try { alvoId = Integer.parseInt(String.valueOf(d.get("alvoId"))); }
        catch (RuntimeException e) { throw ApiException.invalido("Conta denunciada inválida."); }
        if (alvoId <= 0 || (alvoTipo.equals(u.tipo().name()) && alvoId == u.id())) throw ApiException.invalido("Você não pode denunciar a própria conta.");
        String categoria = Validador.texto(d.get("categoria")).toUpperCase(Locale.ROOT);
        if (!CATEGORIAS.contains(categoria)) throw ApiException.invalido("Selecione uma categoria válida.");
        String descricao = Validador.texto(d.get("descricao"));
        if (descricao.length() < 15 || descricao.length() > 2000) throw ApiException.invalido("Descreva a situação em 15 a 2.000 caracteres.");
        return Bd.transacao(c -> {
            String tabela = alvoTipo.equals("EMPRESA") ? "empresa" : "freelancer";
            String coluna = alvoTipo.equals("EMPRESA") ? "idEmpresa" : "idFreelancer";
            if (!Bd.existe(c, "SELECT 1 FROM " + tabela + " WHERE " + coluna + " = ?", alvoId)) throw ApiException.naoEncontrado("Conta denunciada não encontrada.");
            int id = Bd.inserir(c, "INSERT INTO denuncia (denuncianteTipo, denuncianteId, alvoTipo, alvoId, categoria, descricao) VALUES (?, ?, ?, ?, ?, ?)",
                    u.tipo().name(), u.id(), alvoTipo, alvoId, categoria, descricao);
            for (Integer adminId : Bd.listar(c, "SELECT idAdmin FROM administrador", rs -> rs.getInt(1))) {
                NotificacaoServico.criar(c, Tipo.ADMIN.name(), adminId, "Nova denúncia recebida", "Uma denúncia aguarda análise.", "/admin");
            }
            return Mapa.de("id", id, "status", "ABERTA", "mensagem", "Denúncia enviada para análise.");
        });
    }
}
