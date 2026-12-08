'use strict';
/* Talentus - telas: mensagens, perfis, configurações, notificações, administração + roteador. */

// ------------------------------------------------------------------ denúncia
function abrirDenuncia(tipo, id, nome) {
  if (S.user.tipo === 'ADMIN') return;
  const cats = ['ASSÉDIO', 'FRAUDE', 'SPAM', 'CONTEÚDO INADEQUADO', 'FALSA IDENTIDADE', 'NÃO PAGAMENTO', 'OUTRO'];
  modal('Denunciar', `<form data-form="denuncia" data-t="${tipo}" data-id="${id}" class="flex flex-col gap-gutter-lg">
    <p class="font-body text-body-md ${TSV}">Você está denunciando <b>${esc(nome || 'esta conta')}</b>. A equipe Talentus vai analisar.</p>
    ${campo('Motivo', `<select name="categoria" class="${INP}">${cats.map((c) => `<option>${c}</option>`).join('')}</select>`)}
    ${campo('O que aconteceu?', area('descricao', '', { linhas: 5, max: 2000, ph: 'Descreva fatos, quando e onde (mín. 15 caracteres).' }), '15 a 2.000 caracteres')}
    <button class="${BTNERR} w-full h-12">Enviar denúncia</button></form>`);
}
ACTS.denunciar = (el) => abrirDenuncia(el.dataset.t, Number(el.dataset.id), el.dataset.n);
FORMS.denuncia = async (f, d) => {
  if ((d.descricao || '').trim().length < 15) throw new Error('Descreva com pelo menos 15 caracteres.');
  await api('POST', '/api/denuncias', { alvoTipo: f.dataset.t, alvoId: Number(f.dataset.id), categoria: d.categoria, descricao: d.descricao });
  fecharModal(); toast('Denúncia enviada. Obrigado por cuidar da comunidade.');
};

// ------------------------------------------------------------------ mensagens
const CH = { id: null, chats: [], sem: [], atual: null };
function bolha(m) {
  const meu = m.tipo === S.user.tipo && m.autorId === S.user.id;
  const corpo = m.anexo ? `<a href="${esc(m.anexo.url)}" target="_blank" rel="noopener noreferrer"><img src="${esc(m.anexo.url)}" alt="Imagem enviada por ${esc(m.autor)}" loading="lazy" class="rounded-lg max-w-[240px] max-h-[260px] object-cover"></a>` : `<span class="whitespace-pre-wrap break-words">${esc(m.texto)}</span>`;
  return `<div class="flex ${meu ? 'justify-end' : 'justify-start'}"><div class="max-w-[80%] flex flex-col ${meu ? 'items-end' : 'items-start'} gap-0.5">
    <div class="px-gutter-lg py-gutter-sm rounded-xl ${meu ? 'bg-brand-purple text-white rounded-br-sm' : 'bg-light-surface-container dark:bg-dark-surface-container-high rounded-bl-sm'} font-body text-body-md">${corpo}</div>
    <span class="font-body text-label-sm ${TSV} px-1">${meu ? '' : esc(primeiro(m.autor)) + ' · '}${horaMsg(m.dataHora)}</span></div></div>`;
}
function listaChats() {
  const itens = CH.chats.map((c) => { const u = c.ultimaMensagem, sel = c.id === CH.id;
    return `<a href="#/mensagens?chat=${c.id}" class="flex items-center gap-gutter-md p-gutter-md rounded-lg transition ${sel ? 'bg-light-primary-container/60 dark:bg-dark-primary-container/50' : 'hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high'}">
      ${avatar(c.demandaNome, '', 'w-12 h-12', 'text-label-lg')}
      <div class="min-w-0 flex-1"><div class="flex justify-between gap-gutter-sm"><p class="font-headline text-title-md truncate">${esc(c.demandaNome)}</p><span class="font-body text-label-sm ${TSV} shrink-0">${u ? quando(u.dataHora) : ''}</span></div>
        <p class="font-body text-body-sm ${TSV} truncate">${u ? esc(primeiro(u.autor)) + ': ' + esc(String(u.texto).replace(/\s+/g, ' ')) : c.tipoConversa === 'DIRETA' ? 'Conversa direta' : esc(c.empresa) + ' · sem mensagens'}</p></div></a>`; }).join('');
  const sem = CH.sem.length ? `<p class="px-gutter-md pt-gutter-md font-label text-label-sm uppercase tracking-wide ${TSV}">Demandas sem conversa</p>${CH.sem.map((d) => `<a href="#/mensagens?abrir=${d.id}" class="flex items-center gap-gutter-md p-gutter-md rounded-lg hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high">${avatar(d.nome, '', 'w-12 h-12', 'text-label-lg')}<div class="min-w-0 flex-1"><p class="font-headline text-title-md truncate">${esc(d.nome)}</p><p class="font-body text-body-sm ${TSV}">Toque para iniciar</p></div><span class="px-gutter-md py-1 rounded-full bg-success text-white font-label text-label-sm">Novo</span></a>`).join('')}` : '';
  return itens || sem ? itens + sem : vazio('chat_bubble', 'Sem conversas ainda', 'As conversas das suas demandas e mensagens diretas aparecem aqui.');
}
function painelChat(c) {
  const emp = S.user.tipo === 'EMPRESA';
  const sub = c.tipoConversa === 'DIRETA' ? 'Conversa direta' : c.empresa.nome + ' · ' + (c.freelancers.map((f) => primeiro(f.nome)).join(', ') || 'sem freelancers');
  return `<div class="flex flex-col h-[calc(100dvh-4rem)] lg:h-full min-h-0">
    <div class="px-gutter-lg py-gutter-sm flex items-center gap-gutter-md border-b ${ESC_CAB}">${avatar(c.demandaNome, '', 'w-10 h-10')}
      <div class="min-w-0 flex-1"><p class="font-headline text-title-md truncate">${esc(c.demandaNome)}</p><p class="font-body text-body-sm ${TSV} truncate">${esc(sub)}</p></div>
      ${c.demandaId && c.tipoConversa !== 'DIRETA' ? `<a href="#/demanda/${c.demandaId}" class="w-10 h-10 rounded-full inline-flex items-center justify-center text-[22px] ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high" aria-label="Ver demanda">${ic('work')}</a>` : ''}
      <button data-a="chat-denunciar" class="w-10 h-10 rounded-full inline-flex items-center justify-center text-[22px] ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high" aria-label="Denunciar">${ic('flag')}</button>
      <button data-a="chat-ocultar" class="w-10 h-10 rounded-full inline-flex items-center justify-center text-[22px] ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high" aria-label="Ocultar conversa">${ic('delete')}</button></div>
    <div id="msgs" class="flex-1 min-h-0 overflow-y-auto p-gutter-lg flex flex-col gap-gutter-sm">${c.mensagens.map(bolha).join('') || vazio('chat_bubble', 'Inicie a conversa', 'Envie a primeira mensagem.')}</div>
    <form data-form="msg" class="p-gutter-md flex items-center gap-gutter-sm border-t ${ESC_CAB} bg-light-background dark:bg-dark-background">
      <label class="w-11 h-11 rounded-full inline-flex items-center justify-center text-[24px] cursor-pointer ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high" aria-label="Enviar foto">${ic('image')}<input type="file" accept="image/jpeg,image/png" data-up="chat-img" class="sr-only"></label>
      <input name="texto" autocomplete="off" maxlength="2000" placeholder="Mensagem…" aria-label="Mensagem" class="flex-1 h-11 px-gutter-lg rounded-full bg-light-surface-container dark:bg-dark-surface-container-high text-body-md focus:outline-none focus:ring-2 focus:ring-brand-purple/60">
      <button aria-label="Enviar" class="w-11 h-11 rounded-full bg-brand-purple text-white inline-flex items-center justify-center text-[22px] active:scale-95">${ic('send')}</button></form></div>`;
}
P.mensagens = async (q) => {
  const emp = S.user.tipo === 'EMPRESA';
  let alvo = q.get('chat') ? Number(q.get('chat')) : null;
  if (q.get('abrir')) { const r = await api('POST', '/api/demandas/' + q.get('abrir') + '/chat'); history.replaceState(null, '', '#/mensagens?chat=' + r.id); alvo = r.id; }
  [CH.chats, CH.sem] = await Promise.all([api('GET', '/api/chats'), emp ? api('GET', '/api/demandas?minhas=1').then((l) => l.filter((d) => !d.temChat)) : Promise.resolve([])]);
  CH.id = alvo; CH.atual = alvo ? await api('GET', '/api/chats/' + alvo) : null;
  const lista = `<div class="${CH.atual ? 'hidden lg:flex' : 'flex'} flex-col gap-gutter-xs overflow-y-auto lg:p-gutter-sm min-h-0" id="chat-lista">${listaChats()}</div>`;
  const conv = CH.atual ? `<div class="${CARD} lg:overflow-hidden min-h-0 lg:h-full" id="chat-conv">${painelChat(CH.atual)}</div>`
    : `<div class="hidden lg:flex ${CARD} items-center justify-center">${vazio('chat_bubble', 'Suas mensagens', 'Escolha uma conversa à esquerda.')}</div>`;
  layoutPagina('Mensagens', `<div class="lg:grid lg:grid-cols-[340px_1fr] lg:gap-gutter-lg lg:h-[calc(100vh-8rem)] ${CH.atual ? '' : 'p-gutter-lg lg:p-0 pb-28 lg:pb-0'}">${lista}${conv}</div>`, CH.atual ? { voltar: 1, cheio: 1, semNav: 1, volta: '#/mensagens' } : { cheio: 1 });
  rolarChat();
};
function layoutPagina(t, c, o) { layout(t, c, o); }
const rolarChat = () => { const m = $('#msgs'); if (m) m.scrollTop = m.scrollHeight; };
async function atualizarChat(forcar) {
  if (!CH.id || !/^#\/mensagens/.test(location.hash)) return;
  try {
    const c = await api('GET', '/api/chats/' + CH.id);
    if (forcar || !CH.atual || c.mensagens.length !== CH.atual.mensagens.length) {
      CH.atual = c; const m = $('#msgs'); if (!m) return; const fim = m.scrollHeight - m.scrollTop - m.clientHeight < 80;
      m.innerHTML = c.mensagens.map(bolha).join('') || ''; if (fim || forcar) rolarChat();
      CH.chats = await api('GET', '/api/chats'); const l = $('#chat-lista'); if (l) l.innerHTML = listaChats();
    }
  } catch (e) { /* silencioso */ }
}
FORMS.msg = async (f, d) => {
  const t = (d.texto || '').trim(); if (!t) return;
  f.reset(); await api('POST', '/api/chats/' + CH.id + '/mensagens', { texto: t }); await atualizarChat(true);
};
ACTS['chat-ocultar'] = () => confirmar('Ocultar conversa?', 'Ela some da sua lista, mas continua existindo para a outra pessoa.', 'Ocultar', async () => { await api('DELETE', '/api/chats/' + CH.id); fecharModal(); toast('Conversa ocultada.'); go('#/mensagens'); }, true);
ACTS['chat-denunciar'] = () => {
  const c = CH.atual, op = [];
  if (S.user.tipo === 'FREELANCER' && c.empresa && c.empresa.id) op.push({ t: 'EMPRESA', id: c.empresa.id, n: c.empresa.nome });
  if (S.user.tipo === 'EMPRESA') (c.freelancers || []).forEach((f) => op.push({ t: 'FREELANCER', id: f.id, n: f.nome }));
  if (S.user.tipo === 'FREELANCER') (c.freelancers || []).filter((f) => f.id !== S.user.id).forEach((f) => op.push({ t: 'FREELANCER', id: f.id, n: f.nome }));
  if (!op.length) return toast('Não há ninguém para denunciar aqui.');
  if (op.length === 1) return abrirDenuncia(op[0].t, op[0].id, op[0].n);
  modal('Quem você quer denunciar?', op.map((x) => `<button data-a="denunciar" data-t="${x.t}" data-id="${x.id}" data-n="${esc(x.n)}" class="flex items-center gap-gutter-md p-gutter-sm rounded-lg hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high text-left">${avatar(x.n, '', 'w-10 h-10')}<span class="font-headline text-title-md">${esc(x.n)}</span></button>`).join(''));
};

// ------------------------------------------------------------------ perfis (próprio e público)
const PF = { aba: 'projetos' };
function estrelas(n, cls = 'text-[18px]') { return [1, 2, 3, 4, 5].map((i) => `<span class="${cls} ${i <= n ? GOLD : TSV}">${ic(i <= n ? 'star_f' : 'star')}</span>`).join(''); }
const stat = (n, r) => `<div class="text-center"><p class="font-display font-extrabold text-headline-md leading-none tabular-nums">${esc(n)}</p><p class="font-body text-body-sm ${TSV} mt-1">${esc(r)}</p></div>`;
const tabsPerfil = (itens) => `<div class="flex border-b ${ESC_CAB}">${itens.map(([k, t]) => `<button data-a="pf-aba" data-v="${k}" class="flex-1 h-12 font-label text-label-lg border-b-2 transition ${PF.aba === k ? 'border-brand-purple ' + PRI : 'border-transparent ' + TSV}">${t}</button>`).join('')}</div>`;

function cabecalhoPerfil({ nome, foto, video, id, tipo, linhas, bio, stats, botoes }) {
  return `<section class="${CARD} p-gutter-lg lg:p-gutter-xl flex flex-col gap-gutter-lg">
    <div class="flex items-center gap-gutter-lg lg:gap-gutter-xl">
      ${video ? `<button data-a="pitch" data-id="${id}" class="relative shrink-0" aria-label="Ver vídeo pitch">${avatarAnel(nome, foto, 'w-[84px] h-[84px] lg:w-[110px] lg:h-[110px]', true)}<span class="absolute bottom-1 right-1 w-8 h-8 rounded-full bg-brand-purple text-white border-2 border-light-surface dark:border-dark-surface flex items-center justify-center text-[18px]">${ic('play_arrow_f')}</span></button>` : avatarAnel(nome, foto, 'w-[84px] h-[84px] lg:w-[110px] lg:h-[110px]', false)}
      <div class="flex-1 min-w-0 flex flex-col gap-gutter-md"><div class="min-w-0"><h2 class="font-display font-extrabold text-headline-lg leading-tight truncate">${esc(nome)}</h2><p class="font-body text-body-md ${TSV} truncate">${linhas}</p></div>
        <div class="hidden sm:grid grid-cols-3 gap-gutter-lg max-w-sm">${stats}</div></div></div>
    <div class="sm:hidden grid grid-cols-3 gap-gutter-md py-gutter-sm border-y ${ESC_CAB}">${stats}</div>
    ${bio ? `<p class="font-body text-body-md whitespace-pre-wrap">${esc(bio)}</p>` : ''}
    <div class="flex gap-gutter-sm">${botoes}</div></section>`;
}

function htmlFreelancer(p, own) {
  const emp = S.user.tipo === 'EMPRESA', s = p.score;
  const botoes = own
    ? `<a href="#/editar-perfil" class="${BTN2} flex-1">Editar perfil</a><a href="#/config" aria-label="Configurações" class="${BTN2} !px-0 w-11">${ic('settings', 'text-[22px]')}</a>`
    : (emp ? `<button data-a="dm" data-id="${p.id}" data-t="FREELANCER" class="${BTN2} flex-1">${ic('chat_bubble', 'text-title-lg')}Mensagem</button><button data-a="contratar" class="${BTN} flex-1">${ic('bolt', 'text-title-lg')}Contratar</button>` : '')
    + (!own ? `<button data-a="denunciar" data-t="FREELANCER" data-id="${p.id}" data-n="${esc(p.nome)}" aria-label="Denunciar" class="${BTN2} !px-0 w-11 shrink-0">${ic('flag', 'text-[22px]')}</button>` : '');
  const cab = cabecalhoPerfil({ nome: p.nome, foto: p.fotoPerfil, video: p.videoPitch, id: p.id, tipo: 'FREELANCER',
    linhas: `Freelancer${p.cidade ? ' · ' + esc(p.cidade) : ' · Nova Lima'}${p.disponibilidade ? ' · ' + esc(p.disponibilidade) : ''}`, bio: p.bio,
    stats: stat(s.projetosConcluidos, 'projetos') + stat(score(s), 'Score NL') + stat(s.qtdAvaliacoes, 'avaliações'), botoes });
  const skills = p.habilidades ? `<div class="flex flex-wrap gap-gutter-sm">${p.habilidades.split(/[,;\n]/).map((x) => x.trim()).filter(Boolean).map((x) => `<span class="px-gutter-lg py-1.5 rounded-full bg-light-secondary-container dark:bg-dark-secondary-container text-light-on-secondary-container dark:text-dark-on-secondary-container font-label text-label-md">${esc(x)}</span>`).join('')}</div>` : '';
  const port = p.portfolioUrl ? `<a href="${esc(p.portfolioUrl)}" target="_blank" rel="noopener noreferrer" class="inline-flex items-center gap-gutter-sm font-label text-label-lg ${PRI}">${ic('link', 'text-title-lg')}Ver portfólio</a>` : '';
  const aval = emp ? `<div class="${CARD} p-gutter-lg flex flex-col gap-gutter-sm">${p.podeAvaliar
    ? `<p class="font-headline text-title-md">${p.minhaNota ? 'Sua avaliação' : 'Avalie o trabalho'}</p><div class="flex gap-1">${[1, 2, 3, 4, 5].map((n) => `<button data-a="avaliar" data-id="${p.id}" data-n="${n}" aria-label="${n} estrelas" class="text-[34px] ${n <= (p.minhaNota || 0) ? GOLD : TSV}">${ic(n <= (p.minhaNota || 0) ? 'star_f' : 'star')}</button>`).join('')}</div>`
    : `<p class="flex items-center gap-gutter-sm font-body text-body-md ${TSV}"><span class="text-[20px]">${ic('lock')}</span>Você poderá avaliar depois de concluir um contrato com este freelancer.</p>`}</div>` : '';
  const proj = p.projetos.length ? p.projetos.map((x) => `<a href="#/demanda/${x.id}" class="${CARD} p-gutter-md flex items-center gap-gutter-md hover:shadow-lg transition"><span class="w-11 h-11 rounded-full bg-success/15 text-success flex items-center justify-center text-[22px]">${ic('check')}</span><div class="min-w-0 flex-1"><p class="font-headline text-title-md truncate">${esc(x.nome)}</p><p class="font-body text-body-sm ${TSV}">${esc(x.empresa)}</p></div><span class="text-[22px] ${TSV}">${ic('chevron_right')}</span></a>`).join('')
    : vazio('work', 'Nenhum projeto concluído', 'Os projetos finalizados aparecem aqui.');
  const avs = p.avaliacoes.length ? p.avaliacoes.map((a) => `<div class="${CARD} p-gutter-md flex items-center gap-gutter-md">${avatar(a.empresa, '', 'w-11 h-11')}<div class="flex-1 min-w-0"><p class="font-headline text-title-md truncate">${esc(a.empresa)}</p><p class="font-body text-body-sm ${TSV}">Empresa</p></div><div class="flex">${estrelas(a.nota)}</div></div>`).join('')
    : vazio('star', 'Sem avaliações ainda', 'As notas das empresas aparecem aqui.');
  const areasView = p.areas && p.areas.length ? `<div class="flex flex-wrap gap-2">${p.areas.map(a=>`<span class="px-3 py-1.5 rounded-md bg-light-surface-container dark:bg-dark-surface-container-high text-body-sm">${esc(a)}</span>`).join('')}</div>` : '';
  return `<div class="flex flex-col gap-gutter-lg max-w-5xl w-full mx-auto">${cab}${areasView}${skills}${port}${aval}${tabsPerfil([['projetos', 'Projetos'], ['avaliacoes', 'Avaliações']])}<div class="flex flex-col gap-gutter-sm">${PF.aba === 'avaliacoes' ? avs : proj}</div></div>`;
}
function htmlEmpresa(p, own) {
  const botoes = own
    ? `<a href="#/editar-perfil" class="${BTN2} flex-1">Editar perfil</a><a href="#/config" aria-label="Configurações" class="${BTN2} !px-0 w-11">${ic('settings', 'text-[22px]')}</a>`
    : (S.user.tipo === 'FREELANCER' ? `<button data-a="dm" data-id="${p.id}" data-t="EMPRESA" class="${BTN} flex-1">${ic('talentus_message','text-title-lg')}Mensagem</button>` : '') + (p.site ? `<a href="${esc(p.site)}" target="_blank" rel="noopener noreferrer" class="${BTN2} flex-1">${ic('language', 'text-title-lg')}Site</a>` : '') + `<button data-a="denunciar" data-t="EMPRESA" data-id="${p.id}" data-n="${esc(p.nome)}" aria-label="Denunciar" class="${BTN2} !px-0 w-11 ml-auto">${ic('flag', 'text-[22px]')}</button>`;
  const ds = p.demandas || [];
  const cab = cabecalhoPerfil({ nome: p.nome, foto: p.fotoPerfil, id: p.id, tipo: 'EMPRESA', linhas: `Empresa${p.setor ? ' · ' + esc(p.setor) : ''}${p.cidade ? ' · ' + esc(p.cidade) : ''}`, bio: p.bio,
    stats: stat(Number(p.totalDemandas || ds.length), 'demandas') + stat(ds.filter((d) => !d.contrato).length, 'abertas') + stat(ds.filter((d) => d.contrato === 'Concluído').length, 'concluídas'), botoes });
  const sobre = `<div class="${CARD} p-gutter-lg"><p class="font-body text-body-md whitespace-pre-wrap ${p.descricao ? '' : TSV}">${esc(p.descricao || 'Ainda não há uma descrição detalhada.')}</p></div>`;
  const dem = ds.length ? `<div class="grid gap-gutter-md sm:grid-cols-2">${ds.map((d) => cardDemanda({ ...d, empresa: { id: p.id, nome: p.nome, fotoPerfil: p.fotoPerfil }, dias: Math.max(1, Math.round((new Date(d.dataFim) - new Date(d.dataInicio)) / 864e5)), qtdFreelancers: d.qtdFreelancers || 0, souResponsavel: false })).join('')}</div>` : vazio('work', 'Nenhuma demanda publicada', own ? 'Publique sua primeira demanda.' : 'Esta empresa ainda não publicou demandas.', own ? `<a href="#/nova" class="${BTN}">Nova demanda</a>` : '');
  if (!['demandas', 'sobre'].includes(PF.aba)) PF.aba = 'demandas';
  const areasView = p.areas && p.areas.length ? `<div class="flex flex-wrap gap-2">${p.areas.map(a=>`<span class="px-3 py-1.5 rounded-md bg-light-surface-container dark:bg-dark-surface-container-high text-body-sm">${esc(a)}</span>`).join('')}</div>` : '';
  return `<div class="flex flex-col gap-gutter-lg max-w-5xl w-full mx-auto">${cab}${areasView}${tabsPerfil([['demandas', 'Demandas'], ['sobre', 'Sobre']])}${PF.aba === 'sobre' ? sobre : dem}</div>`;
}
ACTS['pf-aba'] = (el) => { PF.aba = el.dataset.v; render(); };

P.freelancer = async (q, id) => { if (!PF.aba || !['projetos', 'avaliacoes'].includes(PF.aba)) PF.aba = 'projetos'; const p = await api('GET', '/api/freelancers/' + id); PERFIL = p; layout(p.nome, htmlFreelancer(p, S.user.tipo === 'FREELANCER' && S.user.id === p.id), { voltar: 1 }); };
P.empresa = async (q, id) => { if (!['demandas', 'sobre'].includes(PF.aba)) PF.aba = 'demandas'; const p = await api('GET', '/api/empresas/' + id); layout(p.nome, htmlEmpresa(p, S.user.tipo === 'EMPRESA' && S.user.id === p.id), { voltar: 1 }); };
let PERFIL = null;
P.perfil = async () => {
  const u = S.user;
  if (u.tipo === 'FREELANCER') { if (!['projetos', 'avaliacoes'].includes(PF.aba)) PF.aba = 'projetos'; const p = await api('GET', '/api/freelancers/' + u.id); PERFIL = p; layout('Perfil', htmlFreelancer(p, true)); }
  else { if (!['demandas', 'sobre'].includes(PF.aba)) PF.aba = 'demandas'; const p = await api('GET', '/api/empresas/' + u.id); layout('Perfil', htmlEmpresa(p, true)); }
};
ACTS.dm = async (el) => { try { const tipo=el.dataset.t || 'FREELANCER'; const r=await api('POST','/api/chats/direto',{destinatarioTipo:tipo,destinatarioId:Number(el.dataset.id)}); toast(r.mensagem || 'Convite enviado.'); if(r.chatId) go('#/mensagens'); } catch(e){falha(e);} };
ACTS.contratar = () => {
  if(!PERFIL) return;
  modal('Enviar proposta de contratação', `<form data-form="contratacao" data-id="${PERFIL.id}" class="flex flex-col gap-gutter-md">
    ${campo('Modalidade', '<select name="modalidade" class="'+INP+'"><option value="CLT">CLT</option><option value="PJ">PJ</option></select>')}
    ${campo('Forma de pagamento', '<select name="unidadePagamento" class="'+INP+'"><option value="HORA">Valor por hora</option><option value="MES">Valor mensal</option></select>')}
    ${campo('Valor (R$)', input('valor',{req:1,ph:'Ex.: 80,00',at:{inputmode:'decimal'}}))}
    <div class="grid grid-cols-2 gap-gutter-md">${campo('Horas semanais',input('horasSemanais',{req:1,valor:'40',at:{type:'number',min:'1',max:'60',step:'0.5'}}))}${campo('Dias de trabalho',input('diasSemana',{req:1,ph:'Seg a Sex'}))}</div>
    <div class="grid grid-cols-2 gap-gutter-md">${campo('Início',input('dataInicio',{req:1,at:{type:'date'}}))}${campo('Término (opcional)',input('dataFim',{at:{type:'date'}}))}</div>
    ${campo('Condições e responsabilidades',area('descricao','',{linhas:3,max:4000,ph:'Descreva atividades, entregas e condições.'}))}
    <p class="text-body-sm ${TSV}">A proposta será enviada ao freelancer, que poderá aceitar ou recusar. A formalização jurídica deve ser revisada antes de uso real.</p>
    <button class="${BTN} w-full h-12">Enviar proposta</button></form>`);
};
FORMS.contratacao=async(f,d)=>{await api('POST','/api/freelancers/'+f.dataset.id+'/contratacoes',d);fecharModal();toast('Proposta enviada ao freelancer.');};
ACTS.avaliar = async (el) => { try { const r = await api('PUT', '/api/freelancers/' + el.dataset.id + '/avaliacao', { nota: Number(el.dataset.n) }); toast(r.atualizada ? 'Avaliação atualizada!' : 'Avaliação registrada!'); render(); } catch (e) { falha(e); } };

// ------------------------------------------------------------------ editar perfil
P['editar-perfil'] = async () => {
  const [p, catalogoAreas] = await Promise.all([api('GET', '/api/perfil'),api('GET','/api/areas')]); const emp = p.tipo === 'EMPRESA';
  const t = (n, v, r, at = {}) => campo(r, input(n, { valor: v, at: { maxlength: 255, ...at } }));
  const ta = (n, v, r, l, m) => campo(r, area(n, v, { linhas: l, max: m }));
  layout('Editar perfil', `<div class="flex flex-col gap-gutter-lg">
    <section class="${CARD} p-gutter-lg flex flex-col items-center gap-gutter-md text-center">
      <div class="relative">${avatarAnel(p.nome, p.fotoPerfil, 'w-[104px] h-[104px]', false)}</div>
      <label class="font-label text-label-lg ${PRI} cursor-pointer">${p.fotoPerfil ? 'Alterar foto' : 'Adicionar foto'}<input type="file" accept="image/jpeg,image/png,image/webp" data-up="foto" class="sr-only"></label></section>
    ${emp ? '' : `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-md">${secao('Vídeo pitch', '', 'Até 60 s · MP4 ou WebM · 24 MB')}
      ${p.videoPitch ? `<video src="${esc(p.videoPitch)}" controls preload="metadata" class="w-full max-h-[340px] rounded-lg bg-black"></video>` : `<div class="flex items-center gap-gutter-md p-gutter-md rounded-lg bg-light-surface-container-low dark:bg-dark-surface-container ${TSV}"><span class="text-[28px]">${ic('videocam')}</span><p class="font-body text-body-md">Um vídeo curto se apresentando aumenta muito suas chances.</p></div>`}
      <label class="${BTN2} self-start cursor-pointer">${ic('videocam', 'text-title-lg')}${p.videoPitch ? 'Trocar vídeo' : 'Adicionar vídeo'}<input type="file" accept="video/mp4,video/webm" data-up="video" class="sr-only"></label></section>`}
    <form data-form="perfil" class="${CARD} p-gutter-lg lg:p-gutter-xl flex flex-col gap-gutter-lg">
      ${t('nome', p.nome, emp ? 'Nome da empresa' : 'Nome completo', { required: 1 })}
      ${emp ? '' : campo('Data de nascimento', input('dataNasc', { valor: p.dataNasc, at: { type: 'date' } }))}
      ${t('email', p.email, 'E-mail', { type: 'email', required: 1 })}
      ${ta('bio', p.bio, 'Bio', 3, 500)}
      ${emp ? ta('descricao', p.descricao, 'Sobre a empresa', 5, 5000) + t('setor', p.setor, 'Setor', { maxlength: 120 }) + t('site', p.site, 'Site', { type: 'url', placeholder: 'https://' })
        : ta('habilidades', p.habilidades, 'Habilidades (separe por vírgula)', 3, 2000) + t('portfolioUrl', p.portfolioUrl, 'Portfólio', { type: 'url', placeholder: 'https://' }) + t('disponibilidade', p.disponibilidade, 'Disponibilidade', { maxlength: 80 })}
      ${campo('Áreas de atuação', `<div class="grid grid-cols-1 sm:grid-cols-2 gap-2 max-h-64 overflow-y-auto pr-2">${catalogoAreas.map(a=>`<label class="flex items-center gap-2 p-2 rounded-md hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high"><input type="checkbox" name="areas" value="${esc(a.nome)}" ${(p.areas||[]).includes(a.nome)?'checked':''}><span class="text-body-sm">${esc(a.nome)}</span></label>`).join('')}</div>`, 'Selecione todas as áreas em que você ou sua empresa atuam.')}${t('cidade', p.cidade, 'Cidade', { maxlength: 120 })}
      <p class="font-body text-body-sm ${TSV}">${emp ? 'CNPJ' : 'CPF'}: ${esc(fmtDoc(emp ? p.cnpj : p.cpf))} (não editável)</p>
      <button class="${BTN} h-12">Salvar</button></form></div>`, { voltar: 1, estreito: 1 });
};
FORMS.perfil = async (f, d) => { await api('PUT', '/api/perfil', d); await api('PUT','/api/areas/perfil',{areas:d.areas||[]}); try { S.user = await api('GET', '/api/auth/sessao'); } catch (e) { /* */ } toast('Perfil atualizado!'); go('#/perfil'); };
async function subir(tipo, arq) {
  try {
    toast(tipo === 'foto' ? 'Enviando foto…' : 'Enviando vídeo…');
    await enviarMidia(tipo, arq);
    try { S.user = await api('GET', '/api/auth/sessao'); } catch (e) { /* */ }
    toast(tipo === 'foto' ? 'Foto atualizada!' : 'Vídeo pitch atualizado!'); render();
  } catch (e) { falha(e); }
}
async function enviarImagemChat(arq) {
  if (!/^image\/(jpeg|png)$/.test(arq.type)) return toast('O chat aceita só fotos JPEG ou PNG.', true);
  if (arq.size > 5 * 1048576) return toast('A foto deve ter no máximo 5 MB.', true);
  try { const base64 = await lerArquivo(arq); await api('POST', '/api/chats/' + CH.id + '/imagens', { nome: arq.name, mime: arq.type, base64 }); await atualizarChat(true); } catch (e) { falha(e); }
}

// ------------------------------------------------------------------ configurações
const rowCfg = (href, icone, titulo, sub = '', extra = '') => `<a href="${href}" class="flex items-center gap-gutter-md px-gutter-lg h-16 hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high transition"><span class="w-10 h-10 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high flex items-center justify-center text-[22px] ${PRI}">${ic(icone)}</span><span class="flex-1 min-w-0"><span class="block font-headline text-title-md">${titulo}</span>${sub ? `<span class="block font-body text-body-sm ${TSV} truncate">${sub}</span>` : ''}</span>${extra}<span class="text-[22px] ${TSV}">${ic('chevron_right')}</span></a>`;
const grupo = (t, linhas) => `<section class="flex flex-col gap-gutter-sm"><h3 class="px-gutter-sm font-label text-label-sm uppercase tracking-wide ${TSV}">${t}</h3><div class="${CARD} overflow-hidden divide-y divide-light-outline-variant/60 dark:divide-dark-outline-variant/60">${linhas}</div></section>`;
const NOME_TEMA = { light: 'Claro', dark: 'Escuro', auto: 'Automático' };
P.config = async (q, sub) => {
  const u = S.user, adm = u.tipo === 'ADMIN';
  if (sub === 'squad' && !adm && u.tipo==='FREELANCER') {
    const st=await api('GET','/api/squad');
    return layout('Modo Squad', `<div class="max-w-2xl flex flex-col gap-gutter-lg"><section class="${CARD} p-gutter-xl flex flex-col gap-gutter-md"><div class="w-12 h-12 rounded-lg bg-light-primary-container dark:bg-dark-primary-container flex items-center justify-center ${PRI}">${ic('talentus_squad','text-[26px]')}</div><h2 class="font-headline text-headline-md">Trabalhe em equipes maiores</h2><p class="font-body text-body-md ${TSV}">O Modo Squad permite se candidatar a demandas que aceitam vários freelancers. A assinatura precisa estar ativa para enviar uma candidatura Squad.</p><p class="font-label text-label-lg">Status: ${esc(st.status)}</p>${st.status==='ATIVA'?`<p class="font-body text-body-sm ${TSV}">Vigência: ${esc(st.inicio||'')} até ${esc(st.fim||'')}</p>`:st.status==='PENDENTE'?`<p class="font-body text-body-sm ${TSV}">Sua solicitação está aguardando confirmação administrativa.</p>`:`<button data-a="squad-solicitar" class="${BTN} h-12 self-start">Solicitar assinatura</button>`}</section><p class="font-body text-body-sm ${TSV}">A cobrança ainda não está integrada a um provedor de pagamento. A ativação é feita pelo administrador após verificar o pagamento fora do sistema.</p></div>`,{voltar:1});
  }
  if (sub === 'aparencia') {
    const t = temaPref(), op = [['light', 'light_mode', 'Claro', 'Fundo branco, ideal para o dia'], ['dark', 'dark_mode', 'Escuro', 'Descansa a vista à noite'], ['auto', 'brightness_auto', 'Automático', 'Acompanha o seu aparelho']];
    return layout('Aparência', `<div class="max-w-xl flex flex-col gap-gutter-sm">${op.map(([k, i, n, d]) => `<button data-a="tema" data-v="${k}" role="radio" aria-checked="${t === k}" class="${CARD} p-gutter-lg flex items-center gap-gutter-md text-left transition ${t === k ? '!border-brand-purple ring-2 ring-brand-purple/30' : ''}"><span class="w-11 h-11 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high flex items-center justify-center text-[24px] ${PRI}">${ic(i)}</span><span class="flex-1"><span class="block font-headline text-title-md">${n}</span><span class="block font-body text-body-sm ${TSV}">${d}</span></span><span class="w-6 h-6 rounded-full border-2 flex items-center justify-center ${t === k ? 'border-brand-purple bg-brand-purple text-white' : 'border-light-outline dark:border-dark-outline'}">${t === k ? ic('check', 'text-[16px]') : ''}</span></button>`).join('')}</div>`, { voltar: 1 });
  }
  if (sub === 'seguranca' && !adm) {
    return layout('Segurança', `<form data-form="senha" class="${CARD} p-gutter-lg lg:p-gutter-xl flex flex-col gap-gutter-lg max-w-xl"><p class="font-body text-body-md ${TSV}">Use pelo menos 8 caracteres. Você continua conectado neste aparelho.</p>
      ${campo('Senha atual', input('senhaAtual', { req: 1, at: { type: 'password', autocomplete: 'current-password' } }))}${campo('Nova senha', input('senhaNova', { req: 1, at: { type: 'password', minlength: 8, autocomplete: 'new-password' } }))}
      <button class="${BTN} h-12">Alterar senha</button></form>`, { voltar: 1 });
  }
  if (sub === 'sobre') {
    return layout('Sobre', `<div class="${CARD} p-gutter-xl flex flex-col items-center text-center gap-gutter-md max-w-xl">${logoHtml('w-20 h-20')}<h2 class="font-display font-extrabold text-headline-lg">Talentus</h2><p class="font-body text-body-md ${TSV}">Marketplace hyperlocal de talentos de Nova Lima, MG. Empresas e freelancers se encontram, conversam e fecham projetos em um só lugar.</p><p class="font-body text-body-sm ${TSV}">Versão 2.0 · © Bryan David Vieira Batista · 2026</p></div>`, { voltar: 1 });
  }
  layout('Configurações', `<div class="max-w-xl flex flex-col gap-gutter-lg">
    <a href="${adm ? '#/config' : '#/perfil'}" class="${CARD} p-gutter-lg flex items-center gap-gutter-md">${avatar(u.nome, u.fotoPerfil, 'w-14 h-14', 'text-title-md')}<div class="min-w-0"><p class="font-headline text-title-lg truncate">${esc(u.nome)}</p><p class="font-body text-body-sm ${TSV} truncate">${esc(u.email || '')}</p></div></a>
    ${grupo('Conta', (adm ? '' : rowCfg('#/editar-perfil', 'person', 'Editar perfil', 'Foto, bio, vídeo pitch e dados') + rowCfg('#/config/seguranca', 'lock', 'Segurança', 'Alterar senha')) + (adm ? '<p class="p-gutter-lg font-body text-body-md ' + TSV + '">Conta administrativa.</p>' : ''))}
    ${grupo('Preferências', rowCfg('#/config/aparencia', 'palette', 'Aparência', 'Tema ' + NOME_TEMA[temaPref()].toLowerCase()) + (!adm && u.tipo==='FREELANCER' ? rowCfg('#/config/squad','verified','Modo Squad','Assinatura para demandas em equipe') : ''))}
    ${adm ? '' : grupo('Atalhos', rowCfg('#/cofre', 'talentus_vault', 'Cofre Talentus', 'Valores reservados nas demandas') + rowCfg('#/notificacoes', 'notifications', 'Notificações'))}
    ${grupo('Mais', rowCfg('#/config/sobre', 'info', 'Sobre o Talentus'))}
    <button data-a="sair" class="${BTNERR} h-12 w-full">${ic('logout', 'text-title-lg')}Sair da conta</button></div>`, { voltar: !!sub });
};
ACTS.tema = (el) => { aplicarTema(el.dataset.v); render(); };
FORMS.senha = async (f, d) => {
  const p = await api('GET', '/api/perfil');
  await api('PUT', '/api/perfil', { nome: p.nome, email: p.email, dataNasc: p.dataNasc, senhaAtual: d.senhaAtual, senhaNova: d.senhaNova });
  f.reset(); toast('Senha alterada!'); go('#/config');
};

// ------------------------------------------------------------------ notificações
const ICON_NOT = (n) => { const t = ((n.titulo || '') + ' ' + (n.link || '')).toLowerCase(); return t.includes('candidatura') ? 'how_to_reg' : t.includes('mensagem') || t.includes('/chat') ? 'chat_bubble' : t.includes('admin') || t.includes('denún') ? 'shield' : 'notifications'; };
let NOTS = [];
P.notificacoes = async () => {
  const [r, solicitacoes, propostas] = await Promise.all([api('GET', '/api/notificacoes'),api('GET','/api/chat-solicitacoes'),api('GET','/api/contratacoes/pendentes')]); NOTS = r.itens || []; S.notif = Number(r.naoLidas || 0);
  const convites = solicitacoes.length ? `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-md"><h2 class="font-headline text-title-lg">Solicitações para conversar</h2>${solicitacoes.map(s=>`<div class="flex flex-wrap items-center gap-gutter-md"><div class="flex-1 min-w-0"><p class="font-headline text-title-md">${esc(s.remetenteNome)}</p><p class="font-body text-body-sm ${TSV}">Deseja iniciar uma conversa com você.</p></div><button data-a="chat-solicitacao" data-id="${s.id}" data-v="aceitar" class="${BTN}">Aceitar</button><button data-a="chat-solicitacao" data-id="${s.id}" data-v="recusar" class="${BTN2}">Recusar</button></div>`).join('')}</section>` : '';
  const contratosPendentes = propostas.length ? `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-md"><h2 class="font-headline text-title-lg">Propostas de contratação</h2>${propostas.map(p=>`<article class="p-gutter-md rounded-lg border ${BORD} flex flex-col gap-gutter-sm"><div class="flex justify-between gap-2"><strong>${esc(p.empresa)}</strong><span class="text-body-sm ${TSV}">${esc(p.modalidade)}</span></div><p class="text-body-sm">${money(p.valor)} ${p.unidadePagamento==='HORA'?'por hora':'por mês'} · ${esc(p.horasSemanais)}h/semana · ${esc(p.diasSemana)}</p><p class="text-body-sm ${TSV}">Início: ${dmy(p.dataInicio)}${p.descricao?' · '+esc(p.descricao):''}</p><div class="flex gap-2"><button data-a="contratacao-responder" data-id="${p.id}" data-v="aceitar" class="${BTN} flex-1">Aceitar</button><button data-a="contratacao-responder" data-id="${p.id}" data-v="recusar" class="${BTN2} flex-1">Recusar</button></div></article>`).join('')}</section>` : '';
  layout('Notificações', `<div class="max-w-3xl flex flex-col gap-gutter-md">${convites}${contratosPendentes}${NOTS.length ? NOTS.map((n) => `<button data-a="notif" data-id="${n.id}" class="${CARD} p-gutter-md flex items-start gap-gutter-md text-left transition hover:shadow-md ${n.lida ? '' : '!bg-light-primary-container/40 dark:!bg-dark-primary-container/30'}">
      <span class="w-11 h-11 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high flex items-center justify-center text-[22px] ${PRI} shrink-0">${ic(ICON_NOT(n))}</span>
      <span class="flex-1 min-w-0"><span class="block font-headline text-title-md">${esc(n.titulo)}</span><span class="block font-body text-body-md ${TSV}">${esc(n.mensagem)}</span><span class="block font-body text-label-sm ${TSV} mt-1">${quando(n.criadaEm)}</span></span>
      ${n.lida ? '' : '<span class="w-2.5 h-2.5 rounded-full bg-brand-magenta mt-2 shrink-0"></span>'}</button>`).join('') : vazio('notifications', 'Tudo em dia', 'Avisos sobre candidaturas, mensagens e contratos aparecem aqui.')}</div>`,
  { acao: S.notif ? `<button data-a="notif-todas" class="font-label text-label-md ${PRI} px-gutter-md h-10">Marcar todas</button>` : '' });
};
const DESTINO = { '/mural': '#/atividade', '/chat': '#/mensagens', '/admin': '#/admin', '/notificacoes': '#/notificacoes' };
ACTS['contratacao-responder']=async(el)=>{try{const r=await api('POST','/api/contratacoes/'+el.dataset.id+'/'+(el.dataset.v==='aceitar'?'aceitar':'recusar'),{});toast(r.status==='ACEITO'?'Proposta aceita.':'Proposta recusada.');render();}catch(e){falha(e);}};
ACTS['chat-solicitacao']=async(el)=>{try{const endpoint=el.dataset.v==='aceitar'?'aceitar':'recusar';const r=await api('POST','/api/chat-solicitacoes/'+el.dataset.id+'/'+endpoint,{});toast(r.status==='ACEITA'?'Conversa aceita.':'Convite recusado.');if(r.chatId)go('#/mensagens?chat='+r.chatId);else render();}catch(e){falha(e);}};
ACTS.notif = async (el) => {
  const n = NOTS.find((x) => x.id === Number(el.dataset.id));
  try { if (n && !n.lida) await api('POST', '/api/notificacoes/' + n.id + '/lida', {}); } catch (e) { return falha(e); }
  go(DESTINO[n && n.link] || '#/notificacoes');
};
ACTS['notif-todas'] = async () => { try { await api('POST', '/api/notificacoes/lidas', {}); toast('Tudo marcado como lido.'); render(); } catch (e) { falha(e); } };
let POLL = null;
async function atualizarSino() {
  try { const r = await api('GET', '/api/notificacoes'); const n = Number(r.naoLidas || 0); if (n !== S.notif) { S.notif = n; $$('[data-notif]').forEach((b) => { b.textContent = n > 99 ? '99+' : n > 9 && b.dataset.notif === 'curto' ? '9+' : n; b.classList.toggle('hidden', !n); }); } } catch (e) { /* */ }
}
function iniciarPolling() { pararPolling(); atualizarSino(); POLL = setInterval(() => { atualizarSino(); atualizarChat(); }, 15000); }
function pararPolling() { if (POLL) clearInterval(POLL); POLL = null; }

// ------------------------------------------------------------------ administração
const AD = { filtro: 'ABERTA', termo: '', status: 'TODAS' };
const cardDen = (r) => `<article class="${CARD} p-gutter-lg flex flex-col gap-gutter-md"><div class="flex justify-between gap-gutter-md"><div class="min-w-0"><p class="font-headline text-title-md">#${r.id} · ${esc(r.alvoNome || 'Conta indisponível')}</p><p class="font-body text-body-sm ${TSV}">${esc(r.alvoTipo)} · ${esc(r.categoria)} · por ${esc(r.denuncianteNome || r.denuncianteTipo)} · ${quando(r.criadaEm)}</p></div>${badge(r.status === 'RESOLVIDA' ? 'Concluído' : r.status === 'EM_ANALISE' ? 'Em Andamento' : r.status === 'ARQUIVADA' ? 'Cancelado' : 'Aguardando Início').replace(/>[^<]*</, '>' + esc(r.status.replace('_', ' ')) + '<')}</div>
  <p class="font-body text-body-md whitespace-pre-wrap">${esc(r.descricao)}</p>${r.respostaAdmin ? `<p class="font-body text-body-sm ${TSV}">Resposta: ${esc(r.respostaAdmin)}</p>` : ''}
  <div class="flex flex-wrap gap-gutter-sm">${!['RESOLVIDA', 'ARQUIVADA'].includes(r.status) ? `<button data-a="ad-analisar" data-id="${r.id}" class="${BTN} h-10">Analisar</button>` : ''}<button data-a="ad-ban" data-t="${r.alvoTipo}" data-id="${r.alvoId}" data-v="BANIR" class="${BTNERR} h-10">Banir conta</button><button data-a="ad-ban" data-t="${r.alvoTipo}" data-id="${r.alvoId}" data-v="DESBANIR" class="${BTN2} h-10">Desbanir</button></div></article>`;
P.admin = async (q, sub) => {
  if (S.user.tipo !== 'ADMIN') return go('#/');
  if (sub === 'denuncias') {
    const l = await api('GET', '/api/admin/denuncias?status=' + encodeURIComponent(AD.filtro));
    return layout('Denúncias', `<div class="flex flex-col gap-gutter-lg max-w-3xl"><div class="flex gap-gutter-sm overflow-x-auto sem-barra">${[['ABERTA', 'Abertas'], ['EM_ANALISE', 'Em análise'], ['RESOLVIDA', 'Resolvidas'], ['ARQUIVADA', 'Arquivadas']].map(([k, t]) => `<button data-a="ad-filtro" data-v="${k}" class="${CHIP} ${AD.filtro === k ? CHIP_ON : CHIP_OFF}">${t}</button>`).join('')}</div>
      ${l.length ? l.map(cardDen).join('') : vazio('shield', 'Nada por aqui', 'Nenhuma denúncia neste filtro.')}</div>`);
  }
  if (sub === 'squad') {
    const l=await api('GET','/api/admin/squad');
    return layout('Solicitações Squad', `<div class="max-w-3xl flex flex-col gap-gutter-md">${l.length?l.map(x=>`<article class="${CARD} p-gutter-lg flex flex-wrap items-center gap-gutter-md"><div class="flex-1 min-w-0"><p class="font-headline text-title-md">${esc(x.nome)}</p><p class="font-body text-body-sm ${TSV}">${esc(x.email)} · Pedido ${quando(x.pedidoEm)}</p></div><button data-a="squad-ativar" data-id="${x.id}" class="${BTN}">Confirmar pagamento e ativar</button></article>`).join(''):vazio('group','Sem solicitações pendentes','Novas solicitações de assinatura aparecerão aqui.')}</div>`);
  }
  if (sub === 'cofre') {
    const l=await api('GET','/api/admin/cofre');
    return layout('Cofre Talentus', `<div class="flex flex-col gap-gutter-md max-w-5xl"><p class="font-body text-body-md ${TSV}">Confira os comprovantes fora do sistema antes de confirmar um depósito. A aplicação não processa PIX ou transferências bancárias.</p>${l.length?l.map(c=>`<article class="${CARD} p-gutter-lg flex flex-col sm:flex-row sm:items-center gap-gutter-md"><div class="flex-1 min-w-0"><p class="font-headline text-title-md">${esc(c.demanda)}</p><p class="font-body text-body-sm ${TSV}">${esc(c.empresa)} · Demanda #${c.demandaId}</p><p class="font-body text-body-md mt-1">Reservado: <strong>${money(c.quantia)}</strong> · Status: ${esc(c.status)}</p></div>${c.status==='AGUARDANDO_DEPOSITO'||c.status==='CONCLUIDO_AGUARDANDO_DEPOSITO'?`<button data-a="cofre-admin-confirmar" data-id="${c.demandaId}" class="${BTN}">Confirmar depósito</button>`:''}</article>`).join(''):vazio('payments','Nenhum cofre encontrado','Os cofres criados pelas demandas aparecerão aqui.')}</div>`);
  }
  if (sub === 'contas') {
    const l = await api('GET', '/api/admin/contas?termo=' + encodeURIComponent(AD.termo) + '&status=' + AD.status);
    return layout('Contas', `<div class="flex flex-col gap-gutter-lg max-w-3xl"><form data-form="ad-busca"><label class="relative block"><span class="absolute left-4 top-1/2 -translate-y-1/2 text-title-lg ${TSV}">${ic('search')}</span><input name="termo" value="${esc(AD.termo)}" placeholder="Buscar por nome ou e-mail" class="w-full h-12 pl-11 pr-gutter-lg rounded-full bg-light-surface-container dark:bg-dark-surface-container-high text-body-md focus:outline-none focus:ring-2 focus:ring-brand-purple/60"></label></form>
      <div class="flex gap-gutter-sm">${[['TODAS', 'Todas'], ['ATIVA', 'Ativas'], ['BANIDA', 'Banidas']].map(([k, t]) => `<button data-a="ad-status" data-v="${k}" class="${CHIP} ${AD.status === k ? CHIP_ON : CHIP_OFF}">${t}</button>`).join('')}</div>
      ${l.length ? l.map((c) => `<div class="${CARD} p-gutter-md flex items-center gap-gutter-md">${avatar(c.nome, '', 'w-12 h-12')}<div class="min-w-0 flex-1"><p class="font-headline text-title-md truncate">${esc(c.nome)}</p><p class="font-body text-body-sm ${TSV} truncate">${esc(c.email)} · ${c.tipo === 'EMPRESA' ? 'Empresa' : 'Freelancer'}${c.status === 'BANIDA' ? ' · Banida' : ''}</p></div>
        ${c.status === 'BANIDA' ? `<button data-a="ad-ban" data-t="${c.tipo}" data-id="${c.id}" data-v="DESBANIR" class="${BTN2} h-10">Reativar</button>` : `<button data-a="ad-ban" data-t="${c.tipo}" data-id="${c.id}" data-v="BANIR" class="${BTNERR} h-10">Suspender</button>`}</div>`).join('') : vazio('group', 'Nenhuma conta', 'Ajuste a busca ou o filtro.')}</div>`);
  }
  const d = await api('GET', '/api/admin/dashboard'), ab = await api('GET', '/api/admin/denuncias?status=ABERTA');
  layout('Painel', `<div class="flex flex-col gap-gutter-xl"><div class="grid grid-cols-2 lg:grid-cols-3 gap-gutter-md">${[['Denúncias abertas', d.abertas, 'flag', '#/admin/denuncias'], ['Em análise', d.emAnalise, 'gavel', '#/admin/denuncias'], ['Resolvidas', d.resolvidas, 'check', '#/admin/denuncias'], ['Contas banidas', d.contasBanidas, 'block', '#/admin/contas'], ['Empresas', d.empresas, 'business', '#/admin/contas'], ['Freelancers', d.freelancers, 'group', '#/admin/contas']].map(([r, v, i, h]) => kpi(r, Number(v || 0).toLocaleString('pt-BR'), i, PRI, h)).join('')}</div>
    <section class="flex flex-col gap-gutter-md max-w-3xl">${secao('Para analisar', verTodos('#/admin/denuncias'))}${ab.length ? ab.slice(0, 3).map(cardDen).join('') : vazio('shield', 'Tudo tranquilo', 'Nenhuma denúncia aberta.')}</section></div>`);
};
ACTS['squad-solicitar']=async()=>{try{const r=await api('POST','/api/squad/solicitar',{});toast(r.mensagem);render();}catch(e){falha(e);}};
ACTS['squad-ativar']=async(el)=>{try{await api('POST','/api/admin/squad/'+el.dataset.id+'/ativar',{});toast('Assinatura ativada.');render();}catch(e){falha(e);}};
ACTS['cofre-admin-confirmar']=async(el)=>{confirmar('Confirmar depósito?', 'Confirme somente depois de verificar a entrada do valor fora do Talentus.', 'Confirmar depósito', async()=>{await api('POST','/api/admin/demandas/'+el.dataset.id+'/cofre/deposito',{});fecharModal();toast('Depósito confirmado no controle do Cofre.');render();});};
ACTS['ad-filtro'] = (el) => { AD.filtro = el.dataset.v; render(); };
ACTS['ad-status'] = (el) => { AD.status = el.dataset.v; render(); };
FORMS['ad-busca'] = (f, d) => { AD.termo = (d.termo || '').trim(); render(); };
ACTS['ad-analisar'] = (el) => modal('Analisar denúncia', `<form data-form="ad-analise" data-id="${el.dataset.id}" class="flex flex-col gap-gutter-lg">${campo('Resultado', `<select name="status" class="${INP}"><option value="EM_ANALISE">Manter em análise</option><option value="RESOLVIDA">Resolver</option><option value="ARQUIVADA">Arquivar</option></select>`)}${campo('Resposta ao denunciante (opcional)', area('respostaAdmin', '', { linhas: 4, max: 1000 }))}<button class="${BTN} h-12">Salvar análise</button></form>`);
FORMS['ad-analise'] = async (f, d) => { await api('POST', '/api/admin/denuncias/' + f.dataset.id + '/analisar', d); fecharModal(); toast('Análise registrada.'); render(); };
ACTS['ad-ban'] = (el) => { const des = el.dataset.v === 'DESBANIR';
  modal(des ? 'Reativar conta' : 'Banir conta', `<form data-form="ad-conta" data-t="${el.dataset.t}" data-id="${el.dataset.id}" data-v="${el.dataset.v}" class="flex flex-col gap-gutter-lg"><p class="font-body text-body-md ${TSV}">${des ? 'A conta volta a acessar o Talentus.' : 'A pessoa perde o acesso e as sessões ativas são encerradas.'}</p>
  ${campo(des ? 'Observação (opcional)' : 'Motivo (mín. 8 caracteres)', area('motivo', '', { linhas: 3, max: 1000 }))}<button class="${des ? BTN : BTNERR} h-12">${des ? 'Reativar' : 'Confirmar banimento'}</button></form>`); };
FORMS['ad-conta'] = async (f, d) => {
  if (f.dataset.v === 'BANIR' && (d.motivo || '').trim().length < 8) throw new Error('Informe um motivo com pelo menos 8 caracteres.');
  await api('POST', '/api/admin/contas/' + f.dataset.t + '/' + f.dataset.id + '/status', { acao: f.dataset.v, motivo: d.motivo || '' }); fecharModal(); toast(f.dataset.v === 'BANIR' ? 'Conta banida.' : 'Conta reativada.'); render();
};

// ------------------------------------------------------------------ roteador + eventos
ACTS['modal-fechar'] = fecharModal;
ACTS['modal-fora'] = (el, ev) => { if (ev.target === el) fecharModal(); };
const ROTAS = [
  [/^#\/?$/, 'home'], [/^#\/explorar$/, 'explorar'], [/^#\/atividade$/, 'atividade'], [/^#\/mensagens$/, 'mensagens'],
  [/^#\/demanda\/(\d+)\/editar$/, 'nova'], [/^#\/demanda\/(\d+)$/, 'demanda'], [/^#\/nova$/, 'nova'],
  [/^#\/freelancer\/(\d+)$/, 'freelancer'], [/^#\/empresa\/(\d+)$/, 'empresa'], [/^#\/perfil$/, 'perfil'], [/^#\/editar-perfil$/, 'editar-perfil'],
  [/^#\/config(?:\/(\w+))?$/, 'config'], [/^#\/notificacoes$/, 'notificacoes'], [/^#\/cofre$/, 'cofre'], [/^#\/admin(?:\/(\w+))?$/, 'admin'],
];
async function render() {
  const t = ++TOKEN;
  if (!S.carregada) { try { const s = await api('GET', '/api/auth/sessao'); S.user = s.autenticado ? s : null; } catch (e) { S.user = null; } S.carregada = true; if (S.user) iniciarPolling(); }
  if (t !== TOKEN) return;
  const [caminho, qs] = (location.hash || '#/').split('?'), q = new URLSearchParams(qs || '');
  fecharModal(); fecharStory();
  if (!S.user) { document.title = 'Entrar · Talentus'; if (location.hash !== '#/login') history.replaceState(null, '', '#/login'); return telaAcesso(); }
  if (caminho === '#/login') return go(S.user.tipo === 'ADMIN' ? '#/admin' : '#/');
  if (S.user.tipo === 'ADMIN' && !/^#\/(admin|config)/.test(caminho)) return go('#/admin');
  for (const [re, nome] of ROTAS) {
    const m = caminho.match(re); if (!m) continue;
    try { await P[nome](q, m[1]); if (t === TOKEN) document.title = (document.querySelector('h1') ? document.querySelector('h1').textContent + ' · ' : '') + 'Talentus'; }
    catch (e) { if (t !== TOKEN) return; if (e.status === 401) return; layout('Ops', vazio('info', 'Não foi possível abrir', e.message, `<a href="#/" class="${BTN}">Ir para o início</a>`), { voltar: 1 }); }
    return;
  }
  layout('Não encontrado', vazio('search', 'Página não encontrada', 'Esse endereço não existe.', `<a href="#/" class="${BTN}">Ir para o início</a>`));
}

document.addEventListener('click', (ev) => {
  const el = ev.target.closest('[data-a]'); if (!el) return;
  const fn = ACTS[el.dataset.a]; if (fn) { if (el.tagName === 'BUTTON') ev.preventDefault(); fn(el, ev); }
});
document.addEventListener('submit', async (ev) => {
  const f = ev.target.closest('[data-form]'); if (!f) return; ev.preventDefault();
  const fn = FORMS[f.dataset.form]; if (!fn) return;
  const fd = new FormData(f); const d = Object.fromEntries(fd.entries()); if(f.dataset.form==='perfil' || f.dataset.form==='acesso') d.areas=fd.getAll('areas'); const btn = f.querySelector('button:not([type=button])');
  if (btn) btn.disabled = true;
  try { await fn(f, d, ev); } catch (e) { const er = $('#form-erro'); if (er && f.contains(er)) { er.textContent = e.message; er.classList.remove('hidden'); } else falha(e); }
  finally { if (btn && btn.isConnected) btn.disabled = false; }
});
document.addEventListener('input', (ev) => {
  const t = ev.target;
  if (t.dataset && t.dataset.mask) {
    let v = t.value.replace(/\D/g, '');
    if (t.dataset.mask === 'cpf') v = v.slice(0, 11).replace(/(\d{3})(\d)/, '$1.$2').replace(/(\d{3})(\d)/, '$1.$2').replace(/(\d{3})(\d{1,2})$/, '$1-$2');
    else v = v.slice(0, 14).replace(/(\d{2})(\d)/, '$1.$2').replace(/(\d{3})(\d)/, '$1.$2').replace(/(\d{3})(\d)/, '$1/$2').replace(/(\d{4})(\d{1,2})$/, '$1-$2');
    t.value = v;
  }
  if (t.id === 'ex-q') { EX.q = t.value; exPintar(); }
});
document.addEventListener('change', (ev) => {
  const t = ev.target; if(t.dataset && t.dataset.filter==='home-area'){ HOME_AREA=t.value; render(); return; } if (!t.files) return; const arq = t.files[0]; if (!arq) return;
  if (t.dataset.prev) { const el = $('#' + t.dataset.prev); if (el) { el.innerHTML = `<img src="${URL.createObjectURL(arq)}" alt="" class="w-full h-full object-cover">`; } }
  if (t.dataset.nome) { const el = $('#' + t.dataset.nome); if (el) el.textContent = arq.name.length > 28 ? arq.name.slice(0, 25) + '…' : arq.name; }
  if (t.dataset.up === 'foto') subir('foto', arq); else if (t.dataset.up === 'video') subir('video', arq); else if (t.dataset.up === 'chat-img') { enviarImagemChat(arq); t.value = ''; }
});
document.addEventListener('keydown', (ev) => { if (ev.key === 'Escape') { fecharModal(); fecharStory(); } });
window.addEventListener('hashchange', render);
if (window.matchMedia) matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => { if (temaPref() === 'auto') aplicarTema('auto'); });
aplicarTema(temaPref());
render();
