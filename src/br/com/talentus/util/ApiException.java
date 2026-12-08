package br.com.talentus.util;

/** Erro de negócio/validação que vira uma resposta HTTP com mensagem para o usuário. */
public class ApiException extends RuntimeException {

    private final int status;

    public ApiException(int status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public int status() {
        return status;
    }

    /** 400 - dado malformado ou inválido. */
    public static ApiException invalido(String m) { return new ApiException(400, m); }
    /** 401 - não autenticado. */
    public static ApiException naoAutenticado(String m) { return new ApiException(401, m); }
    /** 403 - sem permissão. */
    public static ApiException proibido(String m) { return new ApiException(403, m); }
    /** 404 - não encontrado. */
    public static ApiException naoEncontrado(String m) { return new ApiException(404, m); }
    /** 409 - conflito/duplicidade. */
    public static ApiException conflito(String m) { return new ApiException(409, m); }
    /** 422 - regra de negócio violada. */
    public static ApiException regra(String m) { return new ApiException(422, m); }
}
