package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import java.util.List;
import java.util.Map;

/** Modo Squad exige assinatura ativa. Solicitação não libera recurso até a confirmação administrativa. */
public final class AssinaturaSquadServico {
    private AssinaturaSquadServico() {}
    public static Map<String,Object> estado(Usuario u) throws Exception {
        u.exigirFreelancer("O Modo Squad é destinado a freelancers.");
        return Bd.executar(c->{Map<String,Object> r=Bd.um(c,"SELECT status,pedidoEm,inicio,fim FROM assinatura_squad WHERE fk_freelancer=?",rs->Mapa.de("status",rs.getString(1),"pedidoEm",rs.getTimestamp(2),"inicio",rs.getDate(3),"fim",rs.getDate(4)),u.id());return r==null?Mapa.de("status","INATIVA"):r;});
    }
    public static Map<String,Object> solicitar(Usuario u) throws Exception {
        u.exigirFreelancer("O Modo Squad é destinado a freelancers.");
        return Bd.transacao(c->{String st=Bd.um(c,"SELECT status FROM assinatura_squad WHERE fk_freelancer=? FOR UPDATE",rs->rs.getString(1),u.id());
            if("ATIVA".equals(st)) throw ApiException.conflito("Sua assinatura Squad já está ativa.");
            if("PENDENTE".equals(st)) throw ApiException.conflito("Sua solicitação Squad já está aguardando análise.");
            Bd.atualizar(c,"INSERT INTO assinatura_squad(fk_freelancer,status,pedidoEm,inicio,fim) VALUES (?,'PENDENTE',CURRENT_TIMESTAMP,NULL,NULL) ON DUPLICATE KEY UPDATE status='PENDENTE',pedidoEm=CURRENT_TIMESTAMP,inicio=NULL,fim=NULL",u.id());
            Bd.atualizar(c,"INSERT INTO notificacao(destinatarioTipo,destinatarioId,titulo,mensagem,link) SELECT 'ADMIN',idAdmin,'Solicitação Modo Squad','Um freelancer solicitou ativação do Modo Squad.','#/admin/squad' FROM administrador");
            return Mapa.de("status","PENDENTE","mensagem","Solicitação enviada. O administrador confirmará após verificar o pagamento da assinatura.");});
    }
    public static List<Map<String,Object>> pendentes(Usuario u) throws Exception {
        u.exigirAdmin("Somente o administrador pode analisar assinaturas.");
        return Bd.executar(c->Bd.listar(c,"SELECT s.fk_freelancer,f.nome,f.email,s.pedidoEm FROM assinatura_squad s JOIN freelancer f ON f.idFreelancer=s.fk_freelancer WHERE s.status='PENDENTE' ORDER BY s.pedidoEm",rs->Mapa.de("id",rs.getInt(1),"nome",rs.getString(2),"email",rs.getString(3),"pedidoEm",rs.getTimestamp(4).toString())));
    }
    public static Map<String,Object> ativar(Usuario u,int freelancerId) throws Exception {
        u.exigirAdmin("Somente o administrador pode ativar assinaturas.");
        return Bd.transacao(c->{if(!Bd.existe(c,"SELECT 1 FROM assinatura_squad WHERE fk_freelancer=? AND status='PENDENTE'",freelancerId))throw ApiException.naoEncontrado("Solicitação Squad pendente não encontrada.");
            Bd.atualizar(c,"UPDATE assinatura_squad SET status='ATIVA',inicio=CURRENT_DATE,fim=DATE_ADD(CURRENT_DATE,INTERVAL 1 MONTH) WHERE fk_freelancer=?",freelancerId);
            NotificacaoServico.criar(c,Tipo.FREELANCER.name(),freelancerId,"Modo Squad ativado","Sua assinatura foi confirmada. Você já pode participar de demandas Squad.","#/config/squad");
            return Mapa.de("status","ATIVA","freelancerId",freelancerId);});
    }
}
