package br.com.talentus.http;

import br.com.talentus.util.ApiException;

import java.sql.SQLException;

/** Traduz erros do MySQL (restrições UNIQUE/CHECK/FK) em mensagens adequadas, como pedem as RNs. */
final class Erros {

    private Erros() {}

    static ApiException traduzir(SQLException e) {
        String m = String.valueOf(e.getMessage()).toLowerCase();
        int codigo = e.getErrorCode();
        if (codigo == 1062 || m.contains("duplicate entry")) {
            if (m.contains("uq_empresa_cnpj")) return ApiException.conflito("Este CNPJ já está cadastrado.");
            if (m.contains("uq_empresa_email") || m.contains("uq_freelancer_email")) return ApiException.conflito("Este e-mail já está cadastrado.");
            if (m.contains("uq_freelancer_cpf")) return ApiException.conflito("Este CPF já está cadastrado.");
            if (m.contains("uq_contratos_demanda")) return ApiException.conflito("Esta demanda já possui contrato.");
            if (m.contains("uq_cofre_demanda")) return ApiException.conflito("Esta demanda já possui um registro no Cofre.");
            if (m.contains("uq_chat_demanda")) return ApiException.conflito("Esta demanda já possui chat.");
            if (m.contains("uq_cria_demanda")) return ApiException.conflito("Esta demanda já possui uma empresa criadora.");
            if (m.contains("trabalha")) return ApiException.conflito("Este freelancer já está associado à demanda.");
            if (m.contains("uq_avalia")) return ApiException.conflito("Este freelancer já foi avaliado por sua empresa.");
            return ApiException.conflito("Registro duplicado.");
        }
        if (codigo == 3819 || m.contains("check constraint")) return ApiException.invalido("Valor fora do permitido pelas regras do banco.");
        if (codigo == 1451 || codigo == 1452) return ApiException.regra("Operação não permitida pelos relacionamentos do banco.");
        return null;
    }
}
