import { spawn } from 'node:child_process'
import { createRequire } from 'node:module'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const raiz = fileURLToPath(new URL('../', import.meta.url))
const frontend = fileURLToPath(new URL('./', import.meta.url))
const vite = join(dirname(createRequire(import.meta.url).resolve('vite/package.json')), 'bin', 'vite.js')
const windows = process.platform === 'win32'
const processos = []
let encerrando = false

function encerrar(codigo) {
  if (encerrando) return
  encerrando = true
  process.exitCode = codigo
  for (const processo of processos) {
    if (!processo.pid) continue
    try {
      if (windows) {
        spawn('taskkill', ['/pid', String(processo.pid), '/t', '/f'], { stdio: 'ignore' })
          .on('error', () => processo.kill())
      } else {
        process.kill(-processo.pid, 'SIGTERM')
      }
    } catch (erro) {
      if (erro.code !== 'ESRCH') throw erro
    }
  }
}

function iniciar(nome, executavel, argumentos, cwd, shell = false) {
  const processo = spawn(executavel, argumentos, { cwd, stdio: 'inherit', detached: !windows, shell })
  processos.push(processo)
  processo.on('error', () => {
    console.error('Não foi possível iniciar ' + nome + '.')
    encerrar(1)
  })
  processo.on('exit', codigo => encerrar(codigo ?? 1))
}

process.on('SIGINT', () => encerrar(130))
process.on('SIGTERM', () => encerrar(143))

iniciar('a API', windows ? 'mvn.cmd' : 'mvn', ['spring-boot:run'], raiz, windows)
iniciar('o Vite', process.execPath, [vite, '--strictPort', ...process.argv.slice(2)], frontend)
