'use strict';
// Utilitários compartilhados pelos scripts npm (somente módulos nativos do Node).
const path = require('path');
const fs = require('fs');
const { spawnSync } = require('child_process');

const raiz = path.resolve(__dirname, '..');
const sep = process.platform === 'win32' ? ';' : ':';

function exe(nome) {
  // usa JAVA_HOME/bin quando existir; senão confia no PATH
  if (process.env.JAVA_HOME) {
    const candidato = path.join(process.env.JAVA_HOME, 'bin', nome + (process.platform === 'win32' ? '.exe' : ''));
    if (fs.existsSync(candidato)) return candidato;
  }
  return nome;
}

function versaoJava() {
  const r = spawnSync(exe('javac'), ['-version'], { encoding: 'utf8' });
  if (r.error || r.status !== 0) return null;
  const m = /javac\s+(\d+)(?:\.(\d+))?/.exec((r.stdout || '') + (r.stderr || ''));
  if (!m) return null;
  return m[1] === '1' ? Number(m[2]) : Number(m[1]);
}

function exigirJdk() {
  const v = versaoJava();
  if (v === null) {
    console.error('\n[Talentus] JDK não encontrado (comando "javac").');
    console.error('           Instale o JDK 17 ou superior (recomendado 21/25) e abra um novo terminal.');
    console.error('           Download: https://adoptium.net\n');
    process.exit(1);
  }
  if (v < 17) {
    console.error(`\n[Talentus] JDK ${v} encontrado, mas é necessário JDK 17 ou superior.\n`);
    process.exit(1);
  }
  return v;
}

function listarJava(dir, acc = []) {
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name);
    if (e.isDirectory()) listarJava(p, acc);
    else if (e.name.endsWith('.java')) acc.push(p);
  }
  return acc;
}

function jarsEmLib() {
  const lib = path.join(raiz, 'lib');
  return fs.existsSync(lib) ? fs.readdirSync(lib).filter((f) => f.endsWith('.jar')) : [];
}

module.exports = { raiz, sep, exe, exigirJdk, listarJava, jarsEmLib };
