package br.com.talentus.servico;

import br.com.talentus.util.ApiException;

/** Identificação do usuário autenticado: id + tipo de conta (RN019). */
public record Usuario(int id, Tipo tipo) {

    public boolean empresa() {
        return tipo == Tipo.EMPRESA;
    }

    public boolean freelancer() {
        return tipo == Tipo.FREELANCER;
    }

    public boolean admin() { return tipo == Tipo.ADMIN; }

    public Usuario exigirAdmin(String mensagem) {
        if (!admin()) throw ApiException.proibido(mensagem);
        return this;
    }

    public Usuario exigirEmpresa(String mensagem) {
        if (!empresa()) throw ApiException.proibido(mensagem);
        return this;
    }

    public Usuario exigirFreelancer(String mensagem) {
        if (!freelancer()) throw ApiException.proibido(mensagem);
        return this;
    }
}
