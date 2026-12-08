package br.com.talentus.util;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.regex.Pattern;

/** Validações e normalizações das regras de negócio (CPF, CNPJ, e-mail, senha, datas, valores). */
public final class Validador {

    private static final Pattern EMAIL =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9\\-]+(\\.[A-Za-z0-9\\-]+)*\\.[A-Za-z]{2,}$");
    private static final BigDecimal MAX_DECIMAL_10_2 = new BigDecimal("99999999.99");

    private Validador() {}

    // ------------------------------------------------------------------ texto

    public static String texto(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    /** RN002 / RN009 / RN028: não pode ser vazio nem só espaços. Cabe em VARCHAR(255). */
    public static String nome(Object v, String rotulo) {
        String t = texto(v);
        if (t.isEmpty()) throw ApiException.invalido(rotulo + " é obrigatório.");
        if (t.length() > 255) throw ApiException.invalido(rotulo + " deve ter no máximo 255 caracteres.");
        return t;
    }

    /** RN005 / RN012 / RN024: formato válido; gravado em minúsculas. */
    public static String email(Object v) {
        String t = texto(v).toLowerCase();
        if (t.isEmpty()) throw ApiException.invalido("O e-mail é obrigatório.");
        if (t.length() > 255 || !EMAIL.matcher(t).matches()) throw ApiException.invalido("E-mail com formato inválido.");
        return t;
    }

    /** RN006 / RN014 / RN025: mínimo de oito caracteres. */
    public static String senha(Object v) {
        String t = v == null ? "" : String.valueOf(v);
        if (t.length() < 8) throw ApiException.invalido("A senha deve ter no mínimo 8 caracteres.");
        if (t.length() > 128) throw ApiException.invalido("A senha deve ter no máximo 128 caracteres.");
        return t;
    }

    // ------------------------------------------------------------------ documentos

    public static String soDigitos(Object v) {
        return texto(v).replaceAll("\\D", "");
    }

    /** RN003: normaliza e valida os 14 dígitos do CNPJ (devolve só dígitos). */
    public static String cnpj(Object v) {
        String d = soDigitos(v);
        if (!cnpjValido(d)) throw ApiException.invalido("CNPJ inválido. Informe 14 dígitos verificáveis.");
        return d;
    }

    /** RN010: normaliza e valida os 11 dígitos do CPF (devolve só dígitos). */
    public static String cpf(Object v) {
        String d = soDigitos(v);
        if (!cpfValido(d)) throw ApiException.invalido("CPF inválido. Informe 11 dígitos verificáveis.");
        return d;
    }

    public static boolean cpfValido(String c) {
        if (c == null || c.length() != 11 || todosIguais(c)) return false;
        return digitoCpf(c, 9) == c.charAt(9) - '0' && digitoCpf(c, 10) == c.charAt(10) - '0';
    }

    private static int digitoCpf(String c, int n) {
        int soma = 0;
        for (int i = 0; i < n; i++) soma += (c.charAt(i) - '0') * (n + 1 - i);
        int r = (soma * 10) % 11;
        return r == 10 ? 0 : r;
    }

    public static boolean cnpjValido(String c) {
        if (c == null || c.length() != 14 || todosIguais(c)) return false;
        return digitoCnpj(c, 12) == c.charAt(12) - '0' && digitoCnpj(c, 13) == c.charAt(13) - '0';
    }

    private static int digitoCnpj(String c, int n) {
        int peso = n - 7;
        int soma = 0;
        for (int i = 0; i < n; i++) {
            soma += (c.charAt(i) - '0') * peso--;
            if (peso < 2) peso = 9;
        }
        int r = soma % 11;
        return r < 2 ? 0 : 11 - r;
    }

    private static boolean todosIguais(String s) {
        for (int i = 1; i < s.length(); i++) if (s.charAt(i) != s.charAt(0)) return false;
        return true;
    }

    /** Completa os dígitos verificadores (usado pelo seed para gerar CPFs fictícios válidos). */
    public static String completarCpf(String base9) {
        String c = base9;
        c += digitoCpf(c, 9);
        c += digitoCpf(c, 10);
        return c;
    }

    /** Completa os dígitos verificadores (usado pelo seed para gerar CNPJs fictícios válidos). */
    public static String completarCnpj(String base12) {
        String c = base12;
        c += digitoCnpj(c, 12);
        c += digitoCnpj(c, 13);
        return c;
    }

    // ------------------------------------------------------------------ datas e valores

    public static LocalDate data(Object v, String rotulo) {
        String t = texto(v);
        if (t.isEmpty()) throw ApiException.invalido(rotulo + " é obrigatória.");
        try {
            LocalDate d = LocalDate.parse(t);
            if (d.getYear() < 1900 || d.getYear() > 2999) throw ApiException.invalido(rotulo + " fora do intervalo permitido.");
            return d;
        } catch (DateTimeParseException e) {
            throw ApiException.invalido(rotulo + " inválida. Use o formato AAAA-MM-DD.");
        }
    }

    /** Valor monetário compatível com DECIMAL(10,2): no máximo 2 casas e até 99.999.999,99. */
    public static BigDecimal dinheiro(Object v, String rotulo) {
        BigDecimal b;
        if (v instanceof BigDecimal) {
            b = (BigDecimal) v;
        } else {
            String t = texto(v).replace("R$", "").replace(" ", "");
            if (t.isEmpty()) throw ApiException.invalido(rotulo + " é obrigatório.");
            if (t.contains(",")) t = t.replace(".", "").replace(',', '.');
            try {
                b = new BigDecimal(t);
            } catch (NumberFormatException e) {
                throw ApiException.invalido(rotulo + " inválido.");
            }
        }
        if (b.stripTrailingZeros().scale() > 2) throw ApiException.invalido(rotulo + " deve ter no máximo 2 casas decimais.");
        if (b.compareTo(MAX_DECIMAL_10_2) > 0) throw ApiException.invalido(rotulo + " excede o limite permitido (R$ 99.999.999,99).");
        return b.setScale(2, java.math.RoundingMode.UNNECESSARY);
    }
}
