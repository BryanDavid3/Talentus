package br.com.talentus.http;

import br.com.talentus.servico.Usuario;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Json;
import com.sun.net.httpserver.HttpExchange;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Requisição já interpretada: variáveis de rota, query string, corpo JSON e usuário da sessão. */
public final class Req {

    public final HttpExchange ex;
    public final String metodo;
    public final Map<String, String> vars;
    private final Map<String, String> consulta = new HashMap<>();
    private final String corpoTexto;
    private Map<String, Object> corpo;
    private String token;
    private boolean tokenLido;

    Req(HttpExchange ex, Map<String, String> vars, String corpoTexto) {
        this.ex = ex;
        this.metodo = ex.getRequestMethod();
        this.vars = vars;
        this.corpoTexto = corpoTexto;
        String q = ex.getRequestURI().getRawQuery();
        if (q != null) {
            for (String par : q.split("&")) {
                if (par.isEmpty()) continue;
                int i = par.indexOf('=');
                String k = URLDecoder.decode(i < 0 ? par : par.substring(0, i), StandardCharsets.UTF_8);
                String v = i < 0 ? "" : URLDecoder.decode(par.substring(i + 1), StandardCharsets.UTF_8);
                consulta.put(k, v);
            }
        }
    }

    public String consulta(String nome) {
        return consulta.get(nome);
    }

    public Map<String, Object> corpo() {
        if (corpo == null) corpo = Json.lerObjeto(corpoTexto);
        return corpo;
    }

    public int id(String nome) {
        try {
            return Integer.parseInt(vars.get(nome));
        } catch (NumberFormatException e) {
            throw ApiException.invalido("Identificador inválido.");
        }
    }

    /** Token do cookie de sessão (ou null). */
    public String token() {
        if (!tokenLido) {
            tokenLido = true;
            String cookies = ex.getRequestHeaders().getFirst("Cookie");
            if (cookies != null) {
                for (String c : cookies.split(";")) {
                    String[] kv = c.trim().split("=", 2);
                    if (kv.length == 2 && kv[0].equals(Sessoes.COOKIE)) token = kv[1];
                }
            }
        }
        return token;
    }

    /** Usuário autenticado ou null. */
    public Usuario usuarioOuNull() {
        return Sessoes.obter(token());
    }

    /** RN019: exige sessão válida (401 caso contrário). */
    public Usuario usuario() {
        Usuario u = usuarioOuNull();
        if (u == null) throw ApiException.naoAutenticado("Sessão expirada ou inexistente. Entre novamente.");
        return u;
    }

    public String ip() {
        return ex.getRemoteAddress().getAddress().getHostAddress();
    }
}
