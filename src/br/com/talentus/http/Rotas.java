package br.com.talentus.http;

import br.com.talentus.db.Conexao;
import br.com.talentus.servico.AuthServico;
import br.com.talentus.servico.AdminServico;
import br.com.talentus.servico.DenunciaServico;
import br.com.talentus.servico.EmpresaServico;
import br.com.talentus.servico.ChatSolicitacaoServico;
import br.com.talentus.servico.AreaAtuacaoServico;
import br.com.talentus.servico.ContratacaoDiretaServico;
import br.com.talentus.servico.AssinaturaSquadServico;
import br.com.talentus.servico.NotificacaoServico;
import br.com.talentus.servico.Tipo;
import br.com.talentus.servico.AvaliacaoServico;
import br.com.talentus.servico.ChatServico;
import br.com.talentus.servico.CandidaturaServico;
import br.com.talentus.servico.MediaServico;
import br.com.talentus.servico.CofreServico;
import br.com.talentus.servico.ContratoServico;
import br.com.talentus.servico.DemandaServico;
import br.com.talentus.servico.FreelancerServico;
import br.com.talentus.servico.PerfilServico;
import br.com.talentus.servico.Usuario;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Tabela de rotas da API REST/JSON. Cada rota corresponde a um RF do documento. */
public final class Rotas {

    private Rotas() {}

    // limitador simples de tentativas de login por IP + e-mail (10 falhas / 10 min)
    private static final Map<String, Deque<Long>> FALHAS = new HashMap<>();
    private static final int MAX_FALHAS = 10;
    private static final long JANELA_MS = 10 * 60_000L;

    private static synchronized void conferirLimite(String chave) {
        Deque<Long> d = FALHAS.get(chave);
        if (d == null) return;
        long agora = System.currentTimeMillis();
        while (!d.isEmpty() && agora - d.peekFirst() > JANELA_MS) d.pollFirst();
        if (d.size() >= MAX_FALHAS)
            throw new ApiException(429, "Muitas tentativas de acesso. Aguarde alguns minutos e tente novamente.");
    }

    private static synchronized void registrarFalha(String chave) {
        FALHAS.computeIfAbsent(chave, k -> new ArrayDeque<>()).addLast(System.currentTimeMillis());
    }

    private static synchronized void limparFalhas(String chave) {
        FALHAS.remove(chave);
    }

    private static void definirCookie(Req r, String token, long segundos) {
        String v = Sessoes.COOKIE + "=" + token + "; Path=/; HttpOnly; SameSite=Strict; Max-Age=" + segundos;
        r.ex.getResponseHeaders().add("Set-Cookie", v);
    }

    public static void registrar(Servidor s) {

        // ---------------------------------------------------------------- infraestrutura
        s.rota("GET", "/api/health", r -> {
            Map<String, Object> d = Conexao.diagnostico();
            d.remove("url");
            d.remove("usuario");
            return d;
        });

        // ---------------------------------------------------------------- RF001 / RF002 / RF003
        s.rota("POST", "/api/auth/cadastro/empresa", r -> Resp.criado(AuthServico.cadastrarEmpresa(r.corpo())));
        s.rota("POST", "/api/auth/cadastro/freelancer", r -> Resp.criado(AuthServico.cadastrarFreelancer(r.corpo())));

        s.rota("POST", "/api/auth/login", r -> {
            Map<String, Object> d = r.corpo();
            String chave = r.ip() + "|" + String.valueOf(d.get("email")).toLowerCase();
            conferirLimite(chave);
            Usuario u;
            try {
                u = AuthServico.autenticar(d.get("tipo"), d.get("email"), d.get("senha"));
            } catch (ApiException e) {
                if (e.status() == 401) registrarFalha(chave);
                throw e;
            }
            limparFalhas(chave);
            Sessoes.encerrar(r.token());
            definirCookie(r, Sessoes.criar(u), Sessoes.duracaoSegundos());
            Map<String, Object> perfil = u.admin() ? AdminServico.perfil(u) : PerfilServico.obter(u);
            perfil.put("autenticado", true);
            return perfil;
        });

        s.rota("POST", "/api/auth/logout", r -> {
            Sessoes.encerrar(r.token());
            definirCookie(r, "", 0);
            return Mapa.de("ok", true);
        });

        s.rota("GET", "/api/auth/sessao", r -> {
            Usuario u = r.usuarioOuNull();
            if (u == null) return Mapa.de("autenticado", false);
            Map<String, Object> perfil = u.admin() ? AdminServico.perfil(u) : PerfilServico.obter(u);
            perfil.put("autenticado", true);
            return perfil;
        });

        // ---------------------------------------------------------------- RF004
        s.rota("GET", "/api/perfil", r -> PerfilServico.obter(r.usuario()));
        s.rota("PUT", "/api/perfil", r -> PerfilServico.atualizar(r.usuario(), r.corpo()));
        s.rota("POST", "/api/perfil/foto", r -> MediaServico.salvar(r.usuario(), "foto", r.corpo()));
        s.rota("POST", "/api/media/demanda", r -> MediaServico.salvarImagemDemanda(r.usuario(), r.corpo()));
        s.rota("POST", "/api/perfil/video-pitch", r -> MediaServico.salvar(r.usuario(), "video-pitch", r.corpo()));
        s.rota("GET", "/api/perfil/resumo", r -> PerfilServico.resumo(r.usuario()));

        // ---------------------------------------------------------------- RF005 / RF006
        s.rota("GET", "/api/demandas", r -> DemandaServico.listar(r.usuario(), "1".equals(r.consulta("minhas"))));
        s.rota("POST", "/api/demandas", r -> Resp.criado(DemandaServico.criar(r.usuario(), r.corpo())));
        s.rota("GET", "/api/demandas/{id}", r -> DemandaServico.detalhar(r.usuario(), r.id("id")));
        s.rota("PUT", "/api/demandas/{id}", r -> DemandaServico.editar(r.usuario(), r.id("id"), r.corpo()));
        // A associação direta por empresa foi desativada. Somente candidaturas enviadas pelo freelancer podem ser aceitas.
        s.rota("POST", "/api/demandas/{id}/candidaturas",
                r -> Resp.criado(CandidaturaServico.candidatar(r.usuario(), r.id("id"), r.corpo())));
        s.rota("POST", "/api/candidaturas/{id}/aceitar",
                r -> CandidaturaServico.aceitar(r.usuario(), r.id("id")));
        s.rota("POST", "/api/candidaturas/{id}/recusar",
                r -> CandidaturaServico.recusar(r.usuario(), r.id("id")));

        // ---------------------------------------------------------------- RF007
        s.rota("POST", "/api/demandas/{id}/contrato", r -> Resp.criado(ContratoServico.criar(r.usuario(), r.id("id"))));
        s.rota("PUT", "/api/demandas/{id}/contrato",
                r -> ContratoServico.atualizarStatus(r.usuario(), r.id("id"), r.corpo().get("status")));

        // ---------------------------------------------------------------- RF008
        s.rota("GET", "/api/cofre", r -> DemandaServico.cofres(r.usuario()));
        s.rota("POST", "/api/demandas/{id}/cofre",
                r -> Resp.criado(CofreServico.registrar(r.usuario(), r.id("id"), r.corpo().get("quantia"))));
        s.rota("PUT", "/api/demandas/{id}/cofre",
                r -> CofreServico.atualizar(r.usuario(), r.id("id"), r.corpo().get("quantia")));

        // ---------------------------------------------------------------- RF009
        s.rota("POST", "/api/demandas/{id}/chat", r -> ChatServico.abrir(r.usuario(), r.id("id")));
        s.rota("GET", "/api/chats", r -> ChatServico.listar(r.usuario()));
        s.rota("GET", "/api/chats/{id}", r -> ChatServico.obter(r.usuario(), r.id("id")));
        s.rota("POST", "/api/chats/{id}/mensagens",
                r -> Resp.criado(ChatServico.enviar(r.usuario(), r.id("id"), r.corpo().get("texto"))));
        s.rota("PUT", "/api/chats/{id}/arquivos",
                r -> ChatServico.definirArquivos(r.usuario(), r.id("id"), r.corpo().get("arquivos")));
        s.rota("POST", "/api/chats/direto", r -> Resp.criado(ChatSolicitacaoServico.solicitar(r.usuario(), String.valueOf(r.corpo().get("destinatarioTipo")), Integer.parseInt(String.valueOf(r.corpo().get("destinatarioId"))))));
        s.rota("GET", "/api/chat-solicitacoes", r -> ChatSolicitacaoServico.listarPendentes(r.usuario()));
        s.rota("POST", "/api/chat-solicitacoes/{id}/aceitar", r -> ChatSolicitacaoServico.responder(r.usuario(), Long.parseLong(r.vars.get("id")), true));
        s.rota("POST", "/api/chat-solicitacoes/{id}/recusar", r -> ChatSolicitacaoServico.responder(r.usuario(), Long.parseLong(r.vars.get("id")), false));
        s.rota("POST", "/api/chats/{id}/imagens", r -> Resp.criado(ChatServico.enviarImagem(r.usuario(), r.id("id"), r.corpo())));
        s.rota("DELETE", "/api/chats/{id}", r -> ChatServico.excluir(r.usuario(), r.id("id")));

        // ---------------------------------------------------------------- notificações, empresas públicas e denúncias
        s.rota("GET", "/api/notificacoes", r -> NotificacaoServico.listar(r.usuario()));
        s.rota("POST", "/api/notificacoes/{id}/lida", r -> NotificacaoServico.marcarLida(r.usuario(), Long.parseLong(r.vars.get("id"))));
        s.rota("POST", "/api/notificacoes/lidas", r -> NotificacaoServico.marcarTodas(r.usuario()));
        s.rota("GET", "/api/empresas", r -> EmpresaServico.listar(r.consulta("q")));
        s.rota("GET", "/api/empresas/{id}", r -> EmpresaServico.perfil(r.usuario(), r.id("id")));
        s.rota("GET", "/api/areas", r -> AreaAtuacaoServico.listar());
        s.rota("PUT", "/api/areas/perfil", r -> AreaAtuacaoServico.definir(r.usuario(), (java.util.List<?>) r.corpo().getOrDefault("areas", java.util.List.of())));
        s.rota("POST", "/api/freelancers/{id}/contratacoes", r -> Resp.criado(ContratacaoDiretaServico.criar(r.usuario(), r.id("id"), r.corpo())));
        s.rota("GET", "/api/contratacoes/pendentes", r -> ContratacaoDiretaServico.listarPendentes(r.usuario()));
        s.rota("GET", "/api/squad", r -> AssinaturaSquadServico.estado(r.usuario()));
        s.rota("POST", "/api/squad/solicitar", r -> Resp.criado(AssinaturaSquadServico.solicitar(r.usuario())));
        s.rota("GET", "/api/admin/squad", r -> AssinaturaSquadServico.pendentes(r.usuario()));
        s.rota("POST", "/api/admin/squad/{id}/ativar", r -> AssinaturaSquadServico.ativar(r.usuario(), r.id("id")));
        s.rota("POST", "/api/contratacoes/{id}/aceitar", r -> ContratacaoDiretaServico.responder(r.usuario(), Long.parseLong(r.vars.get("id")), true));
        s.rota("POST", "/api/contratacoes/{id}/recusar", r -> ContratacaoDiretaServico.responder(r.usuario(), Long.parseLong(r.vars.get("id")), false));
        s.rota("GET", "/api/admin/cofre", r -> CofreServico.listarAdmin(r.usuario()));
        s.rota("POST", "/api/admin/demandas/{id}/cofre/deposito", r -> CofreServico.confirmarDeposito(r.usuario(), r.id("id")));
        s.rota("POST", "/api/denuncias", r -> Resp.criado(DenunciaServico.criar(r.usuario(), r.corpo())));

        // ---------------------------------------------------------------- painel de administração
        s.rota("GET", "/api/admin/dashboard", r -> AdminServico.dashboard(r.usuario()));
        s.rota("GET", "/api/admin/denuncias", r -> AdminServico.denuncias(r.usuario(), r.consulta("status")));
        s.rota("GET", "/api/admin/contas", r -> AdminServico.contas(r.usuario(), r.consulta("termo"), r.consulta("status")));
        s.rota("POST", "/api/admin/denuncias/{id}/analisar", r -> AdminServico.analisar(r.usuario(), Long.parseLong(r.vars.get("id")), r.corpo()));
        s.rota("POST", "/api/admin/contas/{tipo}/{id}/status", r -> {
            var resultado = AdminServico.alterarStatusConta(r.usuario(), r.vars.get("tipo"), r.id("id"), r.corpo());
            if ("BANIR".equalsIgnoreCase(String.valueOf(r.corpo().get("acao"))))
                Sessoes.encerrarUsuario(Tipo.de(r.vars.get("tipo")), r.id("id"));
            return resultado;
        });

        // ---------------------------------------------------------------- RF010
        s.rota("GET", "/api/freelancers", r -> {
            r.usuario();
            return FreelancerServico.listar();
        });
        s.rota("GET", "/api/freelancers/{id}", r -> FreelancerServico.perfil(r.usuario(), r.id("id")));
        s.rota("PUT", "/api/freelancers/{id}/avaliacao",
                r -> AvaliacaoServico.avaliar(r.usuario(), r.id("id"), r.corpo().get("nota")));
    }
}
