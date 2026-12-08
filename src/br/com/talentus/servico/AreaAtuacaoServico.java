package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import java.util.List;
import java.util.Map;

public final class AreaAtuacaoServico {
    private AreaAtuacaoServico() {}
    public static List<Map<String,Object>> listar() throws Exception {
        return Bd.executar(c -> Bd.listar(c,"SELECT idArea,nome FROM area_atuacao ORDER BY nome",rs->Mapa.de("id",rs.getInt(1),"nome",rs.getString(2))));
    }
    public static Map<String,Object> definir(Usuario u,List<?> nomes) throws Exception {
        if(u.admin()) throw ApiException.proibido("Seleção de áreas não disponível para administrador.");
        String tabela = u.empresa()?"empresa_area":"freelancer_area", fk=u.empresa()?"fk_empresa":"fk_freelancer";
        return Bd.transacao(c->{
            Bd.atualizar(c,"DELETE FROM "+tabela+" WHERE "+fk+"=?",u.id());
            int n=0;
            for(Object bruto:nomes){
                String nome=String.valueOf(bruto).trim(); if(nome.isBlank()) continue;
                Integer id=Bd.um(c,"SELECT idArea FROM area_atuacao WHERE nome=?",rs->rs.getInt(1),nome);
                if(id==null) throw ApiException.invalido("Área não cadastrada no catálogo: "+nome);
                Bd.atualizar(c,"INSERT IGNORE INTO "+tabela+" ("+fk+",fk_area) VALUES (?,?)",u.id(),id); n++;
            }
            return Mapa.de("salvas",n);
        });
    }
}
