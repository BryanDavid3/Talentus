package br.com.talentus;

import br.com.talentus.db.Bd;
import br.com.talentus.servico.*;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/** Massa persistente de demonstração. Todas as contas e documentos são fictícios, para desenvolvimento/testes. */
final class Seed {
    private static final String SENHA="senha1234";
    private static final List<String> AREAS=List.of(
        "Administração e Gestão","Agronegócio","Arquitetura e Urbanismo","Artes e Ilustração","Audiovisual","Automação Industrial",
        "Beleza e Estética","Comércio e Vendas","Comunicação","Construção Civil","Contabilidade e Finanças","Dados e Inteligência Artificial",
        "Design Gráfico","Design de Interiores","Desenvolvimento Mobile","Desenvolvimento Web","Direito e Jurídico","Educação e Ensino",
        "Engenharia Civil","Engenharia Elétrica","Engenharia Mecânica","Eventos","Fotografia","Gastronomia","Gestão de Projetos",
        "Logística","Marketing Digital","Mecatrônica","Medicina e Saúde","Meio Ambiente","Moda e Vestuário","Pesquisa e Ciência",
        "Produção Industrial","Psicologia e RH","Publicidade e Propaganda","Redação e Copywriting","Redes e Infraestrutura","Segurança da Informação",
        "Serviços Gerais","Social Media","Suporte Técnico","Tecnologia","Tradução e Idiomas","Transporte e Mobilidade","Turismo e Hotelaria","UX/UI Design","Vídeo e Edição"
    );
    private Seed() {}

    private static void catalogo() throws Exception {
        Bd.transacao(c->{ for(String a:AREAS) Bd.atualizar(c,"INSERT IGNORE INTO area_atuacao(nome) VALUES (?)",a); return null; });
    }
    private static Usuario empresa(String nome,String base,String email,String foto,String setor,String bio,String cidade,List<String> areas) throws Exception {
        Integer id=Bd.executar(c->Bd.um(c,"SELECT idEmpresa FROM empresa WHERE email=?",rs->rs.getInt(1),email));
        if(id==null){Map<String,Object> r=AuthServico.cadastrarEmpresa(Mapa.de("nome",nome,"cnpj",Validador.completarCnpj(base),"email",email,"senha",SENHA));id=(Integer)r.get("id");}
        final int eid=id;
        Bd.transacao(c->{
            Bd.atualizar(c,"INSERT INTO perfil_empresa(fk_empresa,fotoPerfil) VALUES (?,?) ON DUPLICATE KEY UPDATE fotoPerfil=VALUES(fotoPerfil)",eid,foto);
            Bd.atualizar(c,"INSERT INTO empresa_detalhes(fk_empresa,bio,descricao,setor,cidade,site) VALUES (?,?,?,?,?,?) ON DUPLICATE KEY UPDATE bio=VALUES(bio),descricao=VALUES(descricao),setor=VALUES(setor),cidade=VALUES(cidade),site=VALUES(site)",eid,bio,bio,setor,cidade,"https://"+email.substring(email.indexOf('@')+1).replace(".exemplo",".com.br"));
            for(String a:areas){Integer aid=Bd.um(c,"SELECT idArea FROM area_atuacao WHERE nome=?",rs->rs.getInt(1),a); if(aid!=null)Bd.atualizar(c,"INSERT IGNORE INTO empresa_area(fk_empresa,fk_area) VALUES (?,?)",eid,aid);}
            return null;
        });
        return new Usuario(id,Tipo.EMPRESA);
    }
    private static Usuario freela(String nome,String base,String nasc,String email,String foto,String bio,String skills,String cidade,String disponibilidade,List<String> areas) throws Exception {
        Integer id=Bd.executar(c->Bd.um(c,"SELECT idFreelancer FROM freelancer WHERE email=?",rs->rs.getInt(1),email));
        if(id==null){Map<String,Object> r=AuthServico.cadastrarFreelancer(Mapa.de("nome",nome,"cpf",Validador.completarCpf(base),"dataNasc",nasc,"email",email,"senha",SENHA));id=(Integer)r.get("id");}
        final int fid=id;
        Bd.transacao(c->{
            Bd.atualizar(c,"INSERT INTO perfil_freelancer(fk_freelancer,fotoPerfil) VALUES (?,?) ON DUPLICATE KEY UPDATE fotoPerfil=VALUES(fotoPerfil)",fid,foto);
            Bd.atualizar(c,"INSERT INTO freelancer_detalhes(fk_freelancer,bio,habilidades,portfolioUrl,cidade,disponibilidade) VALUES (?,?,?,?,?,?) ON DUPLICATE KEY UPDATE bio=VALUES(bio),habilidades=VALUES(habilidades),cidade=VALUES(cidade),disponibilidade=VALUES(disponibilidade)",fid,bio,skills,"https://portfolio.exemplo/"+email.substring(0,email.indexOf('@')),cidade,disponibilidade);
            for(String a:areas){Integer aid=Bd.um(c,"SELECT idArea FROM area_atuacao WHERE nome=?",rs->rs.getInt(1),a); if(aid!=null)Bd.atualizar(c,"INSERT IGNORE INTO freelancer_area(fk_freelancer,fk_area) VALUES (?,?)",fid,aid);}
            return null;
        });
        return new Usuario(id,Tipo.FREELANCER);
    }
    private static int demanda(Usuario empresa,String nome,String ini,String fim,String valor,String foto,String area,boolean squad) throws Exception {
        Integer id=Bd.executar(c->Bd.um(c,"SELECT d.idDemanda FROM demanda d JOIN cria cr ON cr.fk_demanda=d.idDemanda WHERE cr.fk_empresa=? AND d.nome=?",rs->rs.getInt(1),empresa.id(),nome));
        if(id!=null){final int existing=id; Bd.transacao(c->{Bd.atualizar(c,"UPDATE demanda SET fotoExemplo=COALESCE(fotoExemplo,?),areaAtuacao=?,modoSquad=? WHERE idDemanda=?",foto,area,squad,existing); if(!Bd.existe(c,"SELECT 1 FROM cofre WHERE fk_demanda=?",existing)){int cf=Bd.inserir(c,"INSERT INTO cofre(quantia,fk_demanda,status) SELECT valor,idDemanda,'AGUARDANDO_DEPOSITO' FROM demanda WHERE idDemanda=?",existing); Bd.atualizar(c,"INSERT INTO cofre_movimentacao(fk_cofre,tipo,quantia,observacao) SELECT ?, 'RESERVA_CRIADA',valor,'Reserva demonstrativa; aguardando depósito.' FROM demanda WHERE idDemanda=?",cf,existing);}return null;});return id;}
        Map<String,Object> r=DemandaServico.criar(empresa,Mapa.de("nome",nome,"dataInicio",ini,"dataFim",fim,"valor",new BigDecimal(valor),"fotoExemplo",foto,"areaAtuacao",area,"modoSquad",squad));
        return (Integer)r.get("id");
    }
    private static void contratar(Usuario e,int demandaId,String status,Usuario... freelancers) throws Exception {
        if(freelancers.length>1){ Bd.transacao(c->{Bd.atualizar(c,"UPDATE demanda SET modoSquad=1 WHERE idDemanda=?",demandaId); for(Usuario f:freelancers)Bd.atualizar(c,"INSERT INTO assinatura_squad(fk_freelancer,status,inicio,fim) VALUES (?,'ATIVA',CURRENT_DATE,DATE_ADD(CURRENT_DATE,INTERVAL 1 YEAR)) ON DUPLICATE KEY UPDATE status='ATIVA',inicio=CURRENT_DATE,fim=DATE_ADD(CURRENT_DATE,INTERVAL 1 YEAR)",f.id());return null;}); }
        for(Usuario f:freelancers){
            if(!Bd.executar(c->Bd.existe(c,"SELECT 1 FROM trabalha WHERE fk_freelancer=? AND fk_demanda=?",f.id(),demandaId))){
                Integer candidatura=Bd.executar(c->Bd.um(c,"SELECT idCandidatura FROM candidatura WHERE fk_freelancer=? AND fk_demanda=? AND status='PENDENTE' ORDER BY idCandidatura DESC LIMIT 1",rs->rs.getInt(1),f.id(),demandaId));
                if(candidatura==null){ Map<String,Object> cr=CandidaturaServico.candidatar(f,demandaId,Mapa.de("mensagem","Perfil de demonstração: candidatura enviada pelo próprio freelancer.")); candidatura=(Integer)cr.get("id"); }
                CandidaturaServico.aceitar(e,candidatura);
            }
        }
        if(status==null)return;
        if(!Bd.executar(c->Bd.existe(c,"SELECT 1 FROM contratos WHERE fk_demanda=?",demandaId)))ContratoServico.criar(e,demandaId);
        String atual=Bd.executar(c->Bd.um(c,"SELECT status FROM contratos WHERE fk_demanda=?",rs->rs.getString(1),demandaId));
        if("Aguardando Início".equals(atual)&&!"Aguardando Início".equals(status))ContratoServico.atualizarStatus(e,demandaId,"Em Andamento");
        if("Em Andamento".equals(status))return;
        if("Concluído".equals(status))ContratoServico.atualizarStatus(e,demandaId,"Concluído");
    }

    static void executar() throws Exception {
        catalogo();
        if(!Bd.executar(c->Bd.existe(c,"SELECT 1 FROM administrador WHERE email='admin@talentus.exemplo'")))
            AdminServico.criarAdministrador("Administrador Talentus","admin@talentus.exemplo",SENHA);

        Usuario nexus=empresa("Nexus Finance Ltda.","112223330001","contato@nexusfinance.exemplo","/media/profiles/companies/nexus.svg","Finanças e Contabilidade","Consultoria financeira e tecnologia aplicada à gestão de negócios.","Nova Lima - MG",List.of("Contabilidade e Finanças","Tecnologia","Dados e Inteligência Artificial"));
        Usuario bloom=empresa("Bloom Agency","445556660001","contato@bloomagency.exemplo","/media/profiles/companies/bloom.svg","Marketing e Comunicação","Agência criativa focada em marcas, conteúdo e comunicação digital.","Belo Horizonte - MG",List.of("Marketing Digital","Design Gráfico","Publicidade e Propaganda"));
        Usuario tech=empresa("TechCorp BH","778889990001","contato@techcorpbh.exemplo","/media/profiles/companies/techcorp.svg","Tecnologia","Desenvolvimento de soluções digitais, infraestrutura e produtos web.","Belo Horizonte - MG",List.of("Desenvolvimento Web","Engenharia de Software","Segurança da Informação"));

        Usuario mariana=freela("Mariana Costa","123456789","1994-03-12","mariana.costa@talentus.exemplo","/media/profiles/freelancers/mariana.jpg","Designer de produto digital com foco em experiências simples e acessíveis.","UI/UX Design, Design de Interfaces, Figma","Nova Lima - MG","Disponível",List.of("UX/UI Design","Design Gráfico","Artes e Ilustração"));
        Usuario alex=freela("Alex Rivera","234567890","1990-07-25","alex.rivera@talentus.exemplo","/media/profiles/freelancers/alex.jpg","Desenvolvedor full stack com experiência em aplicações web.","React, Java, Node.js, APIs","Belo Horizonte - MG","Disponível",List.of("Desenvolvimento Web","Desenvolvimento Mobile","Engenharia de Software"));
        Usuario ricardo=freela("Ricardo Mendes","345678901","1992-11-02","ricardo.mendes@talentus.exemplo","/media/profiles/freelancers/ricardo.jpg","Analista de dados e desenvolvedor de soluções de informação.","SQL, Python, BI, Modelagem de Dados","Nova Lima - MG","Disponível",List.of("Dados e Inteligência Artificial","Tecnologia"));
        Usuario lucas=freela("Lucas Pinheiro","456789012","1996-01-30","lucas.pinheiro@talentus.exemplo","/media/profiles/freelancers/lucas.jpg","Fotógrafo e editor audiovisual para marcas e eventos.","Fotografia, Premiere, Captação, Edição","Belo Horizonte - MG","Projetos",List.of("Fotografia","Audiovisual","Vídeo e Edição"));
        Usuario sofia=freela("Sofia Ferreira","567890123","1998-05-18","sofia.ferreira@talentus.exemplo","/media/profiles/freelancers/sofia.jpg","Redatora com foco em conteúdo de tecnologia e comunicação de marca.","Copywriting, SEO, Revisão, Inglês","Nova Lima - MG","Disponível",List.of("Redação e Copywriting","Marketing Digital","Tradução e Idiomas"));
        Usuario bruno=freela("Bruno Torres","678901234","1989-09-09","bruno.torres@talentus.exemplo","/media/profiles/freelancers/bruno.jpg","Profissional de infraestrutura e segurança da informação.","Linux, Redes, Segurança, Cloud","Belo Horizonte - MG","Disponível",List.of("Segurança da Informação","Redes e Infraestrutura","Suporte Técnico"));
        Usuario camila=freela("Camila Porto","789012345","1999-12-21","camila.porto@talentus.exemplo","/media/profiles/freelancers/camila.jpg","Social media e estrategista de conteúdo para pequenas empresas.","Instagram, Estratégia, Conteúdo, Tráfego","Nova Lima - MG","Disponível",List.of("Social Media","Marketing Digital","Publicidade e Propaganda"));
        Usuario diego=freela("Diego Monteiro","890123456","1993-04-14","diego.monteiro@talentus.exemplo","/media/profiles/freelancers/diego.jpg","Fotógrafo e animador 3D para campanhas e produtos.","Fotografia, Blender, Motion Design","Belo Horizonte - MG","Projetos",List.of("Fotografia","Audiovisual","Artes e Ilustração"));
        Usuario fernanda=freela("Fernanda Lopes","901234567","1995-08-10","fernanda.lopes@talentus.exemplo","/media/profiles/freelancers/fernanda.jpg","Arquiteta com experiência em interiores e visualização 3D.","AutoCAD, Revit, SketchUp","Nova Lima - MG","Disponível",List.of("Arquitetura e Urbanismo","Design de Interiores"));
        Usuario gustavo=freela("Gustavo Almeida","012345678","1991-02-19","gustavo.almeida@talentus.exemplo","/media/profiles/freelancers/gustavo.jpg","Consultor financeiro e analista de planejamento.","Excel, Finanças, Controladoria","Belo Horizonte - MG","Disponível",List.of("Contabilidade e Finanças","Administração e Gestão"));
        Usuario bianca=freela("Bianca Souza","109876543","1997-06-23","bianca.souza@talentus.exemplo","/media/profiles/freelancers/bianca.jpg","Profissional de marketing e comunicação digital.","Branding, Conteúdo, Planejamento","Nova Lima - MG","Disponível",List.of("Marketing Digital","Comunicação","Publicidade e Propaganda"));
        Usuario thiago=freela("Thiago Santos","210987654","1990-10-05","thiago.santos@talentus.exemplo","/media/profiles/freelancers/thiago.jpg","Engenheiro com foco em projetos e automação.","Automação, CAD, Projetos","Belo Horizonte - MG","Disponível",List.of("Automação Industrial","Engenharia Mecânica","Mecatrônica"));

        int d1=demanda(nexus,"UI/UX Designer para Fintech","2026-12-01","2027-01-15","12500.00","/media/demands/design.jpg","UX/UI Design",true);
        contratar(nexus,d1,"Concluído",mariana,alex);
        int d2=demanda(nexus,"Redesign do App Mobile","2026-12-10","2027-02-20","8000.00","/media/demands/desenvolvimento.jpg","Desenvolvimento Mobile",false);
        contratar(nexus,d2,"Em Andamento",alex);
        int d3=demanda(nexus,"Ensaio Fotográfico Corporativo","2026-11-15","2026-12-18","2000.00","/media/demands/audiovisual.jpg","Fotografia",true);
        contratar(nexus,d3,"Concluído",lucas,diego);
        int d4=demanda(bloom,"Social Media Specialist","2026-12-05","2027-01-10","1500.00","/media/demands/marketing.jpg","Marketing Digital",true);
        contratar(bloom,d4,"Concluído",camila,sofia);
        int d5=demanda(bloom,"Campanha de Fim de Ano","2026-12-10","2027-01-10","3200.00","/media/demands/marketing.jpg","Publicidade e Propaganda",false);
        contratar(bloom,d5,"Aguardando Início",camila);
        demanda(bloom,"Brand Identity Designer","2027-01-10","2027-02-20","6000.00","/media/demands/design.jpg","Design Gráfico",false);
        int d6=demanda(tech,"Frontend Developer (React)","2026-12-01","2027-02-28","4500.00","/media/demands/desenvolvimento.jpg","Desenvolvimento Web",true);
        contratar(tech,d6,"Concluído",ricardo,bruno);
        int d7=demanda(tech,"Redator de Conteúdo Tech","2026-12-01","2027-01-10","4000.00","/media/demands/financeiro.jpg","Redação e Copywriting",false);
        contratar(tech,d7,"Concluído",sofia);
        demanda(tech,"Projeto de Arquitetura de Espaço Comercial","2027-01-15","2027-03-15","7800.00","/media/demands/arquitetura.jpg","Arquitetura e Urbanismo",false);

        // Sala de demanda e imagem de referência no histórico do chat, persistida no MySQL.
        try {
            int chat=(Integer)ChatServico.abrir(nexus,d1).get("id");
            boolean anexoExiste=Bd.executar(c->Bd.existe(c,"SELECT 1 FROM chat_anexo WHERE fk_chat=? AND nomeOriginal=?",chat,"referencia-projeto-web.jpg"));
            if(!anexoExiste){
                byte[] bytes=java.nio.file.Files.readAllBytes(java.nio.file.Path.of("public/media/chat/referencia-projeto-web.jpg"));
                ChatServico.enviarImagem(nexus,chat,Mapa.de("nome","referencia-projeto-web.jpg","mime","image/jpeg","base64",java.util.Base64.getEncoder().encodeToString(bytes)));
            }
        } catch(Exception ignorada) { System.out.println("[Talentus] Aviso: não foi possível anexar a imagem demonstrativa ao chat: "+ignorada.getMessage()); }
        System.out.println("[Talentus] Massa de demonstração persistida: 3 empresas, 12 freelancers, 8 demandas e 1 administrador.");
        System.out.println("[Talentus] Senha padrão das contas demonstrativas: " + SENHA);
        System.out.println("[Talentus] Administrador: admin@talentus.exemplo");
    }
}
