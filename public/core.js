'use strict';
/* Talentus - núcleo do frontend: utilitários, API, componentes e layout.
   Sem frameworks: templates em string + fetch. Telas em pages-*.js. */

const LOGO = 'assets/LogoTalentus1.webp';
const HERO = 'assets/login-hero.webp';

// ------------------------------------------------------------------ classes reutilizáveis
const BORD = 'border border-light-outline-variant/70 dark:border-dark-outline-variant/70';
const CARD = 'rounded-xl bg-light-surface dark:bg-dark-surface ' + BORD;
const TSV = 'text-light-on-surface-variant dark:text-dark-on-surface-variant';
const PRI = 'text-brand-purple dark:text-dark-primary';
const GOLD = 'text-light-tertiary dark:text-gold';
const INP = 'w-full h-12 px-gutter-lg rounded-lg bg-light-surface-container-low dark:bg-dark-surface-container ' + BORD + ' text-body-md placeholder:text-light-outline dark:placeholder:text-dark-outline focus:outline-none focus:ring-2 focus:ring-brand-purple/60';
const BTN = 'h-11 px-gutter-xl rounded-full bg-brand-purple text-white font-label text-label-lg inline-flex items-center justify-center gap-gutter-sm transition active:scale-[.98] hover:brightness-110 disabled:opacity-50 disabled:cursor-not-allowed';
const BTN2 = 'h-11 px-gutter-xl rounded-full bg-light-surface-container dark:bg-dark-surface-container-high font-label text-label-lg inline-flex items-center justify-center gap-gutter-sm transition active:scale-[.98] hover:brightness-95 disabled:opacity-50';
const BTNOK = 'h-11 px-gutter-xl rounded-full bg-success text-white font-label text-label-lg inline-flex items-center justify-center gap-gutter-sm transition active:scale-[.98] hover:brightness-110';
const BTNERR = 'h-11 px-gutter-xl rounded-full text-light-error dark:text-dark-error bg-light-error-container/60 dark:bg-dark-error-container/50 font-label text-label-lg inline-flex items-center justify-center gap-gutter-sm transition active:scale-[.98]';
const CHIP = 'px-gutter-lg h-9 rounded-full font-label text-label-md shrink-0 inline-flex items-center gap-gutter-xs transition';
const CHIP_ON = 'bg-light-inverse-surface text-light-inverse-on-surface dark:bg-dark-on-surface dark:text-dark-surface';
const CHIP_OFF = 'bg-light-surface-container dark:bg-dark-surface-container-high ' + TSV;
const GRADS = ['from-slate-700 to-slate-600', 'from-slate-600 to-slate-500', 'from-stone-600 to-slate-600', 'from-slate-700 to-slate-500'];

// ------------------------------------------------------------------ utilidades
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = (v) => String(v == null ? '' : v).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const ic = (n, cls = '') => `<svg class="ic ${cls}" viewBox="0 0 24 24" aria-hidden="true">${(window.ICONES || {})[n] || ''}</svg>`;
const money = (v) => 'R$ ' + Number(v || 0).toLocaleString('pt-BR', { minimumFractionDigits: Number.isInteger(Number(v)) ? 0 : 2, maximumFractionDigits: 2 });
const dm = (d) => { if (!d) return ''; const [, m, dd] = String(d).slice(0, 10).split('-'); return dd + '/' + m; };
const dmy = (d) => { if (!d) return ''; const [y, m, dd] = String(d).slice(0, 10).split('-'); return dd + '/' + m + '/' + y; };
const fmtDoc = (d) => { d = String(d || '').replace(/\D/g, ''); if (d.length === 14) return d.replace(/(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})/, '$1.$2.$3/$4-$5'); if (d.length === 11) return d.replace(/(\d{3})(\d{3})(\d{3})(\d{2})/, '$1.$2.$3-$4'); return d; };
const iniciais = (n) => String(n || '?').trim().split(/\s+/).slice(0, 2).map((p) => p[0]).join('').toUpperCase();
const primeiro = (n) => String(n || '').trim().split(/\s+/)[0];
const hash = (s) => [...String(s)].reduce((a, c) => (a * 31 + c.charCodeAt(0)) >>> 0, 7);
const score = (s) => (s && s.scoreNL != null ? Number(s.scoreNL).toFixed(1) : '–');
const quando = (iso) => {
  const d = new Date(iso); if (isNaN(d)) return '';
  const agora = new Date(), min = Math.round((agora - d) / 60000);
  if (min < 1) return 'agora'; if (min < 60) return min + ' min';
  if (d.toDateString() === agora.toDateString()) return d.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
  if (min < 60 * 24 * 7) return d.toLocaleDateString('pt-BR', { weekday: 'short' }).replace('.', '');
  return d.toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' });
};
const horaMsg = (iso) => { const d = new Date(iso); return isNaN(d) ? '' : d.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' }); };
const num = (s) => { s = String(s || '').trim(); return s.includes(',') ? s.replace(/\./g, '').replace(',', '.') : s; };
const plural = (n, a, b) => n + ' ' + (n === 1 ? a : b);

const S = { user: null, notif: 0, carregada: false };
let TOKEN = 0;

async function api(metodo, caminho, corpo) {
  const opc = { method: metodo, headers: {}, credentials: 'same-origin' };
  if (corpo !== undefined) { opc.headers['Content-Type'] = 'application/json'; opc.body = JSON.stringify(corpo); }
  let r;
  try { r = await fetch(caminho, opc); } catch (e) { throw new Error('Sem conexão com o servidor.'); }
  let d = null; try { d = await r.json(); } catch (e) { /* sem corpo */ }
  if (!r.ok) {
    if (r.status === 401 && S.user) { S.user = null; go('#/login'); }
    const err = new Error((d && (d.erro || d.mensagem)) || 'Erro inesperado (' + r.status + ').'); err.status = r.status; throw err;
  }
  return d;
}

function lerArquivo(arq) {
  return new Promise((ok, no) => { const r = new FileReader(); r.onload = () => ok(r.result); r.onerror = () => no(new Error('Não foi possível ler o arquivo.')); r.readAsDataURL(arq); });
}
function duracaoVideo(arq) {
  return new Promise((ok) => {
    const v = document.createElement('video'); v.preload = 'metadata';
    v.onloadedmetadata = () => { URL.revokeObjectURL(v.src); ok(v.duration); };
    v.onerror = () => ok(0); v.src = URL.createObjectURL(arq);
  });
}
const LIM = { foto: 5 * 1048576, video: 24 * 1048576 };
async function validarMidia(tipo, arq) {
  if (tipo === 'foto') {
    if (!/^image\/(jpeg|png|webp)$/.test(arq.type)) throw new Error('Use uma foto JPG, PNG ou WebP.');
    if (arq.size > LIM.foto) throw new Error('A foto deve ter no máximo 5 MB.');
  } else {
    if (!/^video\/(mp4|webm)$/.test(arq.type)) throw new Error('Use um vídeo MP4 ou WebM.');
    if (arq.size > LIM.video) throw new Error('O vídeo deve ter no máximo 24 MB.');
    const d = await duracaoVideo(arq);
    if (d > 61) throw new Error('O vídeo pitch deve ter no máximo 60 segundos.');
  }
}
async function enviarMidia(tipo, arq) {
  await validarMidia(tipo, arq);
  const base64 = await lerArquivo(arq);
  return api('POST', tipo === 'foto' ? '/api/perfil/foto' : '/api/perfil/video-pitch', { mime: arq.type, base64 });
}

function toast(msg, erro) {
  const el = document.createElement('div');
  el.className = 'entrar px-gutter-xl py-gutter-md rounded-full shadow-xl font-label text-label-lg pointer-events-auto max-w-[92vw] ' +
    (erro ? 'bg-light-error text-white' : 'bg-light-inverse-surface text-light-inverse-on-surface dark:bg-dark-on-surface dark:text-dark-surface');
  el.setAttribute('role', erro ? 'alert' : 'status'); el.textContent = msg;
  $('#toast').appendChild(el); setTimeout(() => el.remove(), erro ? 6000 : 3000);
}
const falha = (e) => toast(e.message || String(e), true);
function go(h) { if (location.hash === h) render(); else location.hash = h; }

// ------------------------------------------------------------------ tema (claro / escuro / automático)
function temaPref() { try { return localStorage.getItem('talentus-theme') || 'auto'; } catch (e) { return 'auto'; } }
function aplicarTema(p) {
  try { if (p === 'auto') localStorage.removeItem('talentus-theme'); else localStorage.setItem('talentus-theme', p); } catch (e) { /* */ }
  const escuro = p === 'dark' || (p === 'auto' && window.matchMedia && matchMedia('(prefers-color-scheme: dark)').matches);
  document.documentElement.classList.toggle('dark', escuro);
}

// ------------------------------------------------------------------ componentes
function logoHtml(tam = 'w-9 h-9') {
  return `<img src="${LOGO}" alt="Talentus" class="${tam} object-contain dark:bg-white/95 dark:rounded-lg dark:p-0.5">`;
}

function avatar(nome, foto, tam = 'w-10 h-10', texto = 'text-label-md') {
  if (foto) return `<img src="${esc(foto)}" alt="${esc(nome)}" class="${tam} rounded-full object-cover shrink-0 bg-light-surface-container">`;
  const g = GRADS[hash(nome) % GRADS.length];
  return `<div class="${tam} rounded-full bg-gradient-to-br ${g} text-white flex items-center justify-center font-headline ${texto} shrink-0" aria-label="${esc(nome)}">${esc(iniciais(nome))}</div>`;
}
function avatarAnel(nome, foto, tam = 'w-16 h-16', anel = true) {
  return `<div class="p-[3px] rounded-full ${anel ? 'bg-gradient-to-tr from-brand-purple via-brand-magenta to-gold' : 'bg-light-outline-variant dark:bg-dark-outline-variant'} shrink-0">
    <div class="p-[2px] rounded-full bg-light-background dark:bg-dark-background">${avatar(nome, foto, tam)}</div></div>`;
}

function badge(status) {
  const m = {
    'Aguardando Início': 'bg-light-tertiary-container text-light-on-tertiary-container dark:bg-dark-tertiary-container dark:text-dark-tertiary',
    'Em Andamento': 'bg-light-primary-container text-light-on-primary-container dark:bg-dark-primary-container dark:text-dark-on-primary-container',
    'Concluído': 'bg-success text-white', 'Cancelado': 'bg-light-error-container text-light-on-error-container dark:bg-dark-error-container dark:text-dark-on-error-container',
    'PENDENTE': 'bg-light-tertiary-container text-light-on-tertiary-container dark:bg-dark-tertiary-container dark:text-dark-tertiary', 'ACEITA': 'bg-success text-white',
    'RECUSADA': 'bg-light-error-container text-light-on-error-container dark:bg-dark-error-container dark:text-dark-on-error-container',
    'Aberta': 'bg-light-secondary-container text-light-on-secondary-container dark:bg-dark-secondary-container dark:text-dark-on-secondary-container',
  };
  const t = { PENDENTE: 'Em análise', ACEITA: 'Aceita', RECUSADA: 'Recusada' }[status] || status;
  return `<span class="px-gutter-md py-1 rounded-full ${m[status] || m.Aberta} font-label text-label-sm whitespace-nowrap">${esc(t)}</span>`;
}
const statusDe = (d) => (d.contrato && typeof d.contrato === 'object' ? d.contrato.status : d.contrato) || 'Aberta';
const encerrada = (d) => ['Concluído', 'Cancelado'].includes(statusDe(d));

function vazio(icone, titulo, texto, acao = '') {
  return `<div class="flex flex-col items-center text-center gap-gutter-md py-gutter-xl px-gutter-lg">
    <span class="w-16 h-16 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high flex items-center justify-center text-[28px] ${TSV}">${ic(icone)}</span>
    <p class="font-headline text-title-lg">${esc(titulo)}</p><p class="font-body text-body-md ${TSV} max-w-xs">${esc(texto)}</p>${acao}</div>`;
}

function secao(titulo, extra = '', sub = '') {
  return `<div class="flex items-end justify-between gap-gutter-md"><div><h2 class="font-headline text-title-lg lg:text-headline-md">${esc(titulo)}</h2>${sub ? `<p class="font-body text-body-sm ${TSV}">${esc(sub)}</p>` : ''}</div>${extra}</div>`;
}
const verTodos = (href, t = 'Ver tudo') => `<a href="${href}" class="font-label text-label-md ${PRI} inline-flex items-center gap-1 shrink-0">${t}<span class="text-title-md">${ic('chevron_right')}</span></a>`;
const carrossel = (itens, largura = 'w-[270px]') => `<div class="flex gap-gutter-md overflow-x-auto snap-x snap-mandatory sem-barra -mx-gutter-lg px-gutter-lg lg:mx-0 lg:px-0 pb-gutter-xs">${itens.map((h) => `<div class="${largura} shrink-0 snap-start">${h}</div>`).join('')}</div>`;

function campo(rotulo, html, dica = '') {
  return `<label class="flex flex-col gap-gutter-xs"><span class="font-label text-label-md">${esc(rotulo)}</span>${html}${dica ? `<span class="font-body text-body-sm ${TSV}">${esc(dica)}</span>` : ''}</label>`;
}
const input = (n, o = {}) => `<input name="${n}" class="${INP} ${o.cls || ''}" ${Object.entries(o.at || {}).map(([k, v]) => `${k}="${esc(v)}"`).join(' ')} ${o.valor != null ? `value="${esc(o.valor)}"` : ''} ${o.ph ? `placeholder="${esc(o.ph)}"` : ''} ${o.req ? 'required' : ''}>`;
const area = (n, v, o = {}) => `<textarea name="${n}" rows="${o.linhas || 4}" ${o.max ? `maxlength="${o.max}"` : ''} placeholder="${esc(o.ph || '')}" class="${INP} !h-auto py-gutter-md">${esc(v || '')}</textarea>`;

function seg(id, itens, ativo) {
  return `<div role="tablist" class="flex p-1 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high">${itens.map(([k, t]) =>
    `<button type="button" role="tab" aria-selected="${k === ativo}" data-a="${id}" data-v="${k}" class="flex-1 h-9 px-gutter-lg rounded-full font-label text-label-md transition ${k === ativo ? 'bg-light-surface dark:bg-dark-surface shadow-sm ' + PRI : TSV}">${esc(t)}</button>`).join('')}</div>`;
}

// capa de demanda (sem imagem real: gradiente + inicial da empresa)
function capa(d, cls = 'aspect-[16/9]') {
  const g = GRADS[d.id % GRADS.length];
  if (d.fotoExemplo) return `<div class="${cls} w-full relative overflow-hidden"><img src="${esc(d.fotoExemplo)}" alt="Imagem de referência de ${esc(d.nome)}" loading="lazy" class="w-full h-full object-cover"></div>`;
  return `<div class="${cls} w-full bg-gradient-to-br ${g} relative overflow-hidden text-white">
    <span class="absolute -right-3 -bottom-6 font-display font-extrabold text-[120px] leading-none opacity-20 select-none">${esc(iniciais(d.empresa ? d.empresa.nome : d.nome).slice(0, 1))}</span>
    <span class="absolute -left-8 -top-8 w-32 h-32 rounded-full bg-white/10"></span></div>`;
}

function cardDemanda(d) {
  const st = statusDe(d), meu = d.souResponsavel;
  const cand = meu && d.qtdCandidaturas ? `<span class="px-gutter-md py-1 rounded-full bg-gold text-black font-label text-label-sm">${plural(d.qtdCandidaturas, 'candidato', 'candidatos')}</span>` : '';
  return `<a href="#/demanda/${d.id}" class="${CARD} overflow-hidden flex flex-col h-full group transition hover:shadow-lg hover:-translate-y-0.5">
    <div class="relative">${capa(d)}
      <div class="absolute top-3 left-3 flex gap-gutter-xs">${badge(st)}${cand}</div>
      <span class="absolute bottom-3 right-3 px-gutter-md py-1 rounded-full bg-black/45 text-white backdrop-blur font-headline text-label-lg">${money(d.valor)}</span></div>
    <div class="p-gutter-lg flex flex-col gap-gutter-sm flex-1">
      <h3 class="font-headline text-title-md leading-snug line-clamp-2">${esc(d.nome)}</h3>
      <div class="flex items-center gap-gutter-sm min-w-0">${avatar(d.empresa.nome, d.empresa.fotoPerfil, 'w-5 h-5', 'text-[9px]')}<span class="font-body text-body-sm ${TSV} truncate">${esc(d.empresa.nome)}</span></div>
      <div class="mt-auto pt-gutter-sm flex items-center justify-between font-body text-body-sm ${TSV}">
        <span class="inline-flex items-center gap-1"><span class="text-title-md">${ic('schedule')}</span>${d.dias} dias · até ${dm(d.dataFim)}</span>
        <span class="inline-flex items-center gap-1"><span class="text-title-md">${ic('group')}</span>${d.qtdFreelancers}</span></div></div></a>`;
}

function cardTalento(f, compacto) {
  return `<a href="#/freelancer/${f.id}" class="${CARD} p-gutter-lg flex ${compacto ? 'items-center gap-gutter-md' : 'flex-col items-center text-center gap-gutter-sm'} transition hover:shadow-lg hover:-translate-y-0.5 h-full">
    ${avatarAnel(f.nome, f.fotoPerfil, compacto ? 'w-12 h-12' : 'w-16 h-16', !!f.videoPitch)}
    <div class="min-w-0 ${compacto ? 'flex-1' : ''}"><p class="font-headline text-title-md truncate">${esc(f.nome)}</p>
      <p class="font-body text-body-sm ${TSV} truncate">${esc(f.habilidades || f.cidade || 'Freelancer em Nova Lima')}</p></div>
    <span class="inline-flex items-center gap-1 px-gutter-md py-1 rounded-full bg-light-tertiary-container/60 dark:bg-dark-tertiary-container/50 font-label text-label-md ${GOLD} shrink-0"><span class="text-title-md">${ic('star_f')}</span>${score(f.score)}</span></a>`;
}

function kpi(rotulo, valor, icone, cor = PRI, href = '') {
  const tag = href ? 'a' : 'div';
  return `<${tag} ${href ? `href="${href}"` : ''} class="${CARD} p-gutter-md sm:p-gutter-lg flex flex-col sm:flex-row sm:items-center gap-gutter-sm sm:gap-gutter-md">
    <span class="w-11 h-11 rounded-full bg-light-surface-container dark:bg-dark-surface-container-high flex items-center justify-center text-headline-md ${cor}">${ic(icone)}</span>
    <div class="min-w-0"><p class="font-headline text-headline-md leading-none tabular-nums">${esc(valor)}</p><p class="font-body text-body-sm ${TSV} truncate mt-1">${esc(rotulo)}</p></div></${tag}>`;
}

// ------------------------------------------------------------------ layout
function itensNav(u) {
  if (u.tipo === 'ADMIN') return [['#/admin', 'Painel', 'dashboard'], ['#/admin/denuncias', 'Denúncias', 'flag'], ['#/admin/contas', 'Contas', 'group'], ['#/admin/cofre', 'Cofre', 'talentus_vault'], ['#/admin/squad', 'Modo Squad', 'verified'], ['#/config', 'Configurações', 'settings']];
  return [['#/', 'Início', 'home'], ['#/explorar', 'Explorar', 'explore'], ['#/atividade', 'Atividade', u.tipo === 'EMPRESA' ? 'work' : 'bolt'], ['#/mensagens', 'Mensagens', 'chat_bubble'], ['#/notificacoes', 'Notificações', 'notifications'], ['#/perfil', 'Perfil', 'person']];
}
function ativo(h, alvo) {
  const r = h.split('?')[0];
  if (alvo === '#/') return r === '#/' || r === '';
  if (alvo === '#/perfil') return r === '#/perfil' || r === '#/editar-perfil' || r.startsWith('#/config');
  if (alvo === '#/explorar') return r.startsWith('#/explorar') || r.startsWith('#/demanda') || r.startsWith('#/freelancer') || r.startsWith('#/empresa');
  if (alvo === '#/admin') return r === '#/admin' || r.startsWith('#/admin/');
  return r === alvo || r.startsWith(alvo + '/');
}

function layoutHtml(titulo, conteudo, o = {}) {
  const u = S.user, emp = u.tipo === 'EMPRESA', adm = u.tipo === 'ADMIN';
  const h = location.hash || '#/';
  const nav = itensNav(u);
  const badgeN = (href) => (href === '#/notificacoes' ? `<span data-notif="1" class="${S.notif > 0 ? '' : 'hidden '}ml-auto min-w-[20px] h-5 px-1.5 rounded-full bg-brand-magenta text-white font-label text-label-sm flex items-center justify-center">${S.notif > 99 ? '99+' : S.notif}</span>` : '');
  const side = ([href, t, i]) => {
    const a = ativo(h, href);
    return `<a href="${href}" ${a ? 'aria-current="page"' : ''} class="flex items-center gap-gutter-md px-gutter-lg h-12 rounded-full font-label text-label-lg transition ${a ? 'bg-light-primary-container text-light-on-primary-container dark:bg-dark-primary-container dark:text-dark-on-primary-container' : TSV + ' hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high'}">
      <span class="text-[22px]">${ic(a ? i + '_f' in (window.ICONES || {}) ? i + '_f' : i : i)}</span><span>${t}</span>${badgeN(href)}</a>`;
  };
  const mobItens = adm ? nav.slice(0, 4) : (emp
    ? [['#/', 'Início', 'home'], ['#/explorar', 'Explorar', 'explore'], ['#/nova', '', 'add'], ['#/mensagens', 'Chat', 'chat_bubble'], ['#/perfil', 'Perfil', 'person']]
    : [['#/', 'Início', 'home'], ['#/explorar', 'Explorar', 'explore'], ['#/atividade', 'Atividade', 'bolt'], ['#/mensagens', 'Chat', 'chat_bubble'], ['#/perfil', 'Perfil', 'person']]);
  const mob = ([href, t, i]) => {
    if (i === 'add') return `<a href="${href}" aria-label="Nova demanda" class="flex items-center justify-center"><span class="w-12 h-12 rounded-full bg-brand-purple text-white flex items-center justify-center text-[26px] shadow-lg">${ic('add')}</span></a>`;
    const a = ativo(h, href);
    return `<a href="${href}" class="flex flex-col items-center justify-center gap-0.5 ${a ? PRI : TSV}"><span class="text-[24px]">${ic(a && (i + '_f') in window.ICONES ? i + '_f' : i)}</span><span class="font-label text-label-sm">${t}</span></a>`;
  };
  const cta = adm ? '' : (emp
    ? `<a href="#/nova" class="${BTN} w-full">${ic('add', 'text-title-lg')}Nova demanda</a>`
    : `<a href="#/explorar" class="${BTN} w-full">${ic('search', 'text-title-lg')}Buscar demandas</a>`);
  const cartao = `<a href="${adm ? '#/config' : '#/perfil'}" class="flex items-center gap-gutter-md p-gutter-md rounded-lg hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high transition">
      ${avatar(u.nome, u.fotoPerfil, 'w-12 h-12', 'text-label-lg')}
      <div class="min-w-0"><p class="font-headline text-title-md truncate">${esc(u.nome)}</p><p class="font-body text-body-sm ${TSV} truncate">${adm ? 'Administrador' : emp ? 'Empresa · ver perfil' : 'Freelancer · ver perfil'}</p></div></a>`;
  const atalhos = adm ? '' : `<div class="flex flex-col gap-gutter-xs pt-gutter-md border-t ${BORD.split(' ').slice(1).join(' ')}">
      <p class="px-gutter-lg font-label text-label-sm uppercase tracking-wide ${TSV}">Atalhos</p>
      ${emp ? `<a href="#/atividade" class="flex items-center gap-gutter-md px-gutter-lg h-10 rounded-full font-body text-body-md ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high"><span class="text-title-lg">${ic('how_to_reg')}</span>Candidaturas recebidas</a>`
        : `<a href="#/atividade" class="flex items-center gap-gutter-md px-gutter-lg h-10 rounded-full font-body text-body-md ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high"><span class="text-title-lg">${ic('how_to_reg')}</span>Minhas candidaturas</a>`}
      <a href="#/explorar?aba=talentos" class="flex items-center gap-gutter-md px-gutter-lg h-10 rounded-full font-body text-body-md ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high"><span class="text-title-lg">${ic('verified')}</span>Ranking Score NL</a></div>`;
  const busca = adm ? '' : `<form data-form="busca-topo" class="hidden md:flex flex-1 max-w-md"><label class="relative w-full"><span class="absolute left-4 top-1/2 -translate-y-1/2 text-title-lg ${TSV}">${ic('search')}</span>
      <input name="q" placeholder="Buscar empresas, demandas ou talentos" aria-label="Buscar" class="w-full h-11 pl-11 pr-gutter-lg rounded-full bg-light-surface-container dark:bg-dark-surface-container-high text-body-md focus:outline-none focus:ring-2 focus:ring-brand-purple/60"></label></form>`;
  const sino = adm ? '' : `<a href="#/notificacoes" aria-label="Notificações" class="relative w-11 h-11 rounded-full inline-flex items-center justify-center text-[24px] hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high lg:hidden">${ic('notifications')}<span data-notif="curto" class="${S.notif > 0 ? '' : 'hidden '}absolute top-1.5 right-1.5 min-w-[18px] h-[18px] px-1 rounded-full bg-brand-magenta text-white font-label text-[10px] flex items-center justify-center">${S.notif > 9 ? '9+' : S.notif}</span></a>`;
  return `<div class="min-h-screen flex">
  <aside class="hidden lg:flex w-[280px] shrink-0 h-screen sticky top-0 flex-col justify-between p-gutter-lg gap-gutter-lg bg-light-surface dark:bg-dark-surface border-r ${BORD.split(' ').slice(1).join(' ')}">
    <div class="flex flex-col gap-gutter-lg min-h-0">
      <a href="${adm ? '#/admin' : '#/'}" class="flex items-center gap-gutter-sm px-gutter-sm">${logoHtml('w-10 h-10')}<span class="font-display font-bold text-headline-md tracking-tight">Talentus</span></a>
      ${cartao}
      <nav class="flex flex-col gap-gutter-xs" aria-label="Principal">${nav.map(side).join('')}</nav>
      ${atalhos}
    </div>
    <div class="flex flex-col gap-gutter-md">${cta}
      <div class="flex items-center justify-between px-gutter-sm font-body text-body-sm ${TSV}"><span>Nova Lima · MG</span>
        <button data-a="sair" class="inline-flex items-center gap-1 hover:text-light-error"><span class="text-title-md">${ic('logout')}</span>Sair</button></div></div>
  </aside>
  <div class="flex-1 min-w-0 flex flex-col">
    <header class="sticky top-0 z-20 h-16 px-gutter-lg lg:px-gutter-xl bg-light-background/85 dark:bg-dark-background/85 backdrop-blur border-b ${BORD.split(' ').slice(1).join(' ')} flex items-center justify-between gap-gutter-md">
      <div class="flex items-center gap-gutter-md min-w-0">
        ${o.voltar ? `<button data-a="voltar" aria-label="Voltar" class="w-10 h-10 -ml-2 rounded-full inline-flex items-center justify-center text-[24px] hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high">${ic('arrow_back')}</button>`
    : `<a href="${adm ? '#/admin' : '#/'}" class="lg:hidden flex items-center gap-gutter-sm">${logoHtml('w-9 h-9')}</a>`}
        <h1 class="font-headline text-title-lg lg:text-headline-md truncate ${o.voltar ? '' : 'lg:block'}">${esc(titulo)}</h1></div>
      ${busca}
      <div class="flex items-center gap-gutter-xs shrink-0">${o.acao || ''}${sino}
        <a href="${adm ? '#/config' : '#/perfil'}" class="lg:hidden ml-1" aria-label="Perfil">${avatar(u.nome, u.fotoPerfil, 'w-9 h-9')}</a></div>
    </header>
    <main class="flex-1 w-full mx-auto ${o.estreito ? 'max-w-3xl' : 'max-w-none'} ${o.cheio ? 'p-0 lg:px-gutter-xl lg:py-gutter-lg' : 'px-gutter-lg lg:px-gutter-xl py-gutter-lg lg:py-gutter-xl pb-28 lg:pb-gutter-xl'} entrar">${conteudo}</main>
  </div>
  ${o.semNav ? '' : `<nav class="lg:hidden fixed bottom-0 inset-x-0 z-30 h-[64px] pb-[env(safe-area-inset-bottom)] bg-light-surface/95 dark:bg-dark-surface/95 backdrop-blur border-t ${BORD.split(' ').slice(1).join(' ')} grid items-center" style="grid-template-columns:repeat(${mobItens.length},1fr)" aria-label="Principal">${mobItens.map(mob).join('')}</nav>`}</div>`;
}

// ------------------------------------------------------------------ modal / folha inferior
function modal(titulo, corpo) {
  $('#modal').innerHTML = `<div class="fixed inset-0 z-40 bg-black/55 backdrop-blur-sm flex items-end sm:items-center justify-center" data-a="modal-fora">
    <div role="dialog" aria-modal="true" aria-label="${esc(titulo)}" class="entrar w-full sm:max-w-md bg-light-surface dark:bg-dark-surface rounded-t-xl sm:rounded-xl p-gutter-xl pb-gutter-xl flex flex-col gap-gutter-lg max-h-[92vh] overflow-y-auto shadow-2xl">
      <div class="flex items-center justify-between"><h3 class="font-headline text-title-lg">${esc(titulo)}</h3><button data-a="modal-fechar" aria-label="Fechar" class="w-9 h-9 rounded-full inline-flex items-center justify-center text-[22px] ${TSV} hover:bg-light-surface-container dark:hover:bg-dark-surface-container-high">${ic('close')}</button></div>${corpo}</div></div>`;
  const i = $('#modal input, #modal textarea, #modal select'); if (i) i.focus();
}
const fecharModal = () => { $('#modal').innerHTML = ''; };
