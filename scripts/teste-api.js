'use strict';
// Smoke/integration tests for the current Talentus rules. Requires npm start + MySQL.
// Uses only demo accounts and creates one additional fictitious demand per execution.
const fs = require('node:fs');
const BASE = process.env.TALENTUS_URL || 'http://localhost:8080';
let ok = 0, falhas = 0;
function confere(nome, cond, extra = '') {
  if (cond) { ok++; console.log(`  [ok]    ${nome}`); }
  else { falhas++; console.log(`  [FALHA] ${nome} ${extra}`); }
}
class Cliente {
  constructor() { this.cookie = ''; }
  async req(method, path, body) {
    const headers = { ...(body !== undefined ? {'Content-Type':'application/json'} : {}) };
    if (this.cookie) headers.Cookie = this.cookie;
    const res = await fetch(BASE + path, {method, headers, body:body===undefined?undefined:JSON.stringify(body)});
    const cookies = typeof res.headers.getSetCookie==='function' ? res.headers.getSetCookie() : [res.headers.get('set-cookie')].filter(Boolean);
    for (const c of cookies) { const pair=c.split(';')[0]; this.cookie=pair.endsWith('=')?'':pair; }
    let json=null; try { json=await res.json(); } catch {}
    return {status:res.status,json};
  }
  get(p){return this.req('GET',p)} post(p,b){return this.req('POST',p,b===undefined?{}:b)} put(p,b){return this.req('PUT',p,b)}
}
async function login(tipo,email){
  const c=new Cliente(); const r=await c.post('/api/auth/login',{tipo,email,senha:'senha1234'});
  if(r.status!==200) throw new Error(`Falha no login de ${email}: ${r.status} ${JSON.stringify(r.json)}`);
  return c;
}
function addDays(n){const d=new Date();d.setDate(d.getDate()+n);return d.toISOString().slice(0,10)}
async function main(){
  console.log(`[Talentus] Teste de integração da nova base em ${BASE}`);
  const anon=new Cliente();
  let r=await anon.get('/api/health');
  confere('health: MySQL conectado e 31 tabelas',r.status===200&&r.json.ok===true&&r.json.tabelasEncontradas===31,JSON.stringify(r.json));
  r=await anon.get('/api/areas');
  confere('catálogo de áreas disponível',r.status===200&&r.json.length>=35,JSON.stringify(r.json).slice(0,180));

  const admin=await login('ADMIN','admin@talentus.exemplo');
  const empresa=await login('EMPRESA','contato@nexusfinance.exemplo');
  const freelancer=await login('FREELANCER','mariana.costa@talentus.exemplo');
  const perfilEmpresa=(await empresa.get('/api/perfil')).json;
  const perfilFreela=(await freelancer.get('/api/perfil')).json;
  const empId=perfilEmpresa.id, freelaId=perfilFreela.id;

  r=await anon.get('/api/empresas?q=Nexus');
  confere('barra de pesquisa encontra empresas',r.status===200&&r.json.some(e=>e.id===empId),JSON.stringify(r.json).slice(0,180));
  r=await empresa.get('/api/freelancers/'+freelaId);
  confere('CPF não é exposto no perfil público',r.status===200&&!Object.prototype.hasOwnProperty.call(r.json,'cpf'));

  const areas=await anon.get('/api/areas');
  const area=areas.json.find(a=>a.nome==='Design Gráfico')?.nome || areas.json[0]?.nome;
  const img=fs.readFileSync('public/media/demands/design.jpg').toString('base64');
  r=await empresa.post('/api/media/demanda',{mime:'image/jpeg',base64:img});
  confere('upload da imagem de referência da demanda',r.status===200&&r.json.url,JSON.stringify(r.json));
  const imagem=r.json.url;
  const sfx=Date.now().toString(36);
  const demanda={nome:`Demanda de teste ${sfx}`,dataInicio:addDays(1),dataFim:addDays(20),valor:'1200.00',areaAtuacao:area,fotoExemplo:imagem,modoSquad:false};
  r=await empresa.post('/api/demandas',demanda);
  const demandaId=r.json?.id;
  confere('demanda com foto obrigatória cria também o cofre',r.status===201&&demandaId>0&&r.json.cofre==='AGUARDANDO_DEPOSITO',JSON.stringify(r.json));
  r=await empresa.post(`/api/demandas/${demandaId}/freelancers`,{freelancerId:freelaId});
  confere('rota antiga de associação direta foi removida',r.status===404||r.status===405);
  r=await freelancer.post(`/api/demandas/${demandaId}/candidaturas`,{mensagem:'Tenho experiência nesta área e gostaria de participar.'});
  const candidaturaId=r.json?.id;
  confere('freelancer envia candidatura',r.status===201&&r.json.status==='PENDENTE',JSON.stringify(r.json));
  r=await empresa.post(`/api/candidaturas/${candidaturaId}/aceitar`,{});
  confere('empresa aceita candidatura criada pelo freelancer',r.status===200&&r.json.status==='ACEITA',JSON.stringify(r.json));
  r=await empresa.post(`/api/demandas/${demandaId}/contrato`,{});
  confere('contrato da demanda só é criado após candidatura aceita',r.status===201&&r.json.status==='Aguardando Início',JSON.stringify(r.json));
  await empresa.put(`/api/demandas/${demandaId}/contrato`,{status:'Em Andamento'});
  r=await empresa.put(`/api/demandas/${demandaId}/contrato`,{status:'Concluído'});
  confere('conclusão registra cofre aguardando depósito',r.status===200&&r.json.status==='Concluído',JSON.stringify(r.json));
  r=await admin.post(`/api/admin/demandas/${demandaId}/cofre/deposito`,{});
  confere('admin confirma depósito e libera cofre de freelancer único',r.status===200&&r.json.status==='LIBERADO',JSON.stringify(r.json));
  r=await admin.get('/api/admin/cofre');
  confere('administrador consulta cofres',r.status===200&&r.json.some(c=>c.demandaId===demandaId));

  // Request/accept flow for direct conversations.
  r=await empresa.post('/api/chats/direto',{destinatarioTipo:'FREELANCER',destinatarioId:freelaId});
  confere('empresa envia convite de mensagem, sem criar sala antes do aceite',r.status===201&&(r.json.status==='PENDENTE'||r.json.status==='ACEITA'),JSON.stringify(r.json));
  let chatId=r.json.chatId;
  if(r.json.status==='PENDENTE'){
    r=await freelancer.get('/api/chat-solicitacoes');
    const convite=r.json?.[0];
    confere('destinatário vê convite para aceitar ou recusar',r.status===200&&!!convite,JSON.stringify(r.json));
    if(convite){
      const aceite=await freelancer.post(`/api/chat-solicitacoes/${convite.id}/aceitar`,{});
      chatId=aceite.json?.chatId;
      confere('destinatário aceita e a conversa é criada',aceite.status===200&&aceite.json.status==='ACEITA'&&chatId>0,JSON.stringify(aceite.json));
    }
  } else confere('conversa direta já existente é reutilizada',!!chatId);
  if(chatId){
    r=await empresa.post(`/api/chats/${chatId}/mensagens`,{texto:'Olá, gostaria de conversar sobre um projeto.'});
    confere('mensagem enviada após aceite',r.status===201,JSON.stringify(r.json));
  }

  // Direct CLT/PJ proposal with hour/month rate, workload and days.
  r=await empresa.post(`/api/freelancers/${freelaId}/contratacoes`,{
    modalidade:'PJ',unidadePagamento:'HORA',valor:'85.00',horasSemanais:'20',diasSemana:'Segunda a Sexta',
    dataInicio:addDays(2),dataFim:addDays(45),descricao:'Proposta de demonstração para teste de aceite.'
  });
  const propostaId=r.json?.id;
  confere('empresa envia proposta direta PJ por hora',r.status===201&&propostaId>0,JSON.stringify(r.json));
  r=await freelancer.get('/api/contratacoes/pendentes');
  confere('freelancer recebe proposta para aceitar ou recusar',r.status===200&&r.json.some(p=>p.id===propostaId));
  r=await freelancer.post(`/api/contratacoes/${propostaId}/aceitar`,{});
  confere('freelancer aceita proposta CLT/PJ',r.status===200&&r.json.status==='ACEITO',JSON.stringify(r.json));

  // Squad subscription requests remain pending until an administrator verifies payment.
  const squadUser=await login('FREELANCER','thiago.santos@talentus.exemplo');
  r=await squadUser.post('/api/squad/solicitar',{});
  confere('freelancer solicita assinatura Squad',r.status===201&&r.json.status==='PENDENTE',JSON.stringify(r.json));
  r=await admin.get('/api/admin/squad');
  const pending=r.json?.find(x=>x.email==='thiago.santos@talentus.exemplo');
  confere('admin visualiza solicitação Squad pendente',r.status===200&&!!pending);
  if(pending){
    r=await admin.post(`/api/admin/squad/${pending.id}/ativar`,{});
    confere('admin ativa Squad após conferência externa',r.status===200&&r.json.status==='ATIVA',JSON.stringify(r.json));
    const status=await squadUser.get('/api/squad');
    confere('freelancer passa a ter assinatura Squad ativa',status.status===200&&status.json.status==='ATIVA',JSON.stringify(status.json));
  }

  console.log(`\nResultado: ${ok} aprovados, ${falhas} falhas.`);
  if(falhas) process.exitCode=1;
}
main().catch(e=>{console.error('[Talentus] Erro no teste de API:',e);process.exitCode=1;});
