package br.com.talentus.servico;

import br.com.talentus.util.ApiException;

/** Tipo de conta (RN016). */
public enum Tipo {
    EMPRESA, FREELANCER, ADMIN;

    public static Tipo de(Object v) {
        String t = v == null ? "" : String.valueOf(v).trim().toUpperCase();
        for (Tipo x : values()) if (x.name().equals(t)) return x;
        throw ApiException.invalido("Tipo de conta inválido. Use Empresa, Freelancer ou Administrador.");
    }
}
