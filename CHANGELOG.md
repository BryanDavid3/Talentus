# Changelog Talentus

## Base recebida `talentus3.zip` — revisão funcional e visual

### Funcionalidades e persistência
- Seed de demonstração idempotente executado por padrão ao iniciar o servidor; pode ser desativado com `db.seedDemo=false`.
- Cadastro inicial persistente de administrador, 3 empresas, 12 freelancers e 8 demandas com áreas e fotos.
- Área de atuação armazenada em catálogo e relações empresa/freelancer; seleção no cadastro/edição e filtro na Home.
- Removida a associação direta de freelancer por empresa; candidatura é criada pelo freelancer e aceita pela empresa.
- Demanda padrão aceita um freelancer; Modo Squad exige assinatura ativa e aceita equipe.
- Convite de chat direto com aceite/recusa antes de criar sala de conversa.
- Cofre criado automaticamente por demanda, histórico de reservas, confirmação administrativa de depósito e estado de liberação após conclusão.
- Propostas de contratação direta CLT/PJ por hora/mês com horas, dias e período, sujeitas a aceite/recusa do freelancer.
- Busca de empresas e acesso a perfis/demandas.
- CPF não incluído em perfil público; validação de nome e sobrenome.
- Foto de referência obrigatória na publicação de demanda.

### Frontend e mídia
- Preservada a estrutura visual/navigation desta base, com cores azul-acinzentadas e neutras, distribuição responsiva e tema escuro mais consistente.
- Removidos emojis da interface e incluídos símbolos SVG próprios Talentus.
- 12 retratos distintos de freelancers, 3 logotipos de empresas, 6 imagens de referência de demandas e 3 imagens para anexos de chat.
- Pastas separadas para retratos, empresas, demandas, vídeos pitch e imagens de chat.
