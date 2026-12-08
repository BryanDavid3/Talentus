# Talentus — Marketplace de talentos

Esta edição usa a base `talentus3.zip` enviada para esta revisão. O layout e a navegação originais foram preservados; o acabamento visual foi refinado sem transformar a interface em outro produto. O frontend permanece em JavaScript/CSS sem framework, e o backend em Java + JDBC + MySQL (sem Maven ou Gradle).

## Requisitos

- JDK 17 ou superior (`java` e `javac` no PATH).
- Node.js 18 ou superior e npm.
- MySQL 8.x em execução.

## Instalação e execução

1. Abra `config/application.properties` e configure `db.host`, `db.port`, `db.name`, `db.user` e `db.password`. O padrão é `localhost:3306`, banco `talentus_db`, usuário `root` e senha `root`; troque a senha para a que está no seu MySQL Workbench.
2. Execute `npm start`. O projeto baixa o Connector/J, compila os arquivos Java, verifica/cria o esquema e executa o seed idempotente de demonstração (ativado por padrão).
3. Acesse `http://localhost:8080`.

`db.criarSchema=true` executa `database/talentus_db.sql` com `CREATE DATABASE/TABLE IF NOT EXISTS` e migra as colunas legadas necessárias. A base valida **31 tabelas**. Não apague o banco existente: o seed completa os dados de demonstração sem recriar as tabelas. Para desativar a carga automática, defina `db.seedDemo=false`; é possível executá-la manualmente com `npm run seed`.

Para usar o MySQL Workbench, também é possível abrir e executar o arquivo `database/talentus_db.sql` manualmente.

## Funcionalidades

- **Candidaturas:** freelancers enviam solicitações; a empresa criadora da demanda aceita ou recusa. A rota/botão de associação direta pela empresa foi removido. Demandas comuns aceitam um freelancer responsável.
- **Modo Squad:** demandas podem permitir vários freelancers (sem limite arbitrário definido no código). Cada participante precisa de assinatura Squad ativa. O freelancer solicita a assinatura e o administrador a ativa após conferir o pagamento fora do sistema.
- **Mensagens diretas:** empresas e freelancers podem enviar convite para conversar. A sala só é criada depois que o destinatário aceita; o destinatário também pode recusar.
- **Cofre Talentus:** a criação de demanda já cria um cofre com o valor total e status `AGUARDANDO_DEPOSITO`. O administrador confirma o depósito depois de verificar o pagamento externamente. Ao concluir uma demanda individual, o sistema registra a liberação para o freelancer. Para demandas Squad, o cofre fica `AGUARDANDO_DIVISAO` até existir divisão definida. Não há integração PIX/bancária nem transferência financeira real nesta edição.
- **Contratação direta:** empresas podem enviar proposta CLT ou PJ, com valor por hora ou mês, horas semanais, dias de trabalho e período. O freelancer aceita ou recusa. O registro é uma proposta/rascunho contratual, não substitui análise jurídica ou assinatura formal.
- **Busca e áreas:** busca de empresas pela barra superior, acesso a perfis empresariais e demandas ativas; catálogo de áreas de atuação para empresas e freelancers; seleção no cadastro e na edição; filtro de área na página inicial de freelancers.
- **Privacidade:** CPF do freelancer não aparece no perfil público; fica disponível apenas na própria área autenticada. Cadastro exige nome e sobrenome.
- **Demandas:** publicar exige foto de referência (JPG/PNG/WebP até 5 MB); o arquivo é salvo em `public/uploads/demandas/` e o caminho fica no MySQL.
- **Mídia:** fotos de perfis, logotipos, imagens de demandas e anexos de chat estão separados em `public/media/`. Vídeos pitch enviados pelos usuários ficam em `public/uploads/` e há diretório organizado `public/media/pitches/`.
- **Administração:** painel com acesso global ao Cofre, confirmação de depósitos e ativação de solicitações Squad, além de moderação e gestão de contas.

## Identidade visual e ícones

O frontend conserva a estrutura e a navegação desta base, com paleta azul-acinzentada/neutra, menos gradientes e efeitos, cards menos arredondados, largura fluida para desktop/tablet/celular e correções do tema escuro para superfícies, formulários, modais, chat e navegação. Não são usados emojis na interface: ícones são vetores SVG do conjunto do sistema e símbolos próprios Talentus em `public/talentus-icons.js`.

## Contas de demonstração

Senha padrão de todas: `senha1234`.

**Administrador:** `admin@talentus.exemplo`

**Empresas:**
- `contato@nexusfinance.exemplo`
- `contato@bloomagency.exemplo`
- `contato@techcorpbh.exemplo`

**Freelancers:**
- `mariana.costa@talentus.exemplo`
- `alex.rivera@talentus.exemplo`
- `ricardo.mendes@talentus.exemplo`
- `lucas.pinheiro@talentus.exemplo`
- `sofia.ferreira@talentus.exemplo`
- `bruno.torres@talentus.exemplo`
- `camila.porto@talentus.exemplo`
- `diego.monteiro@talentus.exemplo`
- `fernanda.lopes@talentus.exemplo`
- `gustavo.almeida@talentus.exemplo`
- `bianca.souza@talentus.exemplo`
- `thiago.santos@talentus.exemplo`

Todas são contas fictícias de teste. Os CPFs/CNPJs são documentos gerados para desenvolvimento, não identificam clientes reais; retratos, logotipos e imagens também são ilustrativos/gerados. Remova ou troque a massa antes de publicar.

## Organização do projeto

```text
config/application.properties
database/talentus_db.sql
public/index.html
public/core.js
public/pages1.js
public/pages2.js
public/icons.js
public/talentus-icons.js
public/app.css
public/media/profiles/freelancers/
public/media/profiles/companies/
public/media/demands/
public/media/pitches/
public/media/chat/
src/br/com/talentus/
lib/
```

## Comandos

| Comando | Descrição |
|---|---|
| `npm start` | Compila, prepara o banco, completa a massa de demonstração e inicia o servidor. |
| `npm run build` | Compila Java sem conexão com MySQL. |
| `npm test` | Testes unitários/estruturais sem MySQL. |
| `npm run test:db` | Testa JDBC e verifica as 31 tabelas (exige MySQL). |
| `npm run test:api` | Testes de API; exige servidor e banco em execução. |
| `npm run seed` | Executa novamente o seed idempotente. |
| `npm run admin:create` | Cria um administrador manualmente (útil com seed desativado). |

## Observações importantes

- O Cofre controla reserva, confirmação administrativa e estado de liberação no banco, mas não movimenta dinheiro real. Integração com banco/PIX e liquidação exigem provedor e credenciais próprias.
- A contratação direta armazena os termos e o aceite; documentos CLT/PJ precisam de revisão jurídica e assinatura formal fora do sistema.
- As mensagens diretas só criam chat após aceite. Os arquivos de mídia ficam em pastas públicas; em produção, configure armazenamento protegido, HTTPS e política de acesso.
- Configure `TALENTUS_JASYPT_CHAVE` (ou `jasypt.chave`) com segredo próprio e persistente antes de qualquer uso real. Não perca essa chave, pois ela protege o histórico do chat.
- `npm test` e `npm run build` não substituem testes de integração com MySQL. O fluxo real de banco deve ser validado na máquina onde o MySQL 8 está instalado.
