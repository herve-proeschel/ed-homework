import { existsSync } from 'node:fs'
import { spawn, spawnSync } from 'node:child_process'
import path from 'node:path'
import process from 'node:process'
import { fileURLToPath } from 'node:url'

const projectRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const sdkRoot = process.env.ANDROID_SDK_ROOT
  || process.env.ANDROID_HOME
  || (process.platform === 'win32' && process.env.LOCALAPPDATA
    ? path.join(process.env.LOCALAPPDATA, 'Android', 'Sdk')
    : path.join(process.env.HOME || '', 'Android', 'Sdk'))
const executableSuffix = process.platform === 'win32' ? '.exe' : ''
const packageName = 'eu.proeschel.ed.homework.debug'
const activityName = `${packageName}/eu.proeschel.ed.homework.nativeapp.MainActivity`
const defaultApkPath = path.join(
  projectRoot,
  'android',
  'native',
  'build',
  'outputs',
  'apk',
  'debug',
  'app-debug.apk',
)

function sdkExecutable(directory, name) {
  const executable = path.join(sdkRoot, directory, `${name}${executableSuffix}`)
  if (!existsSync(executable)) {
    throw new Error(
      `Executable Android SDK introuvable: ${executable}. `
        + 'Definissez ANDROID_SDK_ROOT ou ANDROID_HOME si le SDK est installe ailleurs.',
    )
  }
  return executable
}

function execute(command, args, options = {}) {
  const result = spawnSync(command, args, {
    cwd: projectRoot,
    encoding: 'utf8',
    stdio: options.capture ? ['ignore', 'pipe', 'pipe'] : 'inherit',
    timeout: options.timeout,
  })

  if (result.error) {
    throw new Error(`Impossible d'executer ${command}: ${result.error.message}`)
  }
  if (result.status !== 0) {
    const details = options.capture
      ? `${result.stdout || ''}${result.stderr || ''}`.trim()
      : ''
    throw new Error(
      `${command} ${args.join(' ')} a echoue`
        + (details ? `:\n${details}` : '.'),
    )
  }
  return result
}

function listAvds(emulatorPath) {
  const result = execute(emulatorPath, ['-list-avds'], { capture: true })
  return result.stdout
    .split(/\r?\n/)
    .map((name) => name.trim())
    .filter(Boolean)
}

async function waitForBoot(adbPath) {
  execute(adbPath, ['wait-for-device'], { timeout: 120000 })

  for (let attempt = 0; attempt < 60; attempt += 1) {
    const result = execute(adbPath, ['shell', 'getprop', 'sys.boot_completed'], {
      capture: true,
      timeout: 10000,
    })
    if (result.stdout.trim() === '1') {
      return
    }
    await new Promise((resolve) => setTimeout(resolve, 2000))
  }

  throw new Error('L\'emulateur est connecte mais n\'a pas termine son demarrage dans les 2 minutes.')
}

function printUsage() {
  console.log(`Usage:
  npm run android:emulator:list
  npm run android:emulator:start -- [nom-avd]
  npm run android:emulator:install -- [chemin-vers-apk]

Le SDK est recherche dans ANDROID_SDK_ROOT, ANDROID_HOME, puis dans le
dossier Android/Sdk du profil utilisateur.`)
}

async function main() {
  const [command, argument] = process.argv.slice(2)
  const emulatorPath = sdkExecutable('emulator', 'emulator')

  if (command === 'list') {
    const avds = listAvds(emulatorPath)
    if (avds.length === 0) {
      throw new Error('Aucun AVD disponible. Creez un appareil virtuel avec Android Studio ou sdkmanager.')
    }
    console.log(avds.join('\n'))
    return
  }

  if (command === 'start') {
    const avds = listAvds(emulatorPath)
    const avdName = argument || avds[0]
    if (!avdName) {
      throw new Error('Aucun AVD disponible. Utilisez android:emulator:list ou indiquez un nom d\'AVD.')
    }
    if (!avds.includes(avdName)) {
      throw new Error(`AVD inconnu: ${avdName}. Utilisez android:emulator:list pour voir les noms disponibles.`)
    }

    const emulator = spawn(emulatorPath, ['-avd', avdName], {
      cwd: projectRoot,
      detached: true,
      stdio: 'ignore',
      windowsHide: false,
    })
    emulator.unref()
    console.log(`Emulateur ${avdName} lance.`)
    return
  }

  if (command === 'install') {
    const adbPath = sdkExecutable('platform-tools', 'adb')
    const apkPath = path.resolve(projectRoot, argument || defaultApkPath)
    if (!existsSync(apkPath)) {
      throw new Error(
        `APK introuvable: ${apkPath}. Lancez d'abord npm run android:debug.`,
      )
    }

    await waitForBoot(adbPath)
    execute(adbPath, ['install', '-r', apkPath])
    execute(adbPath, ['shell', 'am', 'force-stop', packageName])
    execute(adbPath, ['shell', 'am', 'start', '-n', activityName])
    console.log(`APK installee et application lancee: ${apkPath}`)
    return
  }

  printUsage()
  throw new Error('Commande inconnue.')
}

main().catch((error) => {
  console.error(`Erreur: ${error.message}`)
  process.exitCode = 1
})
