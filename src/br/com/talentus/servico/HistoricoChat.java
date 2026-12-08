package br.com.talentus.servico;

import java.util.ArrayList;
import java.util.List;

/**
 * Formato do texto guardado (já cifrado) em chat.historico (RN063): uma linha por mensagem, com
 * data/hora, tipo de participante, id, nome e conteúdo, separados por TAB. Quebras de linha e TAB
 * dentro do conteúdo são escapados.
 */
public final class HistoricoChat {

    public record Entrada(String dataHora, String tipo, int autorId, String autor, String texto) {}

    private HistoricoChat() {}

    private static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\r", "").replace("\n", "\\n").replace("\t", "\\t");
    }

    private static String desesc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    /** Acrescenta uma entrada ao final, sem apagar o conteúdo anterior. */
    public static String acrescentar(String atual, Entrada e) {
        String linha = String.join("\t", e.dataHora(), e.tipo(), String.valueOf(e.autorId()), esc(e.autor()), esc(e.texto()));
        return (atual == null || atual.isEmpty()) ? linha : atual + "\n" + linha;
    }

    public static List<Entrada> ler(String historico) {
        List<Entrada> out = new ArrayList<>();
        if (historico == null || historico.isEmpty()) return out;
        for (String linha : historico.split("\n")) {
            String[] p = linha.split("\t", 5);
            if (p.length < 5) continue;
            try {
                out.add(new Entrada(p[0], p[1], Integer.parseInt(p[2]), desesc(p[3]), desesc(p[4])));
            } catch (NumberFormatException ignorada) {
                // linha corrompida: ignora
            }
        }
        return out;
    }
}
