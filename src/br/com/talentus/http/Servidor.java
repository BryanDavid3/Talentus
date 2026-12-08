package br.com.talentus.http;

import br.com.talentus.config.Config;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Json;
import br.com.talentus.util.Mapa;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

/** Servidor HTTP embutido no JDK (com.sun.net.httpserver): serve a API JSON em /api e o frontend estático em /. */
public final class Servidor {

    @FunctionalInterface
    public interface Handler {
        Object tratar(Req r) throws Exception;
    }

    private record Rota(String metodo, String[] segmentos, Handler handler) {}

    private static final int LIMITE_CORPO = 34 * 1024 * 1024; // foto/vídeo de perfil em Base64

    private final List<Rota> rotas = new ArrayList<>();
    private HttpServer http;
    private Path raiz;

    public void rota(String metodo, String padrao, Handler h) {
        rotas.add(new Rota(metodo, padrao.substring(1).split("/"), h));
    }

    public void iniciar() throws IOException {
        raiz = Paths.get(Config.texto("web.pasta", "public")).toAbsolutePath().normalize();
        int porta = Config.inteiro("server.port", 8080);
        http = HttpServer.create(new InetSocketAddress(porta), 0);
        http.setExecutor(Executors.newFixedThreadPool(16));
        http.createContext("/", this::tratar);
        http.start();
    }

    public void parar() {
        if (http != null) http.stop(0);
    }

    // ------------------------------------------------------------------ entrada

    private void tratar(HttpExchange ex) throws IOException {
        try {
            cabecalhosSeguranca(ex);
            String caminho = ex.getRequestURI().getPath();
            if (caminho.equals("/api") || caminho.startsWith("/api/")) api(ex, caminho);
            else estatico(ex, caminho);
        } catch (Throwable t) {
            System.err.println("[Talentus] Erro inesperado: " + t);
            t.printStackTrace();
            try {
                json(ex, 500, Mapa.de("erro", "Erro interno do servidor."));
            } catch (Throwable ignorada) {
                // conexão já fechada
            }
        } finally {
            ex.close();
        }
    }

    private static void cabecalhosSeguranca(HttpExchange ex) {
        var h = ex.getResponseHeaders();
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        h.set("Referrer-Policy", "same-origin");
        h.set("Content-Security-Policy",
                "default-src 'self'; script-src 'self' 'unsafe-inline'; "
                                + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com https://cdn.jsdelivr.net; "
                + "font-src 'self' https://fonts.gstatic.com https://cdn.jsdelivr.net; img-src 'self' data: blob:; "
                + "media-src 'self' blob:; connect-src 'self'; frame-ancestors 'none'");
    }

    // ------------------------------------------------------------------ API

    private void api(HttpExchange ex, String caminho) throws IOException {
        String metodo = ex.getRequestMethod();
        try {
            if (!metodo.equals("GET") && !metodo.equals("HEAD")) verificarOrigem(ex);

            String[] seg = caminho.substring(1).split("/");
            Handler h = null;
            Map<String, String> vars = new HashMap<>();
            boolean caminhoExiste = false;
            for (Rota r : rotas) {
                Map<String, String> v = casar(r.segmentos(), seg);
                if (v == null) continue;
                caminhoExiste = true;
                if (r.metodo().equals(metodo)) {
                    h = r.handler();
                    vars = v;
                    break;
                }
            }
            if (h == null) {
                throw caminhoExiste ? new ApiException(405, "Método não permitido.") : ApiException.naoEncontrado("Rota não encontrada.");
            }

            String corpo = "";
            if (metodo.equals("POST") || metodo.equals("PUT") || metodo.equals("PATCH")) {
                byte[] bytes = ex.getRequestBody().readNBytes(LIMITE_CORPO + 1);
                if (bytes.length > LIMITE_CORPO) throw new ApiException(413, "Corpo da requisição muito grande.");
                corpo = new String(bytes, StandardCharsets.UTF_8);
                String tipo = ex.getRequestHeaders().getFirst("Content-Type");
                if (!corpo.isBlank() && (tipo == null || !tipo.toLowerCase().contains("application/json")))
                    throw new ApiException(415, "Use Content-Type: application/json.");
            }

            Object resultado = h.tratar(new Req(ex, vars, corpo));
            if (resultado instanceof Resp r) json(ex, r.status(), r.corpo());
            else json(ex, 200, resultado);

        } catch (ApiException e) {
            json(ex, e.status(), Mapa.de("erro", e.getMessage()));
        } catch (SQLException e) {
            ApiException t = Erros.traduzir(e);
            if (t != null) {
                json(ex, t.status(), Mapa.de("erro", t.getMessage()));
            } else {
                System.err.println("[Talentus] Erro de banco: " + e);
                json(ex, 500, Mapa.de("erro", "Erro ao acessar o banco de dados. Verifique a conexão com o MySQL."));
            }
        } catch (Exception e) {
            System.err.println("[Talentus] Erro: " + e);
            e.printStackTrace();
            json(ex, 500, Mapa.de("erro", "Erro interno do servidor."));
        }
    }

    private static Map<String, String> casar(String[] padrao, String[] real) {
        if (padrao.length != real.length) return null;
        Map<String, String> v = new HashMap<>();
        for (int i = 0; i < padrao.length; i++) {
            String p = padrao[i];
            if (p.startsWith("{") && p.endsWith("}")) v.put(p.substring(1, p.length() - 1), real[i]);
            else if (!p.equals(real[i])) return null;
        }
        return v;
    }

    /** Defesa extra contra CSRF: se houver cabeçalho Origin, ele precisa ser o mesmo host da requisição. */
    private static void verificarOrigem(HttpExchange ex) {
        String origem = ex.getRequestHeaders().getFirst("Origin");
        if (origem == null || origem.isEmpty()) return;
        String host = ex.getRequestHeaders().getFirst("Host");
        try {
            URI u = URI.create(origem);
            String o = u.getPort() < 0 ? u.getHost() : u.getHost() + ":" + u.getPort();
            if (host != null && o.equalsIgnoreCase(host)) return;
        } catch (IllegalArgumentException ignorada) {
            // cai no erro abaixo
        }
        throw ApiException.proibido("Origem da requisição não permitida.");
    }

    private static void json(HttpExchange ex, int status, Object corpo) throws IOException {
        byte[] bytes = Json.escrever(corpo).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    // ------------------------------------------------------------------ arquivos estáticos (frontend)

    private void estatico(HttpExchange ex, String caminho) throws IOException {
        String metodo = ex.getRequestMethod();
        if (!metodo.equals("GET") && !metodo.equals("HEAD")) {
            json(ex, 405, Mapa.de("erro", "Método não permitido."));
            return;
        }
        String rel = caminho.equals("/") ? "index.html" : caminho.substring(1);
        Path arquivo;
        try {
            arquivo = raiz.resolve(rel).normalize();
        } catch (RuntimeException e) {
            json(ex, 400, Mapa.de("erro", "Caminho inválido."));
            return;
        }
        if (!arquivo.startsWith(raiz) || !Files.isRegularFile(arquivo)) {
            json(ex, 404, Mapa.de("erro", "Arquivo não encontrado."));
            return;
        }
        byte[] bytes = Files.readAllBytes(arquivo);
        ex.getResponseHeaders().set("Content-Type", tipo(arquivo.getFileName().toString()));
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, metodo.equals("HEAD") ? -1 : bytes.length);
        if (!metodo.equals("HEAD")) {
            try (OutputStream os = ex.getResponseBody()) {
                os.write(bytes);
            }
        }
    }

    private static String tipo(String nome) {
        String n = nome.toLowerCase();
        if (n.endsWith(".html")) return "text/html; charset=utf-8";
        if (n.endsWith(".css")) return "text/css; charset=utf-8";
        if (n.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (n.endsWith(".webmanifest")) return "application/manifest+json; charset=utf-8";
        if (n.endsWith(".json")) return "application/json; charset=utf-8";
        if (n.endsWith(".svg")) return "image/svg+xml";
        if (n.endsWith(".jpg") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".webp")) return "image/webp";
        if (n.endsWith(".mp4")) return "video/mp4";
        if (n.endsWith(".webm")) return "video/webm";
        if (n.endsWith(".png")) return "image/png";
        if (n.endsWith(".ico")) return "image/x-icon";
        if (n.endsWith(".txt")) return "text/plain; charset=utf-8";
        return "application/octet-stream";
    }
}
