'use strict';
// Uso: node scripts/run.js [servidor | testar-conexao | seed | admin-criar | auto-teste]
const path = require('path');
const { spawn } = require('child_process');
const { raiz, sep, exe } = require('./comum');
const { compilar } = require('./build');

(async () => {
  const modo = process.argv[2] || 'servidor';
  // Os testes unitários não precisam de conexão/driver JDBC.
  await compilar({ exigirDriver: modo !== 'auto-teste' });
  const args = [
    '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-Dsun.stdout.encoding=UTF-8',
    '-cp', `out${sep}lib${path.sep}*`,
    'br.com.talentus.Main', modo,
  ];
  const filho = spawn(exe('java'), args, { cwd: raiz, stdio: 'inherit' });
  const encerrar = () => filho.kill('SIGTERM');
  process.on('SIGINT', encerrar);
  process.on('SIGTERM', encerrar);
  filho.on('exit', (codigo) => process.exit(codigo === null ? 0 : codigo));
})();
