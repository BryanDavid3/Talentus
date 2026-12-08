package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

public final class ContratacaoDiretaServico {
    private ContratacaoDiretaServico() {}
    public static Map<String,Object> criar(Usuario u,int freelancerId,Map<String,Object> d) throws Exception {
        u.exigirEmpresa("Somente empresas podem enviar propostas de contratação.");
        String modalidade=Validador.texto(d.get("modalidade")).toUpperCase();
        String unidade=Validador.texto(d.get("unidadePagamento")).toUpperCase();
        if(!modalidade.equals("CLT")&&!modalidade.equals("PJ")) throw ApiException.invalido("Selecione CLT ou PJ.");
        if(!unidade.equals("HORA")&&!unidade.equals("MES")) throw ApiException.invalido("Selecione pagamento por hora ou por mês.");
        BigDecimal valor=Validador.dinheiro(d.get("valor"),"O valor"); if(valor.signum()<=0)throw ApiException.invalido("O valor deve ser maior que zero.");
        BigDecimal horas=new BigDecimal(String.valueOf(d.getOrDefault("horasSemanais","40"))); if(horas.signum()<=0||horas.compareTo(new BigDecimal("60"))>0) throw ApiException.invalido("Informe até 60 horas semanais.");
        String dias=Validador.texto(d.get("diasSemana")); if(dias.isBlank())throw ApiException.invalido("Informe os dias de trabalho.");
        LocalDate inicio=Validador.data(d.get("dataInicio"),"A data de início");
        LocalDate fim=Validador.texto(d.get("dataFim")).isBlank()?null:Validador.data(d.get("dataFim"),"A data de término");
        if(fim!=null&&fim.isBefore(inicio))throw ApiException.invalido("A data final deve ser posterior à inicial.");
        String desc=Validador.texto(d.get("descricao")); if(desc.length()>4000)throw ApiException.invalido("A descrição deve ter até 4.000 caracteres.");
        return Bd.transacao(c->{
            if(!Bd.existe(c,"SELECT 1 FROM freelancer WHERE idFreelancer=?",freelancerId))throw ApiException.naoEncontrado("Freelancer não encontrado.");
            int id=Bd.inserir(c,"INSERT INTO contratacao_direta(fk_empresa,fk_freelancer,modalidade,unidadePagamento,valor,horasSemanais,diasSemana,dataInicio,dataFim,descricao) VALUES (?,?,?,?,?,?,?,?,?,?)",u.id(),freelancerId,modalidade,unidade,valor,horas,dias,inicio,fim,desc);
            String nome=Bd.um(c,"SELECT nome FROM empresa WHERE idEmpresa=?",rs->rs.getString(1),u.id());
            NotificacaoServico.criar(c,Tipo.FREELANCER.name(),freelancerId,"Proposta de contratação",nome+" enviou uma proposta de contratação "+modalidade+".","#/contratacoes");
            return Mapa.de("id",id,"status","PENDENTE");
        });
    }

    public static java.util.List<Map<String,Object>> listarPendentes(Usuario u) throws Exception {
        if(!u.freelancer()) return java.util.List.of();
        return Bd.executar(c->Bd.listar(c,"SELECT ct.idContratacao,e.nome,ct.modalidade,ct.unidadePagamento,ct.valor,ct.horasSemanais,ct.diasSemana,ct.dataInicio,ct.dataFim,ct.descricao FROM contratacao_direta ct JOIN empresa e ON e.idEmpresa=ct.fk_empresa WHERE ct.fk_freelancer=? AND ct.status='PENDENTE' ORDER BY ct.criadaEm DESC",rs->Mapa.de("id",rs.getLong(1),"empresa",rs.getString(2),"modalidade",rs.getString(3),"unidadePagamento",rs.getString(4),"valor",rs.getBigDecimal(5),"horasSemanais",rs.getBigDecimal(6),"diasSemana",rs.getString(7),"dataInicio",rs.getDate(8).toLocalDate(),"dataFim",rs.getDate(9)==null?null:rs.getDate(9).toLocalDate(),"descricao",rs.getString(10)),u.id()));
    }

    public static Map<String,Object> responder(Usuario u,long id,boolean aceitar) throws Exception {
        u.exigirFreelancer("Somente o freelancer pode responder à proposta.");
        return Bd.transacao(c->{
            Object[] r=Bd.um(c,"SELECT fk_empresa,status FROM contratacao_direta WHERE idContratacao=? AND fk_freelancer=? FOR UPDATE",rs->new Object[]{rs.getInt(1),rs.getString(2)},id,u.id());
            if(r==null)throw ApiException.naoEncontrado("Proposta não encontrada."); if(!"PENDENTE".equals(r[1]))throw ApiException.regra("A proposta já foi respondida.");
            String st=aceitar?"ACEITO":"RECUSADO"; Bd.atualizar(c,"UPDATE contratacao_direta SET status=? WHERE idContratacao=?",st,id);
            NotificacaoServico.criar(c,Tipo.EMPRESA.name(),(Integer)r[0],"Resposta à contratação",aceitar?"O freelancer aceitou sua proposta.":"O freelancer recusou sua proposta.","#/perfil");
            return Mapa.de("id",id,"status",st);
        });
    }
}
