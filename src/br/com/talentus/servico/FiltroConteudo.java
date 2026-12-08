package br.com.talentus.servico;

import br.com.talentus.util.ApiException;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Filtro determinístico inicial do chat. Não substitui moderação humana nem antivírus. */
public final class FiltroConteudo {
    private static final Set<String> BLOQUEADAS = Set.of(
            "caralho", "porra", "merda", "buceta", "cuzao", "cuzão", "fodase", "foda-se",
            "foder", "foda", "fodido", "arrombado", "arrombada", "vagabunda", "vagabundo",
            "piranha", "puta", "puto", "viado", "bicha", "retardado", "desgraçado", "desgracado",
            "nudes", "pornografia", "porno", "pornô", "pelada", "rola", "xoxota",
            "fuck", "shit", "bitch", "slut", "whore", "dick", "cock", "pussy", "nigger"
    );
    private static final Pattern TOKEN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)?");

    private FiltroConteudo() {}

    private static String normalizar(String valor) {
        String semAcento = Normalizer.normalize(valor == null ? "" : valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        return semAcento.replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a').replace('5', 's').replace('7', 't');
    }

    public static void validarMensagem(String texto) {
        String n = normalizar(texto);
        var m = TOKEN.matcher(n);
        while (m.find()) {
            String token = m.group();
            if (BLOQUEADAS.contains(token)) {
                throw ApiException.invalido("Esta mensagem foi bloqueada pelo filtro de convivência. Remova linguagem ofensiva ou conteúdo sexual e tente novamente.");
            }
        }
        if (n.matches("(?s).*\\b(vai tomar no cu|vai se foder|filho da puta|vai a merda|vai tomar no\s+cu)\\b.*")) {
            throw ApiException.invalido("Esta mensagem foi bloqueada pelo filtro de convivência. Mantenha a conversa respeitosa.");
        }
    }
}
