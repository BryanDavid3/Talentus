package br.com.talentus.servico;

import br.com.talentus.config.Config;
import br.com.talentus.db.Bd;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/** Armazena fotos e vídeos em arquivos locais; o MySQL guarda somente o caminho público. */
public final class MediaServico {
    private static final int MAX_FOTO = 5 * 1024 * 1024;
    private static final int MAX_VIDEO = 24 * 1024 * 1024;

    private MediaServico() {}

    public static Map<String, Object> salvar(Usuario u, String tipo, Map<String, Object> dados) throws Exception {
        if (u.admin()) throw ApiException.proibido("Administradores não possuem mídia de perfil público.");
        boolean foto = "foto".equals(tipo);
        if (!foto && !"video-pitch".equals(tipo)) throw ApiException.naoEncontrado("Tipo de mídia inválido.");
        if (!foto && !u.freelancer()) throw ApiException.proibido("Vídeo pitch está disponível somente para freelancers.");

        String mime = Validador.texto(dados.get("mime")).toLowerCase();
        String base64 = Validador.texto(dados.get("base64"));
        if (base64.startsWith("data:")) {
            int virgula = base64.indexOf(',');
            if (virgula < 0) throw ApiException.invalido("Arquivo enviado em formato inválido.");
            base64 = base64.substring(virgula + 1);
        }
        if (base64.isEmpty()) throw ApiException.invalido("Selecione um arquivo antes de enviar.");
        int limite = foto ? MAX_FOTO : MAX_VIDEO;
        if (base64.length() > (long) limite * 4 / 3 + 16) throw ApiException.invalido("O arquivo excede o limite de tamanho permitido.");

        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(base64); }
        catch (IllegalArgumentException e) { throw ApiException.invalido("O arquivo enviado não é um Base64 válido."); }
        if (bytes.length == 0 || bytes.length > limite) throw ApiException.invalido("O arquivo excede o limite de tamanho permitido.");

        String extensao;
        if (foto) {
            extensao = switch (mime) {
                case "image/jpeg", "image/jpg" -> "jpg";
                case "image/png" -> "png";
                case "image/webp" -> "webp";
                default -> throw ApiException.invalido("Use uma foto JPG, PNG ou WEBP.");
            };
            validarAssinaturaFoto(bytes, mime);
        } else {
            extensao = switch (mime) {
                case "video/mp4" -> "mp4";
                case "video/webm" -> "webm";
                default -> throw ApiException.invalido("Use um vídeo MP4 ou WEBM.");
            };
            validarAssinaturaVideo(bytes, mime);
        }

        String nome = (u.empresa() ? "empresa" : "freelancer") + "_" + u.id() + "_" + UUID.randomUUID() + "." + extensao;
        Path pasta = Path.of(Config.texto("web.pasta", "public"), "uploads").toAbsolutePath().normalize();
        Files.createDirectories(pasta);
        Path destino = pasta.resolve(nome).normalize();
        if (!destino.startsWith(pasta)) throw ApiException.proibido("Caminho de arquivo inválido.");
        Files.write(destino, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        String url = "/uploads/" + nome;

        try {
            String anterior = Bd.transacao(c -> {
                if (u.empresa()) {
                    String old = Bd.um(c, "SELECT fotoPerfil FROM perfil_empresa WHERE fk_empresa = ? FOR UPDATE", rs -> rs.getString(1), u.id());
                    Bd.atualizar(c, "INSERT INTO perfil_empresa (fk_empresa, fotoPerfil) VALUES (?, ?) " +
                            "ON DUPLICATE KEY UPDATE fotoPerfil = VALUES(fotoPerfil)", u.id(), url);
                    return old;
                }
                if (foto) {
                    String old = Bd.um(c, "SELECT fotoPerfil FROM perfil_freelancer WHERE fk_freelancer = ? FOR UPDATE", rs -> rs.getString(1), u.id());
                    Bd.atualizar(c, "INSERT INTO perfil_freelancer (fk_freelancer, fotoPerfil) VALUES (?, ?) " +
                            "ON DUPLICATE KEY UPDATE fotoPerfil = VALUES(fotoPerfil)", u.id(), url);
                    return old;
                }
                String old = Bd.um(c, "SELECT videoPitch FROM perfil_freelancer WHERE fk_freelancer = ? FOR UPDATE", rs -> rs.getString(1), u.id());
                Bd.atualizar(c, "INSERT INTO perfil_freelancer (fk_freelancer, videoPitch) VALUES (?, ?) " +
                        "ON DUPLICATE KEY UPDATE videoPitch = VALUES(videoPitch)", u.id(), url);
                return old;
            });
            apagarArquivoAntigo(anterior, pasta);
        } catch (Exception e) {
            Files.deleteIfExists(destino);
            throw e;
        }
        return Mapa.de("ok", true, "tipo", tipo, "url", url);
    }


    /** Guarda a imagem de referência de uma demanda antes da publicação. */
    public static Map<String,Object> salvarImagemDemanda(Usuario u, Map<String,Object> dados) throws Exception {
        u.exigirEmpresa("Somente empresas podem enviar imagens de demandas.");
        String mime=Validador.texto(dados.get("mime")).toLowerCase();
        String base64=Validador.texto(dados.get("base64"));
        if(base64.startsWith("data:")){int virgula=base64.indexOf(',');if(virgula<0)throw ApiException.invalido("Imagem inválida.");base64=base64.substring(virgula+1);}
        if(base64.length()>(long)MAX_FOTO*4/3+16)throw ApiException.invalido("A imagem excede 5 MB.");
        byte[] bytes; try{bytes=Base64.getDecoder().decode(base64);}catch(IllegalArgumentException e){throw ApiException.invalido("Imagem em formato inválido.");}
        if(bytes.length==0||bytes.length>MAX_FOTO)throw ApiException.invalido("A imagem excede 5 MB.");
        String ext=switch(mime){case "image/jpeg","image/jpg"->"jpg";case "image/png"->"png";case "image/webp"->"webp";default->throw ApiException.invalido("Use JPG, PNG ou WebP.");};
        validarAssinaturaFoto(bytes,mime);
        Path pasta=Path.of(Config.texto("web.pasta","public"),"uploads","demandas").toAbsolutePath().normalize();
        Files.createDirectories(pasta);
        String nome="demanda_empresa_"+u.id()+"_"+UUID.randomUUID()+"."+ext;
        Path destino=pasta.resolve(nome).normalize(); if(!destino.startsWith(pasta))throw ApiException.proibido("Caminho inválido.");
        Files.write(destino,bytes,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);
        return Mapa.de("ok",true,"url","/uploads/demandas/"+nome);
    }

    private static void validarAssinaturaFoto(byte[] b, String mime) {
        boolean ok = switch (mime) {
            case "image/jpeg", "image/jpg" -> b.length >= 3 && (b[0] & 255) == 0xFF && (b[1] & 255) == 0xD8 && (b[2] & 255) == 0xFF;
            case "image/png" -> b.length >= 8 && (b[0] & 255) == 0x89 && b[1] == 0x50 && b[2] == 0x4E && b[3] == 0x47;
            case "image/webp" -> b.length >= 12 && ascii(b, 0, 4).equals("RIFF") && ascii(b, 8, 4).equals("WEBP");
            default -> false;
        };
        if (!ok) throw ApiException.invalido("O conteúdo do arquivo não corresponde ao formato da foto.");
    }

    private static void validarAssinaturaVideo(byte[] b, String mime) {
        boolean ok = mime.equals("video/mp4")
                ? b.length >= 12 && ascii(b, 4, 4).equals("ftyp")
                : b.length >= 4 && (b[0] & 255) == 0x1A && (b[1] & 255) == 0x45 && (b[2] & 255) == 0xDF && (b[3] & 255) == 0xA3;
        if (!ok) throw ApiException.invalido("O conteúdo do arquivo não corresponde ao formato do vídeo.");
    }

    private static String ascii(byte[] b, int i, int n) { return new String(b, i, n, java.nio.charset.StandardCharsets.US_ASCII); }

    private static void apagarArquivoAntigo(String url, Path pasta) {
        if (url == null || !url.startsWith("/uploads/")) return;
        try {
            Path arquivo = pasta.resolve(url.substring("/uploads/".length())).normalize();
            if (arquivo.startsWith(pasta)) Files.deleteIfExists(arquivo);
        } catch (IOException ignorada) { }
    }
}
