package br.com.talentus.http;

import br.com.talentus.config.Config;
import br.com.talentus.servico.Usuario;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * RN019/RN020: sessões no servidor. O cookie guarda só um token aleatório; a sessão guarda id + tipo de conta.
 * O logout invalida a sessão. A expiração é deslizante (renovada a cada uso).
 */
public final class Sessoes {

    public static final String COOKIE = "TALENTUS_SESSAO";

    private static final SecureRandom RNG = new SecureRandom();
    private static final Map<String, Sessao> MAPA = new ConcurrentHashMap<>();

    private static final class Sessao {
        final Usuario usuario;
        volatile long expira;

        Sessao(Usuario usuario, long expira) {
            this.usuario = usuario;
            this.expira = expira;
        }
    }

    private Sessoes() {}

    public static long duracaoSegundos() {
        return Math.max(1, Config.inteiro("sessao.horas", 8)) * 3600L;
    }

    public static String criar(Usuario u) {
        limparExpiradas();
        byte[] b = new byte[32];
        RNG.nextBytes(b);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
        MAPA.put(token, new Sessao(u, System.currentTimeMillis() + duracaoSegundos() * 1000L));
        return token;
    }

    public static Usuario obter(String token) {
        if (token == null || token.isEmpty()) return null;
        Sessao s = MAPA.get(token);
        if (s == null) return null;
        long agora = System.currentTimeMillis();
        if (s.expira < agora) {
            MAPA.remove(token);
            return null;
        }
        s.expira = agora + duracaoSegundos() * 1000L;
        return s.usuario;
    }

    public static void encerrar(String token) {
        if (token != null) MAPA.remove(token);
    }

    /** Revoga todas as sessões de uma conta suspensa. */
    public static void encerrarUsuario(br.com.talentus.servico.Tipo tipo, int id) {
        MAPA.entrySet().removeIf(e -> e.getValue().usuario.id() == id && e.getValue().usuario.tipo() == tipo);
    }

    private static void limparExpiradas() {
        long agora = System.currentTimeMillis();
        MAPA.entrySet().removeIf(e -> e.getValue().expira < agora);
    }
}
