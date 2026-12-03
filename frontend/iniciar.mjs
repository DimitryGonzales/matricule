import { spawn } from 'node:child_process'
import { createRequire } from 'node:module'
import { createServer } from 'node:net'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'

const raiz = fileURLToPath(new URL('../', import.meta.url))
const frontend = fileURLToPath(new URL('./', import.meta.url))
const vite = join(dirname(createRequire(import.meta.url).resolve('vite/package.json')), 'bin', 'vite.js')
const windows = process.platform === 'win32'
const hostApi = '127.0.0.1'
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

function iniciar(nome, executavel, argumentos, cwd, env, shell = false) {
  const processo = spawn(executavel, argumentos, { cwd, env, stdio: 'inherit', detached: !windows, shell })
  processos.push(processo)
  processo.on('error', () => {
    console.error('Não foi possível iniciar ' + nome + '.')
    encerrar(1)
  })
  processo.on('exit', codigo => encerrar(codigo ?? 1))
}

function verificarPorta(porta) {
  return new Promise((resolve, reject) => {
    const servidor = createServer()
    servidor.once('error', reject)
    servidor.listen(porta, hostApi, () => {
      const disponivel = servidor.address().port
      servidor.close(erro => erro ? reject(erro) : resolve(disponivel))
    })
  })
}

async function portaDaApi() {
  const configurada = process.env.SERVER_PORT
  const porta = configurada === undefined ? 8080 : Number(configurada)
  if (!Number.isInteger(porta) || porta < 0 || porta > 65535 || configurada?.trim() === '') {
    throw new Error('Defina SERVER_PORT com um número entre 0 e 65535.')
  }
  try {
    return await verificarPorta(porta)
  } catch (erro) {
    if (erro.code !== 'EADDRINUSE') throw erro
    if (configurada !== undefined) {
      throw new Error(`A porta ${porta} já está em uso. Defina outra SERVER_PORT ou execute sem essa variável.`)
    }
    const alternativa = await verificarPorta(0)
    console.log(`A porta 8080 já está em uso. A API vai usar a porta ${alternativa}.`)
    return alternativa
  }
}

process.on('SIGINT', () => encerrar(130))
process.on('SIGTERM', () => encerrar(143))

try {
  const porta = await portaDaApi()
  if (!encerrando) {
    iniciar('a API', windows ? 'mvn.cmd' : 'mvn', ['spring-boot:run'], raiz, {
      ...process.env, SERVER_ADDRESS: hostApi, SERVER_PORT: String(porta),
    }, windows)
    iniciar('o Vite', process.execPath, [vite, '--strictPort', ...process.argv.slice(2)], frontend, {
      ...process.env, BACKEND_URL: `http://${hostApi}:${porta}`,
    })
  }
} catch (erro) {
  console.error(erro.message)
  encerrar(1)
}
