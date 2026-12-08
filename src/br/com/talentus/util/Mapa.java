package br.com.talentus.util;

import java.util.LinkedHashMap;
import java.util.Map;

/** Atalho para montar objetos JSON mantendo a ordem e aceitando null. */
public final class Mapa {

    private Mapa() {}

    public static Map<String, Object> de(Object... paresChaveValor) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i + 1 < paresChaveValor.length; i += 2) {
            m.put(String.valueOf(paresChaveValor[i]), paresChaveValor[i + 1]);
        }
        return m;
    }
}
