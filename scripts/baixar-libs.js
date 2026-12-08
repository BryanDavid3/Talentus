'use strict';
// Baixa o driver JDBC oficial do MySQL (Connector/J) para lib/ - uma única vez.
// Não usa Maven/Gradle: é só um download do .jar com verificação de integridade (SHA-1 publicado no Maven Central).
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { raiz, jarsEmLib } = require('./comum');

const VERSAO = '9.1.0';
const BASE = `https://repo1.maven.org/maven2/com/mysql/mysql-connector-j/${VERSAO}/mysql-connector-j-${VERSAO}.jar`;
const DESTINO = path.join(raiz, 'lib', `mysql-connector-j-${VERSAO}.jar`);

async function baixar(url) {
  const r = await fetch(url);
  if (!r.ok) throw new Error(`HTTP ${r.status} em ${url}`);
  return Buffer.from(await r.arrayBuffer());
}

async function garantir() {
  fs.mkdirSync(path.join(raiz, 'lib'), { recursive: true });
  if (jarsEmLib().some((j) => j.startsWith('mysql-connector'))) return true;

  console.log(`[Talentus] Baixando o driver JDBC do MySQL (Connector/J ${VERSAO})...`);
  try {
    const jar = await baixar(BASE);
    const esperado = (await baixar(BASE + '.sha1')).toString('utf8').trim().split(/\s+/)[0];
    const obtido = crypto.createHash('sha1').update(jar).digest('hex');
    if (esperado !== obtido) throw new Error('SHA-1 não confere - download corrompido');
    fs.writeFileSync(DESTINO, jar);
    console.log(`[Talentus] Driver salvo em lib/${path.basename(DESTINO)} (${(jar.length / 1024).toFixed(0)} KB, SHA-1 verificado).`);
    return true;
  } catch (e) {
    console.error(`\n[Talentus] Não foi possível baixar o driver automaticamente: ${e.message}`);
    console.error('           Baixe manualmente e coloque o arquivo na pasta lib/ do projeto:');
    console.error(`           ${BASE}\n`);
    return false;
  }
}

module.exports = { garantir };

if (require.main === module) {
  garantir().then((ok) => process.exit(ok ? 0 : 1));
}
