'use strict';
// Compila src/**/*.java com o javac do JDK (sem Maven/Gradle) para a pasta out/.
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const { raiz, sep, exe, exigirJdk, listarJava, jarsEmLib } = require('./comum');
const { garantir } = require('./baixar-libs');

async function compilar({ forcar = false, exigirDriver = true } = {}) {
  exigirJdk();
  if (exigirDriver && !(await garantir())) process.exit(1);

  const fontes = listarJava(path.join(raiz, 'src'));
  const out = path.join(raiz, 'out');
  const marca = path.join(out, '.compilado');
  const maisNovo = Math.max(...fontes.map((f) => fs.statSync(f).mtimeMs),
    ...jarsEmLib().map((j) => fs.statSync(path.join(raiz, 'lib', j)).mtimeMs));
  if (!forcar && fs.existsSync(marca) && fs.statSync(marca).mtimeMs >= maisNovo) return; // já atualizado

  fs.rmSync(out, { recursive: true, force: true });
  fs.mkdirSync(out, { recursive: true });
  const lista = path.join(out, '.fontes.txt');
  fs.writeFileSync(lista, fontes.map((f) => `"${f.replace(/\\/g, '/')}"`).join('\n'));

  console.log(`[Talentus] Compilando ${fontes.length} arquivos Java...`);
  const r = spawnSync(exe('javac'), ['-encoding', 'UTF-8', '-cp', `lib${path.sep}*`, '-d', 'out', `@${path.join('out', '.fontes.txt')}`],
    { cwd: raiz, stdio: 'inherit' });
  if (r.status !== 0) {
    console.error('[Talentus] Falha na compilação.');
    process.exit(r.status || 1);
  }
  fs.writeFileSync(marca, String(Date.now()));
  console.log('[Talentus] Compilação concluída.');
}

module.exports = { compilar };

if (require.main === module) {
  // Compilar não exige o Connector/J; ele só é necessário em tempo de execução.
  compilar({ forcar: true, exigirDriver: false });
}
