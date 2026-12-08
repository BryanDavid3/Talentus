'use strict';
/* Talentus - telas: acesso, início, explorar, atividade, demandas. */

const P = {};          // rotas -> funções de tela
const FORMS = {};      // data-form -> manipuladores
const ACTS = {};       // data-a -> manipuladores
const AUTH = { tipo: 'FREELANCER', modo: 'login' };
let CATALOGO_AREAS = [];
const app = (h) => { $('#app').innerHTML = h; };
const layout = (t, c, o) => { app(layoutHtml(t, c, o)); window.scrollTo(0, 0); };
const ESC_CAB = 'border-light-outline-variant/70 dark:border-dark-outline-variant/70';

function confirmar(titulo, texto, rotulo, fn, perigo) {
  CONF = fn;
  modal(titulo, `<p class="font-body text-body-md ${TSV}">${esc(texto)}</p><div class="flex gap-gutter-md"><button data-a="modal-fechar" class="${BTN2} flex-1">Voltar</button><button data-a="conf-ok" class="${perigo ? BTNERR : BTN} flex-1">${esc(rotulo)}</button></div>`);
}
let CONF = null;

// ------------------------------------------------------------------ acesso
function telaAcesso() {
  const adm = AUTH.tipo === 'ADMIN', cad = AUTH.modo === 'cadastro' && !adm, emp = AUTH.tipo === 'EMPRESA';
  const hoje = new Date().toISOString().slice(0, 10);
  const doc = !cad ? '' : emp
    ? campo('CNPJ', input('cnpj', { req: 1, ph: '00.000.000/0000-00', at: { inputmode: 'numeric', 'data-mask': 'cnpj' } }))
    : `<div class="grid grid-cols-2 gap-gutter-md">${campo('CPF', input('cpf', { req: 1, ph: '000.000.000-00', at: { inputmode: 'numeric', 'data-mask': 'cpf' } }))}${campo('Nascimento', input('dataNasc', { req: 1, at: { type: 'date', max: hoje } }))}</div>`;
  const areasCadastro = cad ? campo('Áreas de atuação', `<div class="grid grid-cols-1 sm:grid-cols-2 gap-2 max-h-56 overflow-y-auto pr-2">${CATALOGO_AREAS.map(a=>`<label class="flex items-center gap-2 p-2 rounded-md hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high"><input type="checkbox" name="areas" value="${esc(a.nome)}"><span class="text-body-sm">${esc(a.nome)}</span></label>`).join('')}</div>`, 'Escolha as áreas em que você ou sua empresa atuam.') : '';
  const midia = !cad ? '' : `<div class="flex flex-col gap-gutter-md p-gutter-lg rounded-lg bg-light-surface-container-low dark:bg-dark-surface-container ${BORD}">
      <p class="font-label text-label-md">Deixe seu perfil com cara de gente <span class="${TSV} font-body">(opcional)</span></p>
      <div class="flex items-center gap-gutter-md">
        <label class="relative cursor-pointer shrink-0"><span id="prev-foto" class="w-16 h-16 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high ${TSV} flex items-center justify-center text-[28px] overflow-hidden">${ic('photo_camera')}</span>
          <input type="file" name="foto" accept="image/jpeg,image/png,image/webp" data-prev="prev-foto" class="sr-only"></label>
        <div class="min-w-0"><p class="font-label text-label-md">${emp ? 'Logo ou foto da empresa' : 'Foto de perfil'}</p><p class="font-body text-body-sm ${TSV}">JPG, PNG ou WebP · até 5 MB</p></div></div>
      ${emp ? '' : `<label class="flex items-center gap-gutter-md cursor-pointer"><span class="w-16 h-16 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high ${TSV} flex items-center justify-center text-[28px] shrink-0">${ic('videocam')}</span>
        <span class="min-w-0"><span id="nome-video" class="block font-label text-label-md">Vídeo pitch</span><span class="block font-body text-body-sm ${TSV}">Até 60 s · MP4 ou WebM · 24 MB</span></span>
        <input type="file" name="videoPitch" accept="video/mp4,video/webm" data-nome="nome-video" class="sr-only"></label>`}</div>`;
  const form = `<form data-form="acesso" class="flex flex-col gap-gutter-lg">
    ${cad ? campo(emp ? 'Nome da empresa' : 'Nome completo', input('nome', { req: 1, at: { maxlength: 255, autocomplete: 'name' } })) : ''}${doc}
    ${campo('E-mail', input('email', { req: 1, at: { type: 'email', maxlength: 255, autocomplete: 'email' } }))}
    ${campo(cad ? 'Senha (mín. 8 caracteres)' : 'Senha', input('senha', { req: 1, at: { type: 'password', minlength: cad ? 8 : 1, autocomplete: cad ? 'new-password' : 'current-password' } }))}
    ${midia}
    <p id="acesso-erro" role="alert" class="hidden font-body text-body-sm text-light-error dark:text-dark-error"></p>
    <button id="acesso-ok" class="${BTN} w-full h-12">${adm ? 'Entrar como administrador' : cad ? 'Criar conta' : 'Entrar'}</button></form>`;
  const tipos = adm ? '' : seg('acesso-tipo', [['FREELANCER', 'Sou freelancer'], ['EMPRESA', 'Sou empresa']], AUTH.tipo);
  const rodape = adm
    ? `<button data-a="acesso-tipo" data-v="FREELANCER" class="${PRI} font-label text-label-md">← Voltar ao acesso comum</button>`
    : cad ? `Já tem conta? <button data-a="acesso-modo" data-v="login" class="${PRI} font-label text-label-md">Entrar</button>`
      : `Novo por aqui? <button data-a="acesso-modo" data-v="cadastro" class="${PRI} font-label text-label-md">Criar conta</button><span class="mx-2">·</span><button data-a="acesso-tipo" data-v="ADMIN" class="font-label text-label-md ${TSV} hover:underline">Acesso administrativo</button>`;
  app(`<div class="min-h-screen grid lg:grid-cols-[1.05fr_1fr]">
    <section class="hidden lg:flex relative overflow-hidden bg-gradient-to-br from-brand-purple via-[#4234b6] to-brand-magenta text-white p-gutter-xl flex-col justify-between">
      <span class="absolute -right-24 -top-24 w-[420px] h-[420px] rounded-full bg-white/10"></span><span class="absolute -left-32 bottom-10 w-[360px] h-[360px] rounded-full bg-white/5"></span>
      <div class="relative flex items-center gap-gutter-md"><span class="w-12 h-12 rounded-xl bg-white flex items-center justify-center p-1.5"><img src="${LOGO}" alt="" class="w-full h-full object-contain"></span><span class="font-display font-extrabold text-headline-lg">Talentus</span></div>
      <div class="relative max-w-md flex flex-col gap-gutter-lg">
        <h2 class="font-display font-extrabold text-[44px] leading-[1.05] tracking-tight">O talento da sua cidade, a um toque de distância.</h2>
        <p class="font-body text-body-lg text-white/80">Empresas de Nova Lima encontram freelancers de confiança. Freelancers mostram quem são em um vídeo de 60 segundos.</p>
        <div class="flex gap-gutter-sm flex-wrap">${['Vídeo pitch', 'Score NL', 'Cofre demonstrativo', 'Chat seguro'].map((t) => `<span class="px-gutter-lg py-1.5 rounded-full bg-white/15 backdrop-blur font-label text-label-md">${t}</span>`).join('')}</div></div>
      <p class="relative font-body text-body-sm text-white/70">Nova Lima · Minas Gerais</p></section>
    <section class="flex items-start lg:items-center justify-center px-gutter-lg py-gutter-xl"><div class="w-full max-w-[420px] flex flex-col gap-gutter-xl">
      <div class="flex items-center gap-gutter-sm lg:hidden">${logoHtml('w-11 h-11')}<span class="font-display font-extrabold text-headline-lg">Talentus</span></div>
      <div><h1 class="font-headline text-headline-lg lg:text-headline-xl">${adm ? 'Acesso administrativo' : cad ? 'Crie sua conta' : 'Bem-vindo de volta'}</h1>
        <p class="font-body text-body-md ${TSV} mt-1">${adm ? 'Área restrita à equipe Talentus.' : cad ? 'Leva menos de um minuto.' : 'Entre para ver as oportunidades perto de você.'}</p></div>
      ${tipos}${form}
      <p class="text-center font-body text-body-md ${TSV}">${rodape}</p></div></section></div>`);
}

FORMS.acesso = async (f, d) => {
  const err = $('#acesso-erro'), btn = $('#acesso-ok'); err.classList.add('hidden'); btn.disabled = true;
  try {
    const cad = AUTH.modo === 'cadastro' && AUTH.tipo !== 'ADMIN';
    const foto = cad && d.foto instanceof File && d.foto.size ? d.foto : null;
    const video = cad && d.videoPitch instanceof File && d.videoPitch.size ? d.videoPitch : null;
    delete d.foto; delete d.videoPitch;
    if (foto) await validarMidia('foto', foto);
    if (video) await validarMidia('video', video);
    if (cad) await api('POST', '/api/auth/cadastro/' + (AUTH.tipo === 'EMPRESA' ? 'empresa' : 'freelancer'), d);
    S.user = await api('POST', '/api/auth/login', { tipo: AUTH.tipo, email: d.email, senha: d.senha });
    if (cad && d.areas && d.areas.length) await api('PUT','/api/areas/perfil',{areas:d.areas});
    if (foto || video) {
      try { if (foto) { const r = await enviarMidia('foto', foto); S.user.fotoPerfil = r.url || r.fotoPerfil || S.user.fotoPerfil; } if (video) await enviarMidia('video', video); }
      catch (e) { toast('Conta criada, mas não deu para enviar a mídia: ' + e.message, true); }
      try { S.user = Object.assign(await api('GET', '/api/auth/sessao')); } catch (e) { /* mantém */ }
    }
    toast(cad ? 'Conta criada! Bem-vindo(a) ao Talentus.' : 'Bem-vindo(a), ' + primeiro(S.user.nome) + '!');
    iniciarPolling(); location.hash = S.user.tipo === 'ADMIN' ? '#/admin' : '#/'; render();
  } catch (e) { err.textContent = e.message; err.classList.remove('hidden'); } finally { btn.disabled = false; }
};
ACTS['acesso-tipo'] = async (el) => { AUTH.tipo = el.dataset.v; if (AUTH.tipo === 'ADMIN') AUTH.modo = 'login'; if(AUTH.modo==='cadastro' && AUTH.tipo!=='ADMIN') CATALOGO_AREAS=await api('GET','/api/areas').catch(()=>[]); telaAcesso(); };
ACTS['acesso-modo'] = async (el) => { AUTH.modo = el.dataset.v; if(AUTH.modo==='cadastro' && AUTH.tipo!=='ADMIN') CATALOGO_AREAS=await api('GET','/api/areas').catch(()=>[]); telaAcesso(); };
ACTS.sair = async () => { try { await api('POST', '/api/auth/logout'); } catch (e) { /* */ } S.user = null; S.notif = 0; pararPolling(); AUTH.modo = 'login'; AUTH.tipo = 'FREELANCER'; location.hash = '#/login'; render(); };
ACTS.voltar = () => { if (history.length > 1) history.back(); else go('#/'); };

// ------------------------------------------------------------------ início
function stories(fre) {
  const u = S.user, eu = u.tipo === 'FREELANCER' ? fre.find((f) => f.id === u.id) : null;
  const itens = fre.filter((f) => f.videoPitch && (!eu || f.id !== eu.id)).slice(0, 20);
  const bt = (nome, foto, id, rotulo, anel, extra = '') => `<button data-a="pitch" data-id="${id}" class="flex flex-col items-center gap-gutter-xs w-[76px] shrink-0 snap-start"><span class="relative">${avatarAnel(nome, foto, 'w-[60px] h-[60px]', anel)}${extra}</span><span class="font-label text-label-sm truncate w-full text-center">${esc(rotulo)}</span></button>`;
  const proprio = u.tipo === 'FREELANCER' ? (eu && eu.videoPitch
    ? bt(u.nome, u.fotoPerfil, u.id, 'Seu pitch', true)
    : `<a href="#/editar-perfil" class="flex flex-col items-center gap-gutter-xs w-[76px] shrink-0"><span class="relative">${avatarAnel(u.nome, u.fotoPerfil, 'w-[60px] h-[60px]', false)}<span class="absolute bottom-0 right-0 w-6 h-6 rounded-full bg-brand-purple text-white border-2 border-light-background dark:border-dark-background flex items-center justify-center text-[16px]">${ic('add')}</span></span><span class="font-label text-label-sm">Seu pitch</span></a>`) : '';
  if (!proprio && !itens.length) return '';
  return `<div class="flex gap-gutter-md overflow-x-auto sem-barra snap-x -mx-gutter-lg px-gutter-lg lg:mx-0 lg:px-0 pb-gutter-xs">${proprio}${itens.map((f) => bt(f.nome, f.fotoPerfil, f.id, primeiro(f.nome), true)).join('')}</div>`;
}

let HOME_AREA = '';
P.home = async () => {
  const u = S.user, emp = u.tipo === 'EMPRESA';
  const [dem, fre, res, areas] = await Promise.all([api('GET', '/api/demandas'), api('GET', '/api/freelancers'), api('GET', '/api/perfil/resumo').catch(() => null), api('GET','/api/areas')]);
  const abertas = dem.filter((d) => !encerrada(d));
  const abertasVisiveis = HOME_AREA ? abertas.filter(d => d.areaAtuacao === HOME_AREA) : abertas;
  const minhas = dem.filter((d) => d.souResponsavel);
  const cands = minhas.reduce((a, d) => a + (d.qtdCandidaturas || 0), 0);
  const top = fre.slice().sort((a, b) => (b.score.scoreNL || 0) - (a.score.scoreNL || 0) || b.score.projetosConcluidos - a.score.projetosConcluidos);
  const hora = new Date().getHours(), saud = hora < 12 ? 'Bom dia' : hora < 18 ? 'Boa tarde' : 'Boa noite';
  const banner = emp
    ? (cands ? `<a href="#/atividade" class="flex items-center gap-gutter-md p-gutter-lg rounded-xl bg-gradient-to-r bg-slate-700 text-white shadow-sm"><span class="w-12 h-12 rounded-full bg-white/20 flex items-center justify-center text-[26px]">${ic('how_to_reg')}</span><div class="flex-1 min-w-0"><p class="font-headline text-title-lg">${plural(cands, 'candidatura nova', 'candidaturas novas')}</p><p class="font-body text-body-sm text-white/80">Freelancers querem trabalhar com você. Veja e aceite.</p></div><span class="text-[26px]">${ic('chevron_right')}</span></a>`
        : `<a href="#/nova" class="flex items-center gap-gutter-md p-gutter-lg rounded-xl bg-gradient-to-r bg-slate-700 text-white shadow-sm"><span class="w-12 h-12 rounded-full bg-white/20 flex items-center justify-center text-[26px]">${ic('add')}</span><div class="flex-1 min-w-0"><p class="font-headline text-title-lg">Precisa de ajuda em um projeto?</p><p class="font-body text-body-sm text-white/80">Publique uma demanda e receba candidaturas.</p></div><span class="text-[26px]">${ic('chevron_right')}</span></a>`)
    : (u.fotoPerfil && fre.find((f) => f.id === u.id && f.videoPitch) ? '' : `<a href="#/editar-perfil" class="flex items-center gap-gutter-md p-gutter-lg rounded-xl bg-gradient-to-r bg-slate-700 text-white shadow-sm"><span class="w-12 h-12 rounded-full bg-white/20 flex items-center justify-center text-[26px]">${ic('videocam')}</span><div class="flex-1 min-w-0"><p class="font-headline text-title-lg">Grave seu vídeo pitch</p><p class="font-body text-body-sm text-white/80">Perfis com vídeo recebem mais convites das empresas.</p></div><span class="text-[26px]">${ic('chevron_right')}</span></a>`);
  const sc = res && res.score ? res.score : {};
  const kp = emp
    ? [kpi('Demandas', res ? res.demandas : minhas.length, 'work', PRI, '#/atividade'), kpi('Associados', res ? res.freelancersAssociados : 0, 'group', PRI, '#/atividade'), kpi('No cofre', money(res ? res.cofreTotal : 0), 'payments', GOLD, '#/cofre')]
    : [kpi('Score NL', score(sc), 'star_f', GOLD, '#/perfil'), kpi('Concluídos', sc.projetosConcluidos || 0, 'check', PRI, '#/atividade'), kpi('Oportunidades', abertas.length, 'bolt', PRI, '#/explorar')];
  const sec1 = emp
    ? (minhas.length ? `<section class="flex flex-col gap-gutter-md">${secao('Suas demandas', verTodos('#/atividade'))}<div class="grid gap-gutter-md sm:grid-cols-2 lg:grid-cols-3">${minhas.slice(0, 3).map(cardDemanda).join('')}</div></section>` : '')
    : `<section class="flex flex-col gap-gutter-md">${secao('Novas oportunidades', verTodos('#/explorar'), 'Demandas abertas em Nova Lima')}<label class="w-full sm:max-w-xs block"><span class="block font-label text-label-sm mb-1 ${TSV}">Filtrar área de atuação</span><select data-filter="home-area" class="w-full h-11 px-3 rounded-lg border ${BORD} bg-light-surface dark:bg-dark-surface text-body-md"><option value="">Todas as áreas</option>${areas.map(a=>`<option value="${esc(a.nome)}" ${HOME_AREA===a.nome?'selected':''}>${esc(a.nome)}</option>`).join('')}</select></label>${abertasVisiveis.length ? `<div class="grid gap-gutter-md sm:grid-cols-2 lg:grid-cols-3">${abertasVisiveis.slice(0, 6).map(cardDemanda).join('')}</div>` : vazio('work', 'Sem oportunidades nesta área', 'Escolha outra área ou volte a exibir todas as oportunidades.')}</section>`;
  const sec2 = `<section class="flex flex-col gap-gutter-md">${secao(emp ? 'Talentos em destaque' : 'Quem está em alta', verTodos('#/explorar?aba=talentos'), 'Ordenados pelo Score NL')}${top.length ? carrossel(top.slice(0, 10).map((f) => cardTalento(f)), 'w-[190px]') : vazio('group', 'Ainda sem talentos', 'Os freelancers cadastrados aparecem aqui.')}</section>`;
  const sec3 = emp ? `<section class="flex flex-col gap-gutter-md">${secao('Abertas na cidade', verTodos('#/explorar'))}${carrossel(abertas.filter((d) => !d.souResponsavel).slice(0, 8).map(cardDemanda), 'w-[270px]')}</section>` : '';
  layout('Início', `<div class="flex flex-col gap-gutter-xl">
    <div class="flex flex-col gap-gutter-xs"><p class="font-body text-body-md ${TSV}">${saud},</p><h2 class="font-display font-extrabold text-headline-lg lg:text-[34px] leading-tight">${esc(primeiro(u.nome))}</h2></div>
    ${stories(fre)}${banner}<div class="grid grid-cols-3 gap-gutter-sm sm:gap-gutter-md">${kp.join('')}</div>${sec1}${sec2}${sec3}</div>`);
};

ACTS.pitch = async (el) => {
  try {
    const p = await api('GET', '/api/freelancers/' + el.dataset.id);
    if (!p.videoPitch) return toast('Este freelancer ainda não tem vídeo pitch.');
    $('#story').innerHTML = `<div class="fixed inset-0 z-50 bg-black flex items-center justify-center" data-a="story-fora">
      <div class="relative w-full max-w-[440px] h-full sm:h-[min(92vh,820px)] sm:rounded-xl overflow-hidden bg-black flex flex-col">
        <div class="absolute top-0 inset-x-0 z-10 p-gutter-lg flex items-center gap-gutter-md bg-gradient-to-b from-black/70 to-transparent text-white">
          ${avatar(p.nome, p.fotoPerfil, 'w-10 h-10')}<div class="flex-1 min-w-0"><p class="font-headline text-title-md truncate">${esc(p.nome)}</p><p class="font-body text-body-sm text-white/70">Vídeo pitch</p></div>
          <button data-a="story-fechar" aria-label="Fechar" class="w-10 h-10 rounded-full inline-flex items-center justify-center text-[26px] hover:bg-white/15">${ic('close')}</button></div>
        <video src="${esc(p.videoPitch)}" class="flex-1 w-full object-contain bg-black" controls autoplay playsinline></video>
        <div class="p-gutter-lg bg-gradient-to-t from-black to-black/60 flex items-center gap-gutter-md text-white">
          <div class="flex-1 min-w-0"><p class="font-headline text-title-md">Conheça ${esc(primeiro(p.nome))}</p><p class="font-body text-body-sm text-white/70">${ic('star_f')} ${score(p.score)} · ${plural(p.score.projetosConcluidos, 'projeto', 'projetos')}</p></div>
          <a href="#/freelancer/${p.id}" data-a="story-fechar" class="${BTN}">Ver perfil</a></div></div></div>`;
    const v = $('#story video'); if (v) v.play().catch(() => { });
  } catch (e) { falha(e); }
};
const fecharStory = () => { $('#story').innerHTML = ''; };
ACTS['story-fechar'] = fecharStory;
ACTS['story-fora'] = (el, ev) => { if (ev.target === el) fecharStory(); };

// ------------------------------------------------------------------ explorar
const EX = { aba: 'demandas', q: '', chip: 'todas', dem: [], fre: [], emp: [] };
const CHIPS = {
  demandas: [['todas', 'Todas'], ['abertas', 'Abertas'], ['valor', 'Maior valor'], ['prazo', 'Prazo curto']],
  talentos: [['score', 'Melhor Score NL'], ['video', 'Com vídeo pitch'], ['aval', 'Avaliados'], ['proj', 'Mais projetos']],
  empresas: [],
};
function exFiltrar() {
  const q = EX.q.trim().toLowerCase();
  if (EX.aba === 'demandas') {
    let l = EX.dem.filter((d) => !q || (d.nome + ' ' + d.empresa.nome).toLowerCase().includes(q));
    if (EX.chip === 'abertas') l = l.filter((d) => !encerrada(d) && !d.contrato);
    if (EX.chip === 'valor') l = l.slice().sort((a, b) => b.valor - a.valor);
    if (EX.chip === 'prazo') l = l.filter((d) => !encerrada(d)).sort((a, b) => a.dias - b.dias);
    return l.map((d) => `<div>${cardDemanda(d)}</div>`);
  }
  if (EX.aba === 'talentos') {
    let l = EX.fre.filter((f) => !q || (f.nome + ' ' + (f.habilidades || '') + ' ' + (f.bio || '')).toLowerCase().includes(q));
    if (EX.chip === 'video') l = l.filter((f) => f.videoPitch);
    if (EX.chip === 'aval') l = l.filter((f) => f.score.qtdAvaliacoes > 0);
    l = l.slice().sort((a, b) => EX.chip === 'proj' ? b.score.projetosConcluidos - a.score.projetosConcluidos : (b.score.scoreNL || 0) - (a.score.scoreNL || 0));
    return l.map((f) => `<div>${cardTalento(f)}</div>`);
  }
  return EX.emp.filter(e => !q || (e.nome+' '+(e.setor||'')+' '+(e.cidade||'')).toLowerCase().includes(q)).map(e => `<a href="#/empresa/${e.id}" class="${CARD} p-gutter-lg flex items-center gap-gutter-md transition hover:shadow-md">${avatar(e.nome,e.fotoPerfil,'w-14 h-14','text-title-md')}<div class="min-w-0 flex-1"><p class="font-headline text-title-md truncate">${esc(e.nome)}</p><p class="font-body text-body-sm ${TSV}">${esc(e.setor||'Empresa')} · ${plural(e.demandasAtivas||0,'demanda ativa','demandas ativas')}</p></div><span class="text-[22px] ${TSV}">${ic('chevron_right')}</span></a>`);
}
function exPintar() {
  const r = $('#ex-res'); if (!r) return;
  const it = exFiltrar();
  r.innerHTML = it.length ? it.join('') : `<div class="col-span-full">${vazio('search', 'Nada encontrado', 'Tente outra palavra ou limpe os filtros.')}</div>`;
  $('#ex-chips').innerHTML = CHIPS[EX.aba].map(([k, t]) => `<button data-a="ex-chip" data-v="${k}" class="${CHIP} ${EX.chip === k ? CHIP_ON : CHIP_OFF}">${t}</button>`).join('');
}
P.explorar = async (q) => {
  const aba = q.get('aba'); if (aba && CHIPS[aba]) { EX.aba = aba; EX.chip = CHIPS[aba][0] ? CHIPS[aba][0][0] : ''; }
  if (q.has('q')) EX.q = q.get('q');
  [EX.dem, EX.fre, EX.emp] = await Promise.all([api('GET', '/api/demandas'), api('GET', '/api/freelancers'), api('GET', '/api/empresas?q='+encodeURIComponent(EX.q||''))]);
  layout('Explorar', `<div class="flex flex-col gap-gutter-lg">
    <form data-form="ex-busca" class="md:hidden"><label class="relative block"><span class="absolute left-4 top-1/2 -translate-y-1/2 text-title-lg ${TSV}">${ic('search')}</span>
      <input id="ex-q" name="q" value="${esc(EX.q)}" placeholder="Buscar demandas, talentos ou empresas" class="w-full h-12 pl-11 pr-gutter-lg rounded-full bg-light-surface-container dark:bg-dark-surface-container-high text-body-md focus:outline-none focus:ring-2 focus:ring-brand-purple/60"></label></form>
    ${seg('ex-aba', [['demandas', 'Demandas'], ['talentos', 'Talentos'], ['empresas', 'Empresas']], EX.aba)}
    <div id="ex-chips" class="flex gap-gutter-sm overflow-x-auto sem-barra -mx-gutter-lg px-gutter-lg lg:mx-0 lg:px-0"></div>
    <div id="ex-res" class="grid gap-gutter-md sm:grid-cols-2 lg:grid-cols-3"></div></div>`);
  exPintar();
};
ACTS['ex-aba'] = (el) => { EX.aba = el.dataset.v; EX.chip = CHIPS[EX.aba][0] ? CHIPS[EX.aba][0][0] : ''; render(); };
ACTS['ex-chip'] = (el) => { EX.chip = el.dataset.v; exPintar(); };
FORMS['busca-topo'] = (f, d) => { EX.q = d.q || ''; EX.aba = 'empresas'; EX.chip = ''; f.reset(); go('#/explorar?aba=empresas&q='+encodeURIComponent(EX.q)); };
FORMS['ex-busca'] = (f,d) => { EX.q=d.q||''; EX.aba='empresas'; EX.chip=''; go('#/explorar?aba=empresas&q='+encodeURIComponent(EX.q)); };

// ------------------------------------------------------------------ atividade
const AT = { aba: null };
P.atividade = async () => {
  const u = S.user, emp = u.tipo === 'EMPRESA';
  const dem = await api('GET', '/api/demandas?minhas=1');
  const abas = emp
    ? [['cand', 'Candidaturas', dem.filter((d) => d.qtdCandidaturas > 0 && !encerrada(d))], ['aberta', 'Abertas', dem.filter((d) => !d.contrato)], ['andamento', 'Em andamento', dem.filter((d) => ['Aguardando Início', 'Em Andamento'].includes(d.contrato))], ['fim', 'Encerradas', dem.filter((d) => encerrada(d))]]
    : [['andamento', 'Em andamento', dem.filter((d) => ['Aguardando Início', 'Em Andamento'].includes(d.contrato))], ['fim', 'Concluídos', dem.filter((d) => encerrada(d))]];
  if (!AT.aba || !abas.some((a) => a[0] === AT.aba)) AT.aba = (abas.find((a) => a[2].length) || abas[0])[0];
  const atual = abas.find((a) => a[0] === AT.aba);
  const dicas = { cand: ['how_to_reg', 'Nenhuma candidatura pendente', 'Quando um freelancer se candidatar, aparece aqui.'], aberta: ['work', 'Nenhuma demanda aberta', 'Publique uma demanda para receber candidaturas.'], andamento: ['bolt', 'Nada em andamento', emp ? 'Aceite candidatos e registre o contrato para começar.' : 'Candidate-se a demandas para começar a trabalhar.'], fim: ['check', 'Nada por aqui ainda', 'Projetos finalizados ficam guardados aqui.'] };
  const cta = emp ? `<a href="#/nova" class="${BTN}">${ic('add', 'text-title-lg')}Nova demanda</a>` : `<a href="#/explorar" class="${BTN}">${ic('search', 'text-title-lg')}Explorar demandas</a>`;
  layout('Atividade', `<div class="flex flex-col gap-gutter-lg">
    <div class="flex gap-gutter-sm overflow-x-auto sem-barra -mx-gutter-lg px-gutter-lg lg:mx-0 lg:px-0">${abas.map(([k, t, l]) => `<button data-a="at-aba" data-v="${k}" class="${CHIP} ${AT.aba === k ? CHIP_ON : CHIP_OFF}">${t}${l.length ? `<span class="min-w-5 h-5 px-1.5 rounded-full ${AT.aba === k ? 'bg-white/25' : 'bg-light-surface dark:bg-dark-surface'} text-label-sm flex items-center justify-center">${l.length}</span>` : ''}</button>`).join('')}</div>
    ${atual[2].length ? `<div class="grid gap-gutter-md sm:grid-cols-2 lg:grid-cols-3">${atual[2].map(cardDemanda).join('')}</div>` : vazio(dicas[AT.aba][0], dicas[AT.aba][1], dicas[AT.aba][2], cta)}</div>`);
};
ACTS['at-aba'] = (el) => { AT.aba = el.dataset.v; render(); };

// ------------------------------------------------------------------ demanda
const PASSOS = ['Aguardando Início', 'Em Andamento', 'Concluído'];
function stepper(st) {
  if (st === 'Cancelado') return `<div class="flex items-center gap-gutter-md p-gutter-md rounded-lg bg-light-error-container/60 dark:bg-dark-error-container/50 font-label text-label-md"><span class="text-[22px]">${ic('block')}</span>Contrato cancelado</div>`;
  const i = PASSOS.indexOf(st);
  return `<ol class="flex items-start">${PASSOS.map((p, k) => `<li class="flex-1 flex flex-col items-center gap-gutter-xs text-center relative">
    ${k ? `<span class="absolute top-4 right-1/2 w-full h-0.5 ${k <= i ? 'bg-brand-purple' : 'bg-light-outline-variant dark:bg-dark-outline-variant'}"></span>` : ''}
    <span class="relative z-[1] w-8 h-8 rounded-full flex items-center justify-center text-[18px] ${k <= i ? 'bg-brand-purple text-white' : 'bg-light-surface-container-high dark:bg-dark-surface-container-high ' + TSV}">${k < i || st === 'Concluído' ? ic('check') : k + 1}</span>
    <span class="font-label text-label-sm ${k <= i ? '' : TSV}">${p}</span></li>`).join('')}</ol>`;
}
let DET = null;
P.demanda = async (q, id) => {
  const d = DET = await api('GET', '/api/demandas/' + id), p = d.permissoes, c = d.contrato, u = S.user, st = c ? c.status : 'Aberta';
  const pend = d.candidaturas || [], mc = d.minhaCandidatura;
  const meta = (r, v, i) => `<div class="flex items-center gap-gutter-md"><span class="w-10 h-10 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high flex items-center justify-center text-[22px] ${PRI}">${ic(i)}</span><div><p class="font-body text-body-sm ${TSV}">${r}</p><p class="font-headline text-title-md">${v}</p></div></div>`;
  const cab = `<section class="${CARD} overflow-hidden">${capa(d, 'h-28 lg:h-36')}
    <div class="p-gutter-lg lg:p-gutter-xl flex flex-col gap-gutter-lg -mt-10 relative">
      <div class="flex items-end justify-between gap-gutter-md"><a href="#/empresa/${d.empresa.id}" class="rounded-full ring-4 ring-light-surface dark:ring-dark-surface">${avatar(d.empresa.nome, d.empresa.fotoPerfil, 'w-16 h-16', 'text-title-lg')}</a>${badge(st)}</div>
      <div><h2 class="font-display font-extrabold text-headline-lg leading-tight">${esc(d.nome)}</h2>
        <a href="#/empresa/${d.empresa.id}" class="font-body text-body-md ${PRI} inline-flex items-center gap-1 mt-1">${esc(d.empresa.nome)}<span class="text-title-md">${ic('chevron_right')}</span></a>${d.areaAtuacao ? `<span class="inline-flex mt-2 px-3 py-1 rounded-md bg-light-surface-container dark:bg-dark-surface-container-high text-body-sm ${TSV}">${esc(d.areaAtuacao)}</span>` : ''}</div>
      <div class="grid grid-cols-2 gap-gutter-lg">${meta('Orçamento', money(d.valor), 'payments')}${meta('Prazo', plural(d.dias, 'dia', 'dias'), 'schedule')}${meta('Início', dmy(d.dataInicio), 'bolt')}${meta('Término', dmy(d.dataFim), 'check')}</div></div></section>`;

  // painel de ação
  let acao = '';
  if (p.responsavel) {
    acao = `<div class="flex flex-col gap-gutter-md">${d.chatId ? `<a href="#/mensagens?chat=${d.chatId}" class="${BTN} w-full">${ic('chat_bubble', 'text-title-lg')}Abrir conversa</a>` : `<a href="#/mensagens?abrir=${d.id}" class="${BTN} w-full">${ic('chat_bubble', 'text-title-lg')}Iniciar conversa</a>`}
      ${p.podeEditar ? `<a href="#/demanda/${d.id}/editar" class="${BTN2} w-full">${ic('edit', 'text-title-lg')}Editar demanda</a>` : ''}</div>`;
  } else if (u.tipo === 'FREELANCER') {
    if (p.associado) acao = `<div class="flex flex-col gap-gutter-md"><p class="flex items-center gap-gutter-sm font-label text-label-lg text-success"><span class="text-[22px]">${ic('verified_f')}</span>Você está nesta demanda</p>${d.chatId ? `<a href="#/mensagens?chat=${d.chatId}" class="${BTN} w-full">${ic('chat_bubble', 'text-title-lg')}Conversar com a empresa</a>` : ''}</div>`;
    else if (mc && mc.status === 'PENDENTE') acao = `<div class="flex flex-col gap-gutter-sm"><p class="font-headline text-title-md">Candidatura enviada</p><p class="font-body text-body-sm ${TSV}">A empresa vai analisar. Você será avisado por notificação.</p><button disabled class="${BTN2} w-full">${ic('schedule', 'text-title-lg')}Em análise</button></div>`;
    else if (encerrada(d)) acao = `<p class="font-body text-body-md ${TSV}">Esta demanda já foi encerrada.</p>`;
    else if (c) acao = `<p class="font-body text-body-md ${TSV}">A empresa já fechou o contrato desta demanda.</p>`;
    else acao = `<div class="flex flex-col gap-gutter-md"><div><p class="font-headline text-title-md">Quer trabalhar nisso?</p><p class="font-body text-body-sm ${TSV}">${mc && mc.status === 'RECUSADA' ? 'Sua candidatura anterior foi recusada. Você pode tentar de novo.' : 'Mande uma apresentação. Seu vídeo pitch vai junto.'}</p></div><button data-a="candidatar" data-id="${d.id}" class="${BTN} w-full h-12">${ic('send', 'text-title-lg')}Candidatar-se</button></div>`;
  }
  const painel = acao ? `<div class="${CARD} p-gutter-lg">${acao}</div>` : '';

  const assoc = `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-md">${secao(d.modoSquad ? 'Equipe Squad' : 'Freelancer responsável')}
    ${d.freelancers.length ? d.freelancers.map((f) => `<a href="#/freelancer/${f.id}" class="flex items-center gap-gutter-md hover:opacity-80">${avatar(f.nome, f.fotoPerfil, 'w-11 h-11')}<span class="flex-1 font-headline text-title-md truncate">${esc(f.nome)}</span><span class="inline-flex items-center gap-1 font-label text-label-md ${GOLD}">${ic('star_f', 'text-title-md')}${score(f.score)}</span></a>`).join('')
      : `<p class="font-body text-body-md ${TSV}">Ninguém foi associado ainda.</p>`}</section>`;

  const cands = p.responsavel ? `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-md">${secao('Candidaturas', pend.length ? `<span class="px-gutter-md py-1 rounded-full bg-gold text-black font-label text-label-sm">${pend.length} nova${pend.length > 1 ? 's' : ''}</span>` : '')}
    ${pend.length ? pend.map((a) => `<div class="flex flex-col gap-gutter-md p-gutter-md rounded-lg bg-light-surface-container-low dark:bg-dark-surface-container ${BORD}">
      <a href="#/freelancer/${a.freelancerId}" class="flex items-center gap-gutter-md">${avatarAnel(a.nome, a.fotoPerfil, 'w-11 h-11', !!a.videoPitch)}<div class="min-w-0"><p class="font-headline text-title-md truncate">${esc(a.nome)}</p><p class="font-body text-body-sm ${TSV}">${a.videoPitch ? 'Com vídeo pitch' : 'Candidatou-se'}</p></div></a>
      ${a.mensagem ? `<p class="font-body text-body-md whitespace-pre-wrap">${esc(a.mensagem)}</p>` : ''}
      ${a.videoPitch ? `<button data-a="pitch" data-id="${a.freelancerId}" class="${BTN2} self-start h-9">${ic('play_arrow', 'text-title-lg')}Ver pitch</button>` : ''}
      <div class="flex gap-gutter-sm"><button data-a="cand" data-id="${a.id}" data-v="aceitar" class="${BTNOK} flex-1">${ic('check', 'text-title-lg')}Aceitar</button><button data-a="cand" data-id="${a.id}" data-v="recusar" class="${BTN2} flex-1">Recusar</button></div></div>`).join('')
      : `<p class="font-body text-body-md ${TSV}">Nenhuma candidatura pendente.</p>`}</section>` : '';

  const contr = (c || p.podeCriarContrato) ? `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-lg">${secao('Contrato')}${c ? stepper(c.status) : `<p class="font-body text-body-md ${TSV}">Aceite uma candidatura enviada pelo freelancer e registre o contrato para começar.</p>`}
    <div class="flex flex-wrap gap-gutter-sm">${p.podeCriarContrato ? `<button data-a="contrato-criar" class="${BTN}">Registrar contrato</button>` : ''}${c && c.proximos ? c.proximos.map((s) => s === 'Cancelado'
      ? `<button data-a="contrato-st" data-v="${s}" class="${BTNERR}">Cancelar</button>` : `<button data-a="contrato-st" data-v="${s}" class="${BTN}">${s === 'Em Andamento' ? 'Iniciar trabalho' : 'Concluir projeto'}</button>`).join('') : ''}</div></section>` : '';

  const cofre = (d.cofre !== null || p.podeCofre) ? `<section class="${CARD} p-gutter-lg flex flex-col gap-gutter-md">${secao('Cofre Talentus')}
    ${d.cofre ? `<div><p class="font-display font-extrabold text-headline-lg">${money(d.cofre.quantia)} <span class="font-body text-body-md ${TSV} font-normal">de ${money(d.valor)}</span></p><div class="h-2 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high mt-gutter-sm overflow-hidden"><div class="h-full bg-success rounded-full" style="width:${Math.min(100, Math.round(d.cofre.quantia / d.valor * 100))}%"></div></div></div>` : `<p class="font-body text-body-md ${TSV}">Nenhum valor reservado.</p>`}
    <p class="font-body text-body-sm ${TSV}">Status do cofre: <strong>${esc((d.cofre && d.cofre.status)||'AGUARDANDO_DEPOSITO')}</strong>. O valor reservado é liberado após a conclusão e conferência do depósito.</p></section>` : '';

  const den = !p.responsavel ? `<button data-a="denunciar" data-t="EMPRESA" data-id="${d.empresa.id}" data-n="${esc(d.empresa.nome)}" class="self-center inline-flex items-center gap-1 font-body text-body-sm ${TSV} hover:text-light-error">${ic('flag', 'text-title-md')}Denunciar empresa</button>` : '';
  layout('Demanda', `<div class="grid gap-gutter-lg lg:grid-cols-[1fr_340px] items-start">
    <div class="flex flex-col gap-gutter-lg min-w-0">${cab}<div class="lg:hidden">${painel}</div>${cands}${contr}${assoc}${cofre}${den}</div>
    <aside class="hidden lg:flex flex-col gap-gutter-lg sticky top-24">${painel}</aside></div>`, { voltar: 1 });
};

ACTS.candidatar = (el) => modal('Candidatar-se', `<form data-form="candidatura" data-id="${el.dataset.id}" class="flex flex-col gap-gutter-lg">
  <p class="font-body text-body-md ${TSV}">Conte em poucas linhas por que você é a pessoa certa. Seu vídeo pitch fica visível para a empresa.</p>
  ${area('mensagem', '', { linhas: 5, max: 2000, ph: 'Experiência, disponibilidade, como pode ajudar…' })}
  <button class="${BTN} w-full h-12">Enviar candidatura</button></form>`);
FORMS.candidatura = async (f, d) => { await api('POST', '/api/demandas/' + f.dataset.id + '/candidaturas', { mensagem: d.mensagem || '' }); fecharModal(); toast('Candidatura enviada!'); render(); };
ACTS.cand = (el) => { const ac = el.dataset.v, id = el.dataset.id;
  confirmar(ac === 'aceitar' ? 'Aceitar candidato?' : 'Recusar candidatura?', ac === 'aceitar' ? 'A pessoa será associada à demanda e avisada na hora.' : 'O candidato será avisado da recusa.', ac === 'aceitar' ? 'Aceitar' : 'Recusar',
    async () => { await api('POST', '/api/candidaturas/' + id + '/' + ac, {}); fecharModal(); toast(ac === 'aceitar' ? 'Freelancer associado!' : 'Candidatura recusada.'); render(); }, ac !== 'aceitar'); };
ACTS['conf-ok'] = async () => { const fn = CONF; if (fn) { try { await fn(); } catch (e) { falha(e); } } };
ACTS['contrato-criar'] = async () => { try { await api('POST', '/api/demandas/' + DET.id + '/contrato'); toast('Contrato registrado!'); render(); } catch (e) { falha(e); } };
ACTS['contrato-st'] = (el) => { const s = el.dataset.v;
  confirmar(s === 'Cancelado' ? 'Cancelar contrato?' : s === 'Concluído' ? 'Concluir projeto?' : 'Iniciar trabalho?', s === 'Cancelado' ? 'Essa ação não pode ser desfeita.' : s === 'Concluído' ? 'Depois disso você poderá avaliar os freelancers.' : 'O contrato passa para “Em andamento”.', s === 'Cancelado' ? 'Cancelar contrato' : 'Confirmar',
    async () => { await api('PUT', '/api/demandas/' + DET.id + '/contrato', { status: s }); fecharModal(); toast('Contrato: ' + s); render(); }, s === 'Cancelado'); };
ACTS['cofre-abrir'] = (el) => { const ex = el.dataset.ex === '1';
  modal(ex ? 'Atualizar cofre' : 'Reservar no cofre', `<form data-form="cofre" data-id="${el.dataset.id}" data-ex="${ex ? 1 : 0}" class="flex flex-col gap-gutter-lg"><p class="font-body text-body-md ${TSV}">${esc(el.dataset.n)} · total ${money(el.dataset.v)}. Controle demonstrativo.</p>
  ${campo('Quantia (R$)', input('quantia', { req: 1, valor: ex ? String(el.dataset.q).replace('.', ',') : '', ph: '0,00', at: { inputmode: 'decimal' } }))}<button class="${BTN} w-full h-12">Salvar</button></form>`); };
FORMS.cofre = async (f, d) => { await api(f.dataset.ex === '1' ? 'PUT' : 'POST', '/api/demandas/' + f.dataset.id + '/cofre', { quantia: d.quantia }); fecharModal(); toast('Cofre atualizado!'); render(); };

// nova / editar
P.nova = async (q, id) => {
  const ed = !!id; const [d, areas] = await Promise.all([ed ? api('GET', '/api/demandas/' + id) : Promise.resolve({ nome: '', dataInicio: '', dataFim: '', valor: '', modoSquad:false }), api('GET','/api/areas')]);
  if (S.user.tipo !== 'EMPRESA') return go('#/');
  layout(ed ? 'Editar demanda' : 'Nova demanda', `<form data-form="demanda" ${ed ? `data-id="${id}"` : ''} class="${CARD} p-gutter-lg lg:p-gutter-xl flex flex-col gap-gutter-lg">
    <div><h2 class="font-headline text-headline-md">${ed ? 'Ajuste os detalhes' : 'O que você precisa?'}</h2><p class="font-body text-body-md ${TSV}">Seja objetivo: freelancers decidem rápido.</p></div>
    ${campo('Título da demanda', input('nome', { req: 1, valor: d.nome, ph: 'Ex.: Identidade visual para cafeteria', at: { maxlength: 255 } }))}
    <div class="grid grid-cols-2 gap-gutter-md">${campo('Início', input('dataInicio', { req: 1, valor: d.dataInicio, at: { type: 'date' } }))}${campo('Término', input('dataFim', { req: 1, valor: d.dataFim, at: { type: 'date' } }))}</div>
    ${campo('Orçamento total (R$)', input('valor', { req: 1, valor: ed ? String(d.valor).replace('.', ',') : '', ph: '1500,00', at: { inputmode: 'decimal' } }))}
    ${campo('Área de atuação', `<select name="areaAtuacao" required class="${INP}"><option value="">Selecione a área</option>${areas.map(a=>`<option value="${esc(a.nome)}" ${d.areaAtuacao===a.nome?'selected':''}>${esc(a.nome)}</option>`).join('')}</select>`)}
    ${!ed ? campo('Imagem de referência da demanda', '<input name="fotoExemplo" type="file" accept="image/jpeg,image/png,image/webp" required class="w-full text-body-sm">', 'JPG, PNG ou WebP · até 5 MB') : ''}
    ${campo('Formato de equipe', `<label class="flex items-center gap-2 text-body-md"><input type="checkbox" name="modoSquad" value="true" ${d.modoSquad ? 'checked' : ''}> Permitir equipe (Modo Squad)</label>`, 'Apenas freelancers com assinatura Squad ativa poderão participar.')}
    <p id="form-erro" role="alert" class="hidden font-body text-body-sm text-light-error dark:text-dark-error"></p>
    <button class="${BTN} h-12">${ed ? 'Salvar alterações' : 'Publicar demanda'}</button></form>`, { voltar: 1, estreito: 1 });
};
FORMS.demanda = async (f, d) => {
  const body = { nome: d.nome, dataInicio: d.dataInicio, dataFim: d.dataFim, valor: d.valor, areaAtuacao:d.areaAtuacao, modoSquad: d.modoSquad === 'true' };
  if (f.dataset.id) { await api('PUT', '/api/demandas/' + f.dataset.id, body); toast('Demanda atualizada!'); go('#/demanda/' + f.dataset.id); }
  else {
    const file=f.querySelector('[name="fotoExemplo"]')?.files?.[0];
    if(!file) throw new Error('Selecione uma imagem de referência.');
    await validarMidia('foto',file);
    const media=await api('POST','/api/media/demanda',{mime:file.type,base64:await lerArquivo(file)});
    body.fotoExemplo=media.url;
    const r = await api('POST', '/api/demandas', body); toast('Demanda publicada e valor reservado no Cofre.'); go('#/demanda/' + r.id);
  }
};

// cofre geral
P.cofre = async () => {
  const l = await api('GET', '/api/cofre'), emp = S.user.tipo === 'EMPRESA';
  layout('Cofre Talentus', `<div class="flex flex-col gap-gutter-lg max-w-3xl"><p class="font-body text-body-md ${TSV}">Cada demanda possui seu próprio cofre. O valor integral é reservado na publicação; o depósito aguarda confirmação administrativa.</p>
    ${l.length ? l.map((c) => { const pct = ['DEPOSITADO','LIBERADO','AGUARDANDO_DIVISAO'].includes(c.status) ? 100 : 0;
      return `<a href="#/demanda/${c.id}" class="${CARD} p-gutter-lg flex flex-col gap-gutter-sm hover:shadow-lg transition"><div class="flex justify-between gap-gutter-md"><div class="min-w-0"><p class="font-headline text-title-md truncate">${esc(c.nome)}</p><p class="font-body text-body-sm ${TSV}">${esc(c.empresa)}</p></div>${badge(c.contrato || 'Aberta')}</div>
      <div class="h-2 rounded-full bg-light-surface-container-high dark:bg-dark-surface-container-high overflow-hidden"><div class="h-full bg-success rounded-full" style="width:${pct}%"></div></div>
      <div class="flex justify-between font-body text-body-sm ${TSV}"><span>${c.quantia != null ? 'Valor reservado ' + money(c.quantia) : 'Sem reserva'} · Depósito: ${esc(c.status||'AGUARDANDO_DEPOSITO')}</span><span>Total ${money(c.valor)}</span></div></a>`; }).join('')
      : vazio('payments', 'Cofre vazio', emp ? 'Publique uma demanda com valor definido para criar seu cofre automaticamente.' : 'Quando uma demanda em que você trabalha tiver um cofre, ele aparecerá aqui.')}</div>`, { voltar: 1 });
};
