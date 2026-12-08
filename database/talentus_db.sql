-- =====================================================================
-- TALENTUS - Banco de dados (MySQL 8.x)
-- Schema Talentus: 15 tabelas base + 9 tabelas de suporte (31 tabelas no total).
-- Pode ser executado no MySQL Workbench (File > Open SQL Script > Executar tudo)
-- ou automaticamente pela aplicação (db.criarSchema=true).
-- É idempotente: usa CREATE ... IF NOT EXISTS.
-- =====================================================================

CREATE DATABASE IF NOT EXISTS talentus_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_0900_ai_ci;

USE talentus_db;

CREATE TABLE IF NOT EXISTS empresa (
idEmpresa INT NOT NULL AUTO_INCREMENT,
nome VARCHAR(255) NOT NULL,
cnpj VARCHAR(18) NOT NULL,
email VARCHAR(255) NOT NULL,
senha VARCHAR(255) NOT NULL COMMENT 'Digest unidirecional gerado pelo Jasypt StrongPasswordEncryptor',
PRIMARY KEY (idEmpresa),
CONSTRAINT uq_empresa_cnpj UNIQUE (cnpj),
CONSTRAINT uq_empresa_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS freelancer (
idFreelancer INT NOT NULL AUTO_INCREMENT,
nome VARCHAR(255) NOT NULL,
cpf VARCHAR(14) NOT NULL,
dataNasc DATE NOT NULL,
email VARCHAR(255) NOT NULL,
senha VARCHAR(255) NOT NULL COMMENT 'Digest unidirecional gerado pelo Jasypt StrongPasswordEncryptor',
PRIMARY KEY (idFreelancer),
CONSTRAINT uq_freelancer_cpf UNIQUE (cpf),
CONSTRAINT uq_freelancer_email UNIQUE (email)
) ENGINE=InnoDB;

-- Mídia pública dos perfis: arquivos ficam em public/uploads e o banco guarda o caminho.
CREATE TABLE IF NOT EXISTS perfil_freelancer (
    fk_freelancer INT NOT NULL,
    fotoPerfil VARCHAR(255) NULL,
    videoPitch VARCHAR(255) NULL,
    PRIMARY KEY (fk_freelancer),
    CONSTRAINT fk_perfil_freelancer FOREIGN KEY (fk_freelancer)
        REFERENCES freelancer (idFreelancer) ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS perfil_empresa (
    fk_empresa INT NOT NULL,
    fotoPerfil VARCHAR(255) NULL,
    PRIMARY KEY (fk_empresa),
    CONSTRAINT fk_perfil_empresa FOREIGN KEY (fk_empresa)
        REFERENCES empresa (idEmpresa) ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS demanda (
idDemanda INT NOT NULL AUTO_INCREMENT,
nome VARCHAR(255) NOT NULL,
dataInicio DATE NOT NULL,
dataFim DATE NOT NULL,
valor DECIMAL(10,2) NOT NULL,
fotoExemplo VARCHAR(500) NULL,
areaAtuacao VARCHAR(120) NULL,
modoSquad TINYINT(1) NOT NULL DEFAULT 0,
PRIMARY KEY (idDemanda),
CONSTRAINT chk_demanda_valor CHECK (valor > 0),
CONSTRAINT chk_demanda_periodo CHECK (dataFim >= dataInicio)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cria (
fk_empresa INT NOT NULL,
fk_demanda INT NOT NULL,
PRIMARY KEY (fk_empresa, fk_demanda),
-- Uma demanda deve possuir uma unica empresa criadora.
CONSTRAINT uq_cria_demanda UNIQUE (fk_demanda),
CONSTRAINT fk_cria_empresa FOREIGN KEY (fk_empresa)
REFERENCES empresa (idEmpresa)
ON UPDATE CASCADE ON DELETE RESTRICT,
CONSTRAINT fk_cria_demanda FOREIGN KEY (fk_demanda)
REFERENCES demanda (idDemanda)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS trabalha (
fk_freelancer INT NOT NULL,
fk_demanda INT NOT NULL,
PRIMARY KEY (fk_freelancer, fk_demanda),
CONSTRAINT fk_trabalha_freelancer FOREIGN KEY (fk_freelancer)
REFERENCES freelancer (idFreelancer)
ON UPDATE CASCADE ON DELETE RESTRICT,
CONSTRAINT fk_trabalha_demanda FOREIGN KEY (fk_demanda)
REFERENCES demanda (idDemanda)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

-- Candidaturas aguardam decisão explícita da empresa antes de criar a associação em trabalha.
CREATE TABLE IF NOT EXISTS candidatura (
    idCandidatura INT NOT NULL AUTO_INCREMENT,
    fk_freelancer INT NOT NULL,
    fk_demanda INT NOT NULL,
    mensagem VARCHAR(2000) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    criadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (idCandidatura),
    CONSTRAINT uq_candidatura_freelancer_demanda UNIQUE (fk_freelancer, fk_demanda),
    CONSTRAINT chk_candidatura_status CHECK (status IN ('PENDENTE', 'ACEITA', 'RECUSADA', 'CANCELADA')),
    CONSTRAINT fk_candidatura_freelancer FOREIGN KEY (fk_freelancer)
        REFERENCES freelancer (idFreelancer) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_candidatura_demanda FOREIGN KEY (fk_demanda)
        REFERENCES demanda (idDemanda) ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS contrata (
idContrata INT NOT NULL AUTO_INCREMENT,
fk_empresa INT NOT NULL,
fk_freelancer INT NOT NULL,
PRIMARY KEY (idContrata),
CONSTRAINT uq_contrata_empresa_freelancer UNIQUE (fk_empresa, fk_freelancer),
CONSTRAINT fk_contrata_empresa FOREIGN KEY (fk_empresa)
REFERENCES empresa (idEmpresa)
ON UPDATE CASCADE ON DELETE RESTRICT,
CONSTRAINT fk_contrata_freelancer FOREIGN KEY (fk_freelancer)
REFERENCES freelancer (idFreelancer)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS contratos (
idContrato INT NOT NULL AUTO_INCREMENT,
status VARCHAR(50) NOT NULL DEFAULT 'Aguardando Início',
fk_demanda INT NOT NULL,
PRIMARY KEY (idContrato),
-- Uma demanda pode ter no maximo um contrato nesta versao.
CONSTRAINT uq_contratos_demanda UNIQUE (fk_demanda),
CONSTRAINT chk_contratos_status CHECK (
status IN ('Aguardando Início', 'Em Andamento', 'Concluído', 'Cancelado')
),
CONSTRAINT fk_contratos_demanda FOREIGN KEY (fk_demanda)
REFERENCES demanda (idDemanda)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cofre (
idCofre INT NOT NULL AUTO_INCREMENT,
quantia DECIMAL(10,2) NOT NULL,
fk_demanda INT NOT NULL,
status VARCHAR(32) NOT NULL DEFAULT 'AGUARDANDO_DEPOSITO',
depositadaEm TIMESTAMP NULL,
liberadaEm TIMESTAMP NULL,
responsavelFreelancer INT NULL,
PRIMARY KEY (idCofre),
-- No maximo um registro demonstrativo por demanda.
CONSTRAINT uq_cofre_demanda UNIQUE (fk_demanda),
CONSTRAINT chk_cofre_quantia CHECK (quantia >= 0),
CONSTRAINT fk_cofre_demanda FOREIGN KEY (fk_demanda)
REFERENCES demanda (idDemanda)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat (
idChat INT NOT NULL AUTO_INCREMENT,
arquivos VARCHAR(255) NULL COMMENT 'Apenas referencia textual; nao armazena o arquivo',
historico TEXT NULL COMMENT 'Historico completo cifrado pelo Jasypt antes da gravacao',
fk_demanda INT NULL,
PRIMARY KEY (idChat),
-- Um chat simples por demanda nesta versao.
CONSTRAINT uq_chat_demanda UNIQUE (fk_demanda),
CONSTRAINT fk_chat_demanda FOREIGN KEY (fk_demanda)
REFERENCES demanda (idDemanda)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tem (
fk_freelancer INT NOT NULL,
fk_chat INT NOT NULL,
PRIMARY KEY (fk_freelancer, fk_chat),
CONSTRAINT fk_tem_freelancer FOREIGN KEY (fk_freelancer)
REFERENCES freelancer (idFreelancer)
ON UPDATE CASCADE ON DELETE RESTRICT,
CONSTRAINT fk_tem_chat FOREIGN KEY (fk_chat)
REFERENCES chat (idChat)
ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS retem (
fk_empresa INT NOT NULL,
fk_chat INT NOT NULL,
PRIMARY KEY (fk_empresa, fk_chat),
CONSTRAINT fk_retem_empresa FOREIGN KEY (fk_empresa)
REFERENCES empresa (idEmpresa)
ON UPDATE CASCADE ON DELETE RESTRICT,
-- Cada chat pertence a uma unica empresa responsavel.
CONSTRAINT uq_retem_chat UNIQUE (fk_chat),
CONSTRAINT fk_retem_chat FOREIGN KEY (fk_chat)
REFERENCES chat (idChat)
ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS avalia (
idAvalia INT NOT NULL AUTO_INCREMENT,
nota INT NOT NULL,
fk_empresa INT NOT NULL,
fk_freelancer INT NOT NULL,
PRIMARY KEY (idAvalia),
CONSTRAINT uq_avalia_empresa_freelancer UNIQUE (fk_empresa, fk_freelancer),
CONSTRAINT chk_avalia_nota CHECK (nota BETWEEN 1 AND 5),
CONSTRAINT fk_avalia_empresa FOREIGN KEY (fk_empresa)
REFERENCES empresa (idEmpresa)
ON UPDATE CASCADE ON DELETE RESTRICT,
CONSTRAINT fk_avalia_freelancer FOREIGN KEY (fk_freelancer)
REFERENCES freelancer (idFreelancer)
ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

-- =====================================================================
-- CAMADA SOCIAL, NOTIFICAÇÕES, MODERAÇÃO E ADMINISTRAÇÃO (v2)
-- As tabelas originais são preservadas. A alteração abaixo permite chats diretos.
-- =====================================================================

-- fk_demanda NULL identifica uma conversa direta; chats anteriores continuam com a demanda.
ALTER TABLE chat MODIFY COLUMN fk_demanda INT NULL;

CREATE TABLE IF NOT EXISTS administrador (
    idAdmin INT NOT NULL AUTO_INCREMENT,
    nome VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    senha VARCHAR(255) NOT NULL,
    criadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idAdmin),
    CONSTRAINT uq_administrador_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notificacao (
    idNotificacao BIGINT NOT NULL AUTO_INCREMENT,
    destinatarioTipo VARCHAR(20) NOT NULL,
    destinatarioId INT NOT NULL,
    titulo VARCHAR(160) NOT NULL,
    mensagem VARCHAR(500) NOT NULL,
    link VARCHAR(500) NULL,
    lida TINYINT(1) NOT NULL DEFAULT 0,
    criadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idNotificacao),
    INDEX idx_notificacao_destinatario (destinatarioTipo, destinatarioId, lida, criadaEm)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS empresa_detalhes (
    fk_empresa INT NOT NULL,
    bio VARCHAR(500) NULL,
    descricao TEXT NULL,
    setor VARCHAR(120) NULL,
    cidade VARCHAR(120) NULL,
    site VARCHAR(255) NULL,
    atualizadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (fk_empresa),
    CONSTRAINT fk_empresa_detalhes FOREIGN KEY (fk_empresa) REFERENCES empresa (idEmpresa)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS freelancer_detalhes (
    fk_freelancer INT NOT NULL,
    bio VARCHAR(500) NULL,
    habilidades TEXT NULL,
    portfolioUrl VARCHAR(255) NULL,
    cidade VARCHAR(120) NULL,
    disponibilidade VARCHAR(80) NULL,
    atualizadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (fk_freelancer),
    CONSTRAINT fk_freelancer_detalhes FOREIGN KEY (fk_freelancer) REFERENCES freelancer (idFreelancer)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat_direto (
    fk_chat INT NOT NULL,
    fk_empresa INT NOT NULL,
    fk_freelancer INT NOT NULL,
    criadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (fk_chat),
    CONSTRAINT uq_chat_direto_par UNIQUE (fk_empresa, fk_freelancer),
    CONSTRAINT fk_chat_direto_chat FOREIGN KEY (fk_chat) REFERENCES chat (idChat)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_chat_direto_empresa FOREIGN KEY (fk_empresa) REFERENCES empresa (idEmpresa)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_chat_direto_freelancer FOREIGN KEY (fk_freelancer) REFERENCES freelancer (idFreelancer)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat_oculto (
    fk_chat INT NOT NULL,
    usuarioTipo VARCHAR(20) NOT NULL,
    usuarioId INT NOT NULL,
    ocultadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (fk_chat, usuarioTipo, usuarioId),
    CONSTRAINT fk_chat_oculto_chat FOREIGN KEY (fk_chat) REFERENCES chat (idChat)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS denuncia (
    idDenuncia BIGINT NOT NULL AUTO_INCREMENT,
    denuncianteTipo VARCHAR(20) NOT NULL,
    denuncianteId INT NOT NULL,
    alvoTipo VARCHAR(20) NOT NULL,
    alvoId INT NOT NULL,
    categoria VARCHAR(80) NOT NULL,
    descricao VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ABERTA',
    adminResponsavel INT NULL,
    respostaAdmin VARCHAR(1000) NULL,
    criadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (idDenuncia),
    INDEX idx_denuncia_status (status, criadaEm),
    INDEX idx_denuncia_alvo (alvoTipo, alvoId),
    CONSTRAINT fk_denuncia_admin FOREIGN KEY (adminResponsavel) REFERENCES administrador (idAdmin)
        ON UPDATE CASCADE ON DELETE SET NULL
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS status_conta (
    usuarioTipo VARCHAR(20) NOT NULL,
    usuarioId INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVA',
    motivo VARCHAR(1000) NULL,
    atualizadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (usuarioTipo, usuarioId),
    CONSTRAINT chk_status_conta CHECK (status IN ('ATIVA', 'BANIDA'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat_anexo (
    idAnexo BIGINT NOT NULL AUTO_INCREMENT,
    fk_chat INT NOT NULL,
    remetenteTipo VARCHAR(20) NOT NULL,
    remetenteId INT NOT NULL,
    nomeOriginal VARCHAR(180) NOT NULL,
    caminho VARCHAR(500) NOT NULL,
    mime VARCHAR(40) NOT NULL,
    tamanho INT NOT NULL,
    criadoEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idAnexo),
    INDEX idx_chat_anexo_chat (fk_chat, criadoEm),
    CONSTRAINT fk_chat_anexo_chat FOREIGN KEY (fk_chat) REFERENCES chat (idChat)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;


-- Extensões funcionais: convites de chat, Modo Squad, áreas e contratações diretas.
CREATE TABLE IF NOT EXISTS assinatura_squad (
    fk_freelancer INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'INATIVA',
    pedidoEm TIMESTAMP NULL,
    inicio DATE NULL,
    fim DATE NULL,
    PRIMARY KEY (fk_freelancer),
    CONSTRAINT fk_squad_freelancer FOREIGN KEY (fk_freelancer) REFERENCES freelancer(idFreelancer) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chat_solicitacao (
    idSolicitacao BIGINT NOT NULL AUTO_INCREMENT,
    remetenteTipo VARCHAR(20) NOT NULL,
    remetenteId INT NOT NULL,
    destinatarioTipo VARCHAR(20) NOT NULL,
    destinatarioId INT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    fk_chat INT NULL,
    criadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY(idSolicitacao),
    INDEX idx_chat_solicitacao_destino(destinatarioTipo,destinatarioId,status),
    CONSTRAINT fk_chat_solicitacao_chat FOREIGN KEY (fk_chat) REFERENCES chat(idChat) ON DELETE SET NULL,
    CONSTRAINT chk_chat_solicitacao_status CHECK(status IN ('PENDENTE','ACEITA','RECUSADA','CANCELADA'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS contratacao_direta (
    idContratacao BIGINT NOT NULL AUTO_INCREMENT,
    fk_empresa INT NOT NULL,
    fk_freelancer INT NOT NULL,
    modalidade VARCHAR(10) NOT NULL,
    unidadePagamento VARCHAR(10) NOT NULL,
    valor DECIMAL(10,2) NOT NULL,
    horasSemanais DECIMAL(5,2) NOT NULL,
    diasSemana VARCHAR(120) NOT NULL,
    dataInicio DATE NOT NULL,
    dataFim DATE NULL,
    descricao TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    criadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY(idContratacao),
    CONSTRAINT fk_contratacao_empresa FOREIGN KEY(fk_empresa) REFERENCES empresa(idEmpresa),
    CONSTRAINT fk_contratacao_freelancer FOREIGN KEY(fk_freelancer) REFERENCES freelancer(idFreelancer),
    CONSTRAINT chk_contratacao_modalidade CHECK(modalidade IN ('CLT','PJ')),
    CONSTRAINT chk_contratacao_unidade CHECK(unidadePagamento IN ('HORA','MES')),
    CONSTRAINT chk_contratacao_status CHECK(status IN ('PENDENTE','ACEITO','RECUSADO','CANCELADO'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS area_atuacao (
    idArea INT NOT NULL AUTO_INCREMENT,
    nome VARCHAR(120) NOT NULL,
    PRIMARY KEY(idArea),
    UNIQUE KEY uq_area_nome(nome)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS empresa_area (
    fk_empresa INT NOT NULL, fk_area INT NOT NULL, PRIMARY KEY(fk_empresa,fk_area),
    FOREIGN KEY(fk_empresa) REFERENCES empresa(idEmpresa) ON DELETE CASCADE,
    FOREIGN KEY(fk_area) REFERENCES area_atuacao(idArea) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS freelancer_area (
    fk_freelancer INT NOT NULL, fk_area INT NOT NULL, PRIMARY KEY(fk_freelancer,fk_area),
    FOREIGN KEY(fk_freelancer) REFERENCES freelancer(idFreelancer) ON DELETE CASCADE,
    FOREIGN KEY(fk_area) REFERENCES area_atuacao(idArea) ON DELETE CASCADE
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS cofre_movimentacao (
    idMovimentacao BIGINT NOT NULL AUTO_INCREMENT,
    fk_cofre INT NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    quantia DECIMAL(10,2) NOT NULL,
    observacao VARCHAR(500) NULL,
    realizadaPor INT NULL,
    criadaEm TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY(idMovimentacao),
    FOREIGN KEY(fk_cofre) REFERENCES cofre(idCofre) ON DELETE CASCADE
) ENGINE=InnoDB;
