package br.com.talentus.servico;

import br.com.talentus.config.Config;
import br.com.talentus.db.Bd;
import br.com.talentus.seguranca.CifraChat;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Chat de demanda e conversa direta, com histórico cifrado e anexos de imagem higienizados. */
public final class ChatServico {
    private static final int LIMITE_TEXT = 65_535;
    private static final int MAX_MENSAGEM = 2000;
    private static final int MAX_IMAGEM = 4 * 1024 * 1024;
    private static final int MAX_DIMENSAO = 5000;
    private static final long MAX_PIXELS = 16_000_000L;
    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private ChatServico() {}

    private static LocalDateTime agora() {
        return LocalDateTime.now(ZoneId.of(Config.texto("app.fusoHorario", "America/Sao_Paulo")));
    }

    private static void exigirParticipante(Connection c, Usuario u, int chatId) throws SQLException {
        if (!Bd.existe(c, "SELECT 1 FROM chat WHERE idChat = ?", chatId)) throw ApiException.naoEncontrado("Chat não encontrado.");
        boolean ok = u.empresa()
                ? Bd.existe(c, "SELECT 1 FROM retem WHERE fk_chat = ? AND fk_empresa = ?", chatId, u.id())
                : u.freelancer() && Bd.existe(c, "SELECT 1 FROM tem WHERE fk_chat = ? AND fk_freelancer = ?", chatId, u.id());
        if (!ok) throw ApiException.proibido("Você não participa desta conversa.");
    }

    private static void restaurarVisibilidade(Connection c, Usuario u, int chatId) throws SQLException {
        Bd.atualizar(c, "DELETE FROM chat_oculto WHERE fk_chat = ? AND usuarioTipo = ? AND usuarioId = ?", chatId, u.tipo().name(), u.id());
    }

    private static String decifrarHistorico(String cifrado) {
        if (cifrado == null || cifrado.isEmpty()) return "";
        try { return CifraChat.decifrar(cifrado); }
        catch (RuntimeException e) { throw new ApiException(500, "Não foi possível decifrar o histórico. Verifique a chave Jasypt (jasypt.chave)."); }
    }

    public static Map<String, Object> abrir(Usuario u, int demandaId) throws Exception {
        u.exigirEmpresa("Somente a empresa responsável pode abrir o chat da demanda.");
        return Bd.transacao(c -> {
            DemandaServico.exigirResponsavel(c, u, demandaId, "Somente a empresa responsável pode abrir o chat da demanda.");
            Integer chat = Bd.um(c, "SELECT idChat FROM chat WHERE fk_demanda = ? FOR UPDATE", rs -> rs.getInt(1), demandaId);
            boolean novo = chat == null;
            if (novo) {
                chat = Bd.inserir(c, "INSERT INTO chat (arquivos, historico, fk_demanda) VALUES (NULL, NULL, ?)", demandaId);
                Bd.atualizar(c, "INSERT INTO retem (fk_empresa, fk_chat) VALUES (?, ?)", u.id(), chat);
            }
            final int chatId = chat;
            List<Integer> frees = Bd.listar(c, "SELECT fk_freelancer FROM trabalha WHERE fk_demanda = ?", rs -> rs.getInt(1), demandaId);
            for (int f : frees) if (!Bd.existe(c, "SELECT 1 FROM tem WHERE fk_freelancer = ? AND fk_chat = ?", f, chatId))
                Bd.atualizar(c, "INSERT INTO tem (fk_freelancer, fk_chat) VALUES (?, ?)", f, chatId);
            restaurarVisibilidade(c, u, chatId);
            return Mapa.de("id", chatId, "criado", novo);
        });
    }

    /** Fluxo antigo desativado: conversas diretas precisam de solicitação e aceite do destinatário. */
    @Deprecated
    public static Map<String, Object> iniciarDireto(Usuario u, int freelancerId) {
        throw ApiException.proibido("Conversas diretas exigem convite e aceite do destinatário.");
    }

    public static List<Map<String, Object>> listar(Usuario u) throws Exception {
        return Bd.executar(c -> {
            String participa = u.empresa()
                    ? "EXISTS (SELECT 1 FROM retem v WHERE v.fk_chat = ch.idChat AND v.fk_empresa = ?)"
                    : "EXISTS (SELECT 1 FROM tem v WHERE v.fk_chat = ch.idChat AND v.fk_freelancer = ?)";
            List<Object[]> linhas = Bd.listar(c,
                    "SELECT ch.idChat, ch.fk_demanda, d.nome AS demandaNome, e.nome AS empresaNome, f.nome AS freelancerNome, "
                    + "ch.historico, cd.fk_empresa, cd.fk_freelancer "
                    + "FROM chat ch LEFT JOIN demanda d ON d.idDemanda = ch.fk_demanda "
                    + "LEFT JOIN retem r ON r.fk_chat = ch.idChat LEFT JOIN empresa e ON e.idEmpresa = r.fk_empresa "
                    + "LEFT JOIN chat_direto cd ON cd.fk_chat = ch.idChat LEFT JOIN freelancer f ON f.idFreelancer = cd.fk_freelancer WHERE " + participa
                    + " AND NOT EXISTS (SELECT 1 FROM chat_oculto o WHERE o.fk_chat = ch.idChat AND o.usuarioTipo = ? AND o.usuarioId = ?) "
                    + "GROUP BY ch.idChat, ch.fk_demanda, d.nome, e.nome, f.nome, ch.historico, cd.fk_empresa, cd.fk_freelancer",
                    rs -> new Object[]{rs.getInt("idChat"), (Integer) rs.getObject("fk_demanda"), rs.getString("demandaNome"),
                            rs.getString("empresaNome"), rs.getString("freelancerNome"), rs.getString("historico"),
                            (Integer) rs.getObject("fk_empresa"), (Integer) rs.getObject("fk_freelancer")},
                    u.id(), u.tipo().name(), u.id());
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object[] l : linhas) {
                int id = (Integer) l[0];
                boolean direta = l[1] == null;
                List<HistoricoChat.Entrada> msgs = HistoricoChat.ler(decifrarHistorico((String) l[5]));
                HistoricoChat.Entrada ultima = msgs.isEmpty() ? null : msgs.get(msgs.size() - 1);
                String nome = direta ? (u.empresa() ? (String) l[4] : (String) l[3]) : (String) l[2];
                int parceiroId = direta ? (u.empresa() ? (Integer) l[7] : (Integer) l[6]) : 0;
                String parceiroTipo = direta ? (u.empresa() ? "FREELANCER" : "EMPRESA") : null;
                out.add(Mapa.de("id", id, "demandaId", l[1], "demandaNome", nome == null ? "Conversa" : nome,
                        "empresa", l[3], "tipoConversa", direta ? "DIRETA" : "DEMANDA", "parceiroId", parceiroId,
                        "parceiroTipo", parceiroTipo, "qtdMensagens", msgs.size(),
                        "ultimaMensagem", ultima == null ? null : Mapa.de("dataHora", ultima.dataHora(), "autor", ultima.autor(), "texto", ultima.texto())));
            }
            out.sort(Comparator.comparing((Map<String, Object> m) -> ultimaData(m)).reversed());
            return out;
        });
    }

    @SuppressWarnings("unchecked")
    private static String ultimaData(Map<String, Object> m) {
        Map<String, Object> um = (Map<String, Object>) m.get("ultimaMensagem");
        return um == null ? "" : (String) um.get("dataHora");
    }

    public static Map<String, Object> obter(Usuario u, int chatId) throws Exception {
        return Bd.executar(c -> {
            exigirParticipante(c, u, chatId);
            restaurarVisibilidade(c, u, chatId);
            Object[] ch = Bd.um(c,
                    "SELECT ch.fk_demanda, d.nome, ch.arquivos, ch.historico, r.fk_empresa, e.nome, cd.fk_freelancer, f.nome "
                    + "FROM chat ch LEFT JOIN demanda d ON d.idDemanda = ch.fk_demanda "
                    + "LEFT JOIN retem r ON r.fk_chat = ch.idChat LEFT JOIN empresa e ON e.idEmpresa = r.fk_empresa "
                    + "LEFT JOIN chat_direto cd ON cd.fk_chat = ch.idChat LEFT JOIN freelancer f ON f.idFreelancer = cd.fk_freelancer "
                    + "WHERE ch.idChat = ?",
                    rs -> new Object[]{(Integer) rs.getObject(1), rs.getString(2), rs.getString(3), rs.getString(4),
                            rs.getObject(5) == null ? null : rs.getInt(5), rs.getString(6),
                            rs.getObject(7) == null ? null : rs.getInt(7), rs.getString(8)}, chatId);
            boolean direta = ch[0] == null;
            List<Map<String, Object>> frees = Bd.listar(c,
                    "SELECT f.idFreelancer, f.nome FROM tem t JOIN freelancer f ON f.idFreelancer = t.fk_freelancer WHERE t.fk_chat = ? ORDER BY f.nome",
                    rs -> Mapa.de("id", rs.getInt(1), "nome", rs.getString(2)), chatId);
            List<Map<String, Object>> mensagens = new ArrayList<>();
            for (HistoricoChat.Entrada e : HistoricoChat.ler(decifrarHistorico((String) ch[3]))) {
                Map<String, Object> msg = Mapa.de("dataHora", e.dataHora(), "tipo", e.tipo(), "autorId", e.autorId(),
                        "autor", e.autor(), "texto", e.texto());
                if (e.texto().startsWith("\u0001ANEXO:")) {
                    try {
                        long anexoId = Long.parseLong(e.texto().substring(7));
                        Map<String, Object> anexo = Bd.um(c, "SELECT nomeOriginal, caminho, mime, tamanho FROM chat_anexo WHERE idAnexo = ? AND fk_chat = ?",
                                rs -> Mapa.de("nome", rs.getString(1), "url", rs.getString(2), "mime", rs.getString(3), "tamanho", rs.getInt(4)), anexoId, chatId);
                        msg.put("anexo", anexo);
                        msg.put("texto", "Imagem compartilhada");
                    } catch (NumberFormatException ignorada) { msg.put("texto", "Anexo indisponível"); }
                }
                mensagens.add(msg);
            }
            String nome = direta ? (u.empresa() ? (String) ch[7] : (String) ch[5]) : (String) ch[1];
            return Mapa.de("id", chatId, "demandaId", ch[0], "demandaNome", nome == null ? "Conversa" : nome,
                    "tipoConversa", direta ? "DIRETA" : "DEMANDA", "arquivos", ch[2],
                    "empresa", Mapa.de("id", ch[4], "nome", ch[5]), "freelancers", frees, "mensagens", mensagens);
        });
    }

    private static String nomeAutor(Connection c, Usuario u) throws SQLException {
        String sql = u.empresa() ? "SELECT nome FROM empresa WHERE idEmpresa = ?" : "SELECT nome FROM freelancer WHERE idFreelancer = ?";
        return Bd.um(c, sql, rs -> rs.getString(1), u.id());
    }

    private static void notificarOutros(Connection c, Usuario u, int chatId, String autor) throws Exception {
        if (u.empresa()) {
            for (Integer id : Bd.listar(c, "SELECT fk_freelancer FROM tem WHERE fk_chat = ? AND fk_freelancer <> 0", rs -> rs.getInt(1), chatId))
                NotificacaoServico.criar(c, Tipo.FREELANCER.name(), id, "Nova mensagem", autor + " enviou uma mensagem para você.", "/chat");
        } else {
            Integer empresa = Bd.um(c, "SELECT fk_empresa FROM retem WHERE fk_chat = ?", rs -> rs.getInt(1), chatId);
            if (empresa != null) NotificacaoServico.criar(c, Tipo.EMPRESA.name(), empresa, "Nova mensagem", autor + " enviou uma mensagem para você.", "/chat");
        }
    }

    public static Map<String, Object> enviar(Usuario u, int chatId, Object textoBruto) throws Exception {
        String texto = Validador.texto(textoBruto);
        if (texto.isEmpty()) throw ApiException.invalido("Digite uma mensagem.");
        if (texto.length() > MAX_MENSAGEM) throw ApiException.invalido("A mensagem deve ter no máximo " + MAX_MENSAGEM + " caracteres.");
        FiltroConteudo.validarMensagem(texto);
        return Bd.transacao(c -> {
            exigirParticipante(c, u, chatId);
            String cifrado = Bd.um(c, "SELECT historico FROM chat WHERE idChat = ? FOR UPDATE", rs -> rs.getString(1), chatId);
            String nome = nomeAutor(c, u);
            HistoricoChat.Entrada nova = new HistoricoChat.Entrada(agora().format(FORMATO), u.tipo().name(), u.id(), nome, texto);
            String novoCifrado = CifraChat.cifrar(HistoricoChat.acrescentar(decifrarHistorico(cifrado), nova));
            if (novoCifrado.getBytes(StandardCharsets.UTF_8).length > LIMITE_TEXT) throw ApiException.regra("O histórico deste chat atingiu o limite de armazenamento.");
            Bd.atualizar(c, "UPDATE chat SET historico = ? WHERE idChat = ?", novoCifrado, chatId);
            notificarOutros(c, u, chatId, nome);
            return Mapa.de("dataHora", nova.dataHora(), "tipo", nova.tipo(), "autorId", nova.autorId(), "autor", nova.autor(), "texto", nova.texto());
        });
    }

    /** Anexos do chat: somente JPEG/PNG; valida assinatura, decodifica e regrava para remover metadados. */
    public static Map<String, Object> enviarImagem(Usuario u, int chatId, Map<String, Object> dados) throws Exception {
        String nome = Validador.texto(dados.get("nome"));
        if (nome.isBlank()) nome = "imagem";
        nome = nome.replaceAll("[\\r\\n\\\\/<>:\"|?*]", "_");
        if (nome.length() > 180) nome = nome.substring(0, 180);
        final String nomeFinal = nome;
        String mime = Validador.texto(dados.get("mime")).toLowerCase();
        if (!mime.equals("image/jpeg") && !mime.equals("image/png")) throw ApiException.invalido("O chat aceita somente fotos JPEG ou PNG. Outros arquivos são bloqueados por segurança.");
        String base64 = Validador.texto(dados.get("base64"));
        int prefix = base64.indexOf("base64,");
        if (prefix >= 0) base64 = base64.substring(prefix + 7);
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(base64); }
        catch (IllegalArgumentException e) { throw ApiException.invalido("Arquivo de imagem inválido."); }
        if (bytes.length == 0 || bytes.length > MAX_IMAGEM) throw ApiException.invalido("A imagem deve ter até 4 MB.");
        boolean assinaturaJpeg = bytes.length > 3 && (bytes[0] & 255) == 0xFF && (bytes[1] & 255) == 0xD8 && (bytes[2] & 255) == 0xFF;
        boolean assinaturaPng = bytes.length > 8 && (bytes[0] & 255) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
        if ((!mime.equals("image/jpeg") || !assinaturaJpeg) && (!mime.equals("image/png") || !assinaturaPng)) throw ApiException.invalido("O conteúdo não corresponde a uma imagem JPEG/PNG válida.");

        BufferedImage original;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) throw ApiException.invalido("Não foi possível interpretar a imagem.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w < 1 || h < 1 || w > MAX_DIMENSAO || h > MAX_DIMENSAO || (long) w * h > MAX_PIXELS)
                    throw ApiException.invalido("A imagem excede as dimensões permitidas (máximo 5.000 px e 16 megapixels).");
                original = reader.read(0);
            } finally { reader.dispose(); }
        } catch (ApiException e) { throw e; }
        catch (Exception e) { throw ApiException.invalido("Imagem inválida ou não suportada."); }
        if (original == null) throw ApiException.invalido("Imagem inválida.");

        BufferedImage limpa = new BufferedImage(original.getWidth(), original.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = limpa.createGraphics();
        g.drawImage(original, 0, 0, null); g.dispose(); original.flush();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(limpa, "jpg", out); limpa.flush();
        byte[] higienizada = out.toByteArray();
        if (higienizada.length > MAX_IMAGEM) throw ApiException.invalido("A imagem reprocessada excedeu 4 MB.");

        Path pasta = Paths.get(Config.texto("web.pasta", "public")).toAbsolutePath().normalize().resolve("uploads/chat");
        Files.createDirectories(pasta);
        String nomeArquivo = UUID.randomUUID() + ".jpg";
        Path destino = pasta.resolve(nomeArquivo).normalize();
        if (!destino.startsWith(pasta)) throw ApiException.proibido("Caminho de arquivo inválido.");
        Files.write(destino, higienizada);
        String caminhoPublico = "/uploads/chat/" + nomeArquivo;
        try {
            return Bd.transacao(c -> {
                exigirParticipante(c, u, chatId);
                String cifrado = Bd.um(c, "SELECT historico FROM chat WHERE idChat = ? FOR UPDATE", rs -> rs.getString(1), chatId);
                String autor = nomeAutor(c, u);
                long anexoId = Bd.inserir(c, "INSERT INTO chat_anexo (fk_chat, remetenteTipo, remetenteId, nomeOriginal, caminho, mime, tamanho) VALUES (?, ?, ?, ?, ?, 'image/jpeg', ?)",
                        chatId, u.tipo().name(), u.id(), nomeFinal, caminhoPublico, higienizada.length);
                HistoricoChat.Entrada nova = new HistoricoChat.Entrada(agora().format(FORMATO), u.tipo().name(), u.id(), autor, "\u0001ANEXO:" + anexoId);
                String novoCifrado = CifraChat.cifrar(HistoricoChat.acrescentar(decifrarHistorico(cifrado), nova));
                if (novoCifrado.getBytes(StandardCharsets.UTF_8).length > LIMITE_TEXT) throw ApiException.regra("O histórico deste chat atingiu o limite de armazenamento.");
                Bd.atualizar(c, "UPDATE chat SET historico = ? WHERE idChat = ?", novoCifrado, chatId);
                notificarOutros(c, u, chatId, autor);
                return Mapa.de("dataHora", nova.dataHora(), "tipo", nova.tipo(), "autorId", nova.autorId(), "autor", nova.autor(),
                        "texto", "Imagem compartilhada", "anexo", Mapa.de("id", anexoId, "nome", nomeFinal, "url", caminhoPublico, "mime", "image/jpeg", "tamanho", higienizada.length));
            });
        } catch (Exception e) {
            Files.deleteIfExists(destino);
            throw e;
        }
    }

    public static Map<String, Object> excluir(Usuario u, int chatId) throws Exception {
        return Bd.transacao(c -> {
            exigirParticipante(c, u, chatId);
            Bd.atualizar(c, "INSERT INTO chat_oculto (fk_chat, usuarioTipo, usuarioId) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE ocultadoEm = CURRENT_TIMESTAMP", chatId, u.tipo().name(), u.id());
            return Mapa.de("ok", true, "oculto", true);
        });
    }

    public static Map<String, Object> definirArquivos(Usuario u, int chatId, Object bruto) throws Exception {
        String ref = Validador.texto(bruto);
        if (ref.length() > 255) throw ApiException.invalido("A referência deve ter no máximo 255 caracteres.");
        return Bd.transacao(c -> {
            exigirParticipante(c, u, chatId);
            Bd.atualizar(c, "UPDATE chat SET arquivos = ? WHERE idChat = ?", ref.isEmpty() ? null : ref, chatId);
            return Mapa.de("arquivos", ref.isEmpty() ? null : ref);
        });
    }
}
