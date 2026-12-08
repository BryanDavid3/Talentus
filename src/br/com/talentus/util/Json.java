package br.com.talentus.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Leitor/escritor JSON mínimo (sem dependências). Números lidos viram BigDecimal. */
public final class Json {

    private final String s;
    private int i;

    private Json(String s) {
        this.s = s;
    }

    // ------------------------------------------------------------------ leitura

    public static Object ler(String texto) {
        Json p = new Json(texto);
        p.espaco();
        Object v = p.valor(0);
        p.espaco();
        if (p.i != p.s.length()) throw p.erro("conteúdo inesperado após o JSON");
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> lerObjeto(String texto) {
        if (texto == null || texto.isBlank()) return new LinkedHashMap<>();
        Object o = ler(texto);
        if (!(o instanceof Map)) throw ApiException.invalido("O corpo da requisição deve ser um objeto JSON.");
        return (Map<String, Object>) o;
    }

    private ApiException erro(String m) {
        return ApiException.invalido("JSON inválido: " + m + " (posição " + i + ").");
    }

    private void espaco() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }

    private Object valor(int prof) {
        if (prof > 30) throw erro("aninhamento excessivo");
        if (i >= s.length()) throw erro("fim inesperado");
        char c = s.charAt(i);
        switch (c) {
            case '{': return objeto(prof);
            case '[': return lista(prof);
            case '"': return string();
            case 't': literal("true"); return Boolean.TRUE;
            case 'f': literal("false"); return Boolean.FALSE;
            case 'n': literal("null"); return null;
            default:
                if (c == '-' || (c >= '0' && c <= '9')) return numero();
                throw erro("caractere inesperado '" + c + "'");
        }
    }

    private void literal(String lit) {
        if (!s.startsWith(lit, i)) throw erro("valor inválido");
        i += lit.length();
    }

    private Map<String, Object> objeto(int prof) {
        Map<String, Object> m = new LinkedHashMap<>();
        i++;
        espaco();
        if (i < s.length() && s.charAt(i) == '}') { i++; return m; }
        while (true) {
            espaco();
            if (i >= s.length() || s.charAt(i) != '"') throw erro("chave esperada");
            String k = string();
            espaco();
            if (i >= s.length() || s.charAt(i) != ':') throw erro("':' esperado");
            i++;
            espaco();
            m.put(k, valor(prof + 1));
            espaco();
            if (i >= s.length()) throw erro("objeto não terminado");
            char c = s.charAt(i++);
            if (c == '}') return m;
            if (c != ',') throw erro("',' esperado");
        }
    }

    private List<Object> lista(int prof) {
        List<Object> l = new ArrayList<>();
        i++;
        espaco();
        if (i < s.length() && s.charAt(i) == ']') { i++; return l; }
        while (true) {
            espaco();
            l.add(valor(prof + 1));
            espaco();
            if (i >= s.length()) throw erro("lista não terminada");
            char c = s.charAt(i++);
            if (c == ']') return l;
            if (c != ',') throw erro("',' esperado");
        }
    }

    private String string() {
        StringBuilder sb = new StringBuilder();
        i++;
        while (true) {
            if (i >= s.length()) throw erro("texto não terminado");
            char c = s.charAt(i++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                if (i >= s.length()) throw erro("escape inválido");
                char e = s.charAt(i++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (i + 4 > s.length()) throw erro("escape \\u inválido");
                        try {
                            sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        } catch (NumberFormatException ex) {
                            throw erro("escape \\u inválido");
                        }
                        i += 4;
                        break;
                    default: throw erro("escape inválido");
                }
            } else {
                sb.append(c);
            }
        }
    }

    private BigDecimal numero() {
        int ini = i;
        if (s.charAt(i) == '-') i++;
        while (i < s.length() && "0123456789.eE+-".indexOf(s.charAt(i)) >= 0) i++;
        try {
            return new BigDecimal(s.substring(ini, i));
        } catch (NumberFormatException e) {
            throw erro("número inválido");
        }
    }

    // ------------------------------------------------------------------ escrita

    public static String escrever(Object o) {
        StringBuilder sb = new StringBuilder();
        escrever(sb, o);
        return sb.toString();
    }

    private static void escrever(StringBuilder sb, Object o) {
        if (o == null) {
            sb.append("null");
        } else if (o instanceof String) {
            texto(sb, (String) o);
        } else if (o instanceof Boolean) {
            sb.append(o);
        } else if (o instanceof BigDecimal) {
            sb.append(((BigDecimal) o).toPlainString());
        } else if (o instanceof Number) {
            sb.append(o);
        } else if (o instanceof LocalDate || o instanceof LocalDateTime || o instanceof Enum) {
            texto(sb, o.toString());
        } else if (o instanceof Map) {
            sb.append('{');
            boolean primeiro = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!primeiro) sb.append(',');
                primeiro = false;
                texto(sb, String.valueOf(e.getKey()));
                sb.append(':');
                escrever(sb, e.getValue());
            }
            sb.append('}');
        } else if (o instanceof Iterable) {
            sb.append('[');
            boolean primeiro = true;
            for (Object x : (Iterable<?>) o) {
                if (!primeiro) sb.append(',');
                primeiro = false;
                escrever(sb, x);
            }
            sb.append(']');
        } else {
            texto(sb, o.toString());
        }
    }

    private static void texto(StringBuilder sb, String t) {
        sb.append('"');
        for (int k = 0; k < t.length(); k++) {
            char c = t.charAt(k);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }
}
