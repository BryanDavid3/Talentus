package br.com.talentus.http;

/** Resposta com status explícito (por padrão os handlers devolvem 200 com o objeto retornado). */
public record Resp(int status, Object corpo) {

    public static Resp criado(Object corpo) {
        return new Resp(201, corpo);
    }
}
