package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import java.sql.Connection;
import java.util.List;
import java.util.Map;

/** Convites de conversa direta: a sala só é criada depois do aceite do destinatário. */
public final class ChatSolicitacaoServico {
    private ChatSolicitacaoServico() {}

    public static Map<String,Object> solicitar(Usuario remetente, String destinoTipo, int destinoId) throws Exception {
        if (remetente.admin()) throw ApiException.proibido("Administradores não iniciam conversas privadas por este fluxo.");
        if (!List.of("EMPRESA","FREELANCER").contains(destinoTipo) || (remetente.tipo().name().equals(destinoTipo)))
            throw ApiException.invalido("Tipo de destinatário inválido.");
        return Bd.transacao(c -> {
            String tabela = "EMPRESA".equals(destinoTipo) ? "empresa" : "freelancer";
            String pk = "EMPRESA".equals(destinoTipo) ? "idEmpresa" : "idFreelancer";
            if (!Bd.existe(c,"SELECT 1 FROM " + tabela + " WHERE " + pk + "=?",destinoId)) throw ApiException.naoEncontrado("Perfil destinatário não encontrado.");
            int empresaId = remetente.empresa() ? remetente.id() : destinoId;
            int freelancerId = remetente.freelancer() ? remetente.id() : destinoId;
            Integer chatExistente=Bd.um(c,"SELECT fk_chat FROM chat_direto WHERE fk_empresa=? AND fk_freelancer=?",rs->rs.getInt(1),empresaId,freelancerId);
            if(chatExistente!=null){
                Bd.atualizar(c,"DELETE FROM chat_oculto WHERE fk_chat=? AND usuarioTipo=? AND usuarioId=?",chatExistente,remetente.tipo().name(),remetente.id());
                return Mapa.de("status","ACEITA","chatId",chatExistente,"mensagem","A conversa já está aberta.");
            }
            Integer pendente = Bd.um(c,"SELECT idSolicitacao FROM chat_solicitacao WHERE remetenteTipo=? AND remetenteId=? AND destinatarioTipo=? AND destinatarioId=? AND status='PENDENTE' ORDER BY idSolicitacao DESC LIMIT 1",rs->rs.getInt(1),remetente.tipo().name(),remetente.id(),destinoTipo,destinoId);
            if (pendente != null) return Mapa.de("id",pendente,"status","PENDENTE","mensagem","O convite já está aguardando resposta.");
            String nomeTabela = remetente.empresa() ? "empresa" : "freelancer";
            String nomePk = remetente.empresa() ? "idEmpresa" : "idFreelancer";
            String nome = Bd.um(c,"SELECT nome FROM " + nomeTabela + " WHERE " + nomePk + "=?",rs->rs.getString(1),remetente.id());
            int id = Bd.inserir(c,"INSERT INTO chat_solicitacao (remetenteTipo,remetenteId,destinatarioTipo,destinatarioId,status) VALUES (?,?,?,?, 'PENDENTE')",remetente.tipo().name(),remetente.id(),destinoTipo,destinoId);
            NotificacaoServico.criar(c,destinoTipo,destinoId,"Solicitação para conversar",nome + " deseja lhe enviar uma mensagem. Você pode aceitar ou recusar.","#/solicitacao-chat/"+id);
            return Mapa.de("id",id,"status","PENDENTE","mensagem","Convite enviado. A conversa será aberta somente depois do aceite.");
        });
    }

    public static List<Map<String,Object>> listarPendentes(Usuario u) throws Exception {
        if (u.admin()) throw ApiException.proibido("Não disponível para administrador.");
        return Bd.executar(c -> Bd.listar(c,"SELECT s.idSolicitacao,s.remetenteTipo,s.remetenteId,CASE WHEN s.remetenteTipo='EMPRESA' THEN e.nome ELSE f.nome END remetenteNome,s.criadaEm FROM chat_solicitacao s LEFT JOIN empresa e ON s.remetenteTipo='EMPRESA' AND e.idEmpresa=s.remetenteId LEFT JOIN freelancer f ON s.remetenteTipo='FREELANCER' AND f.idFreelancer=s.remetenteId WHERE s.destinatarioTipo=? AND s.destinatarioId=? AND s.status='PENDENTE' ORDER BY s.criadaEm DESC",rs->Mapa.de("id",rs.getLong(1),"remetenteTipo",rs.getString(2),"remetenteId",rs.getInt(3),"remetenteNome",rs.getString(4),"criadaEm",rs.getTimestamp(5).toString()),u.tipo().name(),u.id()));
    }

    public static Map<String,Object> responder(Usuario u,long id,boolean aceitar) throws Exception {
        if (u.admin()) throw ApiException.proibido("Não disponível para administrador.");
        return Bd.transacao(c -> {
            Object[] s = Bd.um(c,"SELECT remetenteTipo,remetenteId,destinatarioTipo,destinatarioId,status FROM chat_solicitacao WHERE idSolicitacao=? FOR UPDATE",rs->new Object[]{rs.getString(1),rs.getInt(2),rs.getString(3),rs.getInt(4),rs.getString(5)},id);
            if(s==null) throw ApiException.naoEncontrado("Convite não encontrado.");
            if(!u.tipo().name().equals(s[2]) || u.id()!=(Integer)s[3]) throw ApiException.proibido("Somente o destinatário pode responder ao convite.");
            if(!"PENDENTE".equals(s[4])) throw ApiException.regra("Este convite já foi respondido.");
            if(!aceitar){
                Bd.atualizar(c,"UPDATE chat_solicitacao SET status='RECUSADA' WHERE idSolicitacao=?",id);
                NotificacaoServico.criar(c,(String)s[0],(Integer)s[1],"Convite recusado","A pessoa não aceitou iniciar a conversa.","#/notificacoes");
                return Mapa.de("id",id,"status","RECUSADA");
            }
            int chat = Bd.inserir(c,"INSERT INTO chat (arquivos,historico,fk_demanda) VALUES (NULL,NULL,NULL)");
            int empresaId = "EMPRESA".equals(s[0]) ? (Integer)s[1] : (Integer)s[3];
            int freelancerId = "FREELANCER".equals(s[0]) ? (Integer)s[1] : (Integer)s[3];
            Bd.atualizar(c,"INSERT INTO chat_direto(fk_chat,fk_empresa,fk_freelancer) VALUES (?,?,?)",chat,empresaId,freelancerId);
            Bd.atualizar(c,"INSERT INTO retem(fk_empresa,fk_chat) VALUES (?,?)",empresaId,chat);
            Bd.atualizar(c,"INSERT INTO tem(fk_freelancer,fk_chat) VALUES (?,?)",freelancerId,chat);
            Bd.atualizar(c,"UPDATE chat_solicitacao SET status='ACEITA',fk_chat=? WHERE idSolicitacao=?",chat,id);
            NotificacaoServico.criar(c,(String)s[0],(Integer)s[1],"Convite aceito","Sua solicitação de conversa foi aceita. Você já pode enviar mensagens.","#/mensagens");
            return Mapa.de("id",id,"status","ACEITA","chatId",chat);
        });
    }
}
