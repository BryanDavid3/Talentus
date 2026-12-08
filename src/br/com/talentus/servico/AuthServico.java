package br.com.talentus.servico;

import br.com.talentus.db.Bd;
import br.com.talentus.seguranca.Senhas;
import br.com.talentus.util.ApiException;
import br.com.talentus.util.Mapa;
import br.com.talentus.util.Validador;

import java.time.LocalDate;
import java.util.Map;

/** RF001, RF002 e RF003: cadastro de empresas e freelancers e autenticação. */
public final class AuthServico {

    private AuthServico() {}

    /** RN001 a RN007. */
    public static Map<String, Object> cadastrarEmpresa(Map<String, Object> d) throws Exception {
        String nome = Validador.nome(d.get("nome"), "O nome da empresa");
        String cnpj = Validador.cnpj(d.get("cnpj"));
        String email = Validador.email(d.get("email"));
        String senha = Validador.senha(d.get("senha"));
        return Bd.transacao(c -> {
            if (Bd.existe(c, "SELECT 1 FROM empresa WHERE cnpj = ?", cnpj))
                throw ApiException.conflito("Este CNPJ já está cadastrado.");
            if (Bd.existe(c, "SELECT 1 FROM empresa WHERE email = ?", email))
                throw ApiException.conflito("Este e-mail já está cadastrado como empresa.");
            int id = Bd.inserir(c, "INSERT INTO empresa (nome, cnpj, email, senha) VALUES (?, ?, ?, ?)",
                    nome, cnpj, email, Senhas.gerar(senha));
            return Mapa.de("id", id, "tipo", Tipo.EMPRESA);
        });
    }

    /** RN008 a RN015. */
    public static Map<String, Object> cadastrarFreelancer(Map<String, Object> d) throws Exception {
        String nome = Validador.nome(d.get("nome"), "O nome do freelancer");
        if (nome.trim().split("\\s+").length < 2) throw ApiException.invalido("Informe nome e sobrenome para criar seu perfil.");
        String cpf = Validador.cpf(d.get("cpf"));
        LocalDate nasc = Validador.data(d.get("dataNasc"), "A data de nascimento");
        if (nasc.isAfter(LocalDate.now())) throw ApiException.invalido("A data de nascimento não pode ser futura.");
        String email = Validador.email(d.get("email"));
        String senha = Validador.senha(d.get("senha"));
        return Bd.transacao(c -> {
            if (Bd.existe(c, "SELECT 1 FROM freelancer WHERE cpf = ?", cpf))
                throw ApiException.conflito("Este CPF já está cadastrado.");
            if (Bd.existe(c, "SELECT 1 FROM freelancer WHERE email = ?", email))
                throw ApiException.conflito("Este e-mail já está cadastrado como freelancer.");
            int id = Bd.inserir(c,
                    "INSERT INTO freelancer (nome, cpf, dataNasc, email, senha) VALUES (?, ?, ?, ?, ?)",
                    nome, cpf, nasc, email, Senhas.gerar(senha));
            return Mapa.de("id", id, "tipo", Tipo.FREELANCER);
        });
    }

    /** RN016 a RN018 e RN020: valida tipo + e-mail + senha; mensagem de erro sempre genérica. */
    public static Usuario autenticar(Object tipoBruto, Object emailBruto, Object senhaBruta) throws Exception {
        Tipo tipo = Tipo.de(tipoBruto);
        if (tipo == Tipo.ADMIN) return AdminServico.autenticar(String.valueOf(emailBruto == null ? "" : emailBruto), senhaBruta == null ? "" : String.valueOf(senhaBruta));
        String email = Validador.texto(emailBruto).toLowerCase();
        String senha = senhaBruta == null ? "" : String.valueOf(senhaBruta);
        String sql = tipo == Tipo.EMPRESA
                ? "SELECT idEmpresa AS id, senha FROM empresa WHERE email = ?"
                : "SELECT idFreelancer AS id, senha FROM freelancer WHERE email = ?";
        return Bd.executar(c -> {
            Object[] linha = Bd.um(c, sql, rs -> new Object[]{rs.getInt("id"), rs.getString("senha")}, email);
            boolean ok = Senhas.conferir(senha, linha == null ? null : (String) linha[1]);
            if (!ok || linha == null) throw ApiException.naoAutenticado("E-mail ou senha inválidos.");
            int id = (Integer) linha[0];
            StatusContaServico.exigirAtiva(c, tipo, id);
            return new Usuario(id, tipo);
        });
    }
}
