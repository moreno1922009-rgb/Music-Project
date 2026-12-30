// The README keeps the original distribution order, including builds without a release tag.
const repo = 'moreno1922009-rgb/Music-Project'
const website = 'https://github.com/' + repo
const raw = 'https://raw.githubusercontent.com/' + repo + '/refs/heads/'
const android = '## Descargas de Oceans para Android'
function trusted(url) {
  return url.startsWith(website + '/') || url.startsWith('https://raw.githubusercontent.com/' + repo + '/')
}
function parseTable(markdown) {
  const section = markdown.split(android)[1]?.split(/^## /m)[0] || ''
  const builds = []
  for (const row of section.split('\n')) {
    const cells = row.split('|').map(cell => cell.trim())
    const title = cells[1]?.replaceAll('*', '')
    if (!title?.match(/^v\d+\.\d+\.\d+/i) || !cells[3]) continue
    const links = [...cells[2].matchAll(/\[([^\]]+)\]\((https:\/\/[^)]+)\)/g)]
    const files = links.filter(link => trusted(link[2]) && link[2].endsWith('.apk')).map(link => link[2])
    const source = cells[3].match(/\]\((https:\/\/[^)]+)\)/)?.[1]
    builds.push({title, files, source: source && trusted(source) ? source : '',
      notes: cells[3].split('[')[0].trim(), artifact: links.some(link => link[2].includes('/actions/'))})
  }
  return builds
}
function newer(a,b) {
  const left = a.match(/\d+/g).slice(0,3).map(Number)
  const right = b.match(/\d+/g).slice(0,3).map(Number)
  for (let i=0; i<3; i++) if (left[i] !== right[i]) return left[i] > right[i]
  const revision = title => {
    const suffix = title.match(/^v?\d+\.\d+\.\d+[-.]b(\d+)(?:\.(\d+))?/i)
    return [Number(suffix?.[1] || 0), Number(suffix?.[2] || 0)]
  }
  const [aBeta, aPatch] = revision(a)
  const [bBeta, bPatch] = revision(b)
  const aTrial = isTrial(a), bTrial = isTrial(b)
  if (aTrial !== bTrial) return !aTrial
  return aBeta !== bBeta ? aBeta > bBeta : aPatch > bPatch
}
function isTrial(title) {
  return /beta|[-.]b\d+|alpha|preview|prueba|fast|debug|(?:^|[. _-])rc\d*/i.test(title)
}
function mergeBuilds(rows, releases) {
  const combined = [...rows]
  for (const release of releases) {
    const tag = release?.tag_name
    if (release?.draft || !/^v?\d+\.\d+\.\d+([.-][\w.-]+)?$/.test(tag || '') || !Array.isArray(release.assets)) continue
    const version = 'v' + tag.replace(/^v/i,'')
    const files = release.assets.map(a => a.browser_download_url).filter(url => trusted(url) && /\.apk$/i.test(url))
    if (!files.length) continue
    const test = release.prerelease || isTrial([tag,...files.map(url=>url.split('/').pop())].join(' '))
    const sameVersion = r => r.title.split(' ')[0].toLowerCase() === version.toLowerCase()
    if (combined.some(r => files.every(url => r.files.includes(url)) ||
      (sameVersion(r) && r.files.length && isTrial(r.title) === test))) continue
    const build = {title:version + (test ? ' · Prueba' : ''), files, notes:release.name || '', source:website + '/tree/' + tag}
    const index = combined.findIndex(r => newer(version,r.title) ||
      (!test && isTrial(r.title) && r.title.split('-')[0] === version))
    combined.splice(index === -1 ? combined.length : index,0,build)
  }
  return combined
}
const fallback = android + "\n" + [
  "| **v1.0.0 · Oceans** | [APK universal](https://github.com/moreno1922009-rgb/Music-Project/releases/download/v1.0.0/Oceans-1.0.0-universal.apk) | Versión oficial de producción: Pase, personalización, amigos, Together y recomendaciones mejoradas. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/832a80dbca217f9dbd129cd493de83830d0fd670) |",
  "| **v1.0.0-B2 · Oceans Prueba Cloud** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/42054c185738d4151e56a406949c7c6c901c8893/Oceans-Prueba-1.0.0-B2-universal.apk) | Horizonte con historial opcional, control remoto, salas, playlists colaborativas y mejoras del actualizador. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/0a46fd83353c02c26b7170de11c3afae16492fe3) |",
  "| **v1.0.0-B1 · Oceans Prueba Cloud** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/b5f5adead92b7c535e44941454c7391e09f33601/Oceans-Prueba-1.0.0-B1-universal.apk) | Horizonte con Pase, biblioteca en Supabase, mixes y temas por QR. Google requiere una cuenta de prueba autorizada. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/021eaefc0ccb4e0278490480f8547bd0355b5b43) |",
  "| **v0.9.0 · Oceans Prueba** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/e39a230d869ec9f6719a12e8944836ba20625467/Oceans-Prueba-0.9.0-universal.apk) | Oceans Flow opcional, recomendaciones locales, búsqueda ampliada, sesión privada e intro Perla. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/71791186c5d4ec189f930e76d5b7112b2852975d) |",
  "| **v0.8.0-B5 · Oceans Prueba** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/e49123779d2fe8789a47ad91130a0542b2105132/Oceans-Prueba-0.8.0-B5-universal.apk) | Intro de llenado, Inicio por bloques, Biblioteca en Portadas o Lista, seis minirreproductores y avisos de actualización. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/9edcc7f13e8387ae0a967c5451cec843eca5dcd8) |",
  "| **v0.8.0-B3.1 · Oceans Prueba** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/c12e764dcb996ef95d43339750290b5fc4f3e5b8/Oceans-Prueba-0.8.0-B3.1-universal.apk) | Centro de Personalización adaptable, carrusel 3D, vistas previas de color y letras y clics en estéreo configurables. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/a8e2a5365fcfbed32e937e335f7326ee6a2d06f8) |",
  "| **v0.8.0-B3 · Oceans Prueba** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/3401914a278a007aa7032e848b17c2bf65facea7/Oceans-Prueba-0.8.0-B3-universal.apk) | Coral, Surco, Abisal, Frecuencia, Verso y Prisma, más paletas claras y oscuras, y tarjetas de contacto para el equipo. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/2fb6a338b1c6ed7b771a091ddfbcd77397423311) |",
  "| **v0.8.0-B2 · Oceans Prueba** | [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/22473248370ea95a973e0b3a5d6f354dd8261558/Oceans-Prueba-0.8.0-B2-universal.apk) | Pase local, seis paletas claras, edición de playlists, cola, historial y ecualizador por bandas. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/31b62761b6b454c58d45af5b42623ecafd50033b) |",
  "| **v0.8.0 · Oceans Prueba** | [APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.8.0-prueba/Oceans-Prueba-v0.8.0-arm64.apk) · [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.8.0-prueba/Oceans-Prueba-v0.8.0-universal.apk) | Inicio con portadas deslizables, Biblioteca con filtros y orden A–Z, reproductor adaptable y mejoras de búsqueda y animaciones. [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/bd3b937c3cc7effbec46278489b0a13944f779f9) |",
  "| **v0.6.0 beta** | [Descargar APK firmadas (ARM64 y universal)](https://github.com/moreno1922009-rgb/Music-Project/actions/runs/49002071502/artifacts/16630698107) | Mejoras de migración, respaldo y restauración de biblioteca, letras, introducción e interfaz adaptable. Backend Supabase habilitado y firma estable verificada. Compilación beta para pruebas; ZIP temporal de Actions (requiere iniciar sesión). [Código compilado](https://github.com/moreno1922009-rgb/Music-Project/tree/96068691c2764b007903bab74fcff8be2e1d59d7) |",
  "| **v0.5.0 beta** | Sin descarga verificada | La beta distribuida puede mostrar la versión interna 0.4.0-beta.2. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/5f45cff08408c9b54a458dba22d98988de0f3af6) |",
  "| **v0.4.0 beta.1** | [APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.4.0-beta.1/Oceans-v0.4.0-beta.1-arm64-debug.apk) · [APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.4.0-beta.1/Oceans-v0.4.0-beta.1-universal-debug.apk) | Corrección de renderizado al abrir en tablet. ARM64 para Redmi Pad Pro. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/refs/tags/v0.4.0-beta.1) |",
  "| **v0.4.0 beta** | [Descargar APK universal](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.4.0-beta/Oceans-v0.4.0-beta-universal-debug.apk) | Teléfonos, tablets y Google TV. Incluye recomendaciones, paletas y Cuenta Oceans. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/refs/tags/v0.4.0-beta) |",
  "| **v0.3.0** | [Descargar APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.3.0/Oceans-v0.3.0-arm64-debug.apk) | Nueva barra adaptable con progreso interactivo. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/v0.3.0) |",
  "| **v0.2.0 · Detalles de interfaz** | [Descargar APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.2.0-interface-details/Oceans-v0.2.0-interfaz-detalles-arm64-debug.apk) | Revisión del rediseño. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/ded598b1ef0379d46fec61bac30984258234a9e4) |",
  "| **v0.2.0 · Tablet** | [Descargar APK ARM64](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.2.0/Oceans-v0.2.0-arm64-debug.apk) | Primera compilación de v0.2.0 con interfaz para tablet. [Código](https://github.com/moreno1922009-rgb/Music-Project/tree/8852726fdd633c19025099097c53f4492b1b0c3a) |",
  "| **v0.1.1** | [Descargar APK](https://raw.githubusercontent.com/moreno1922009-rgb/Music-Project/refs/heads/downloads/v0.1.1/Oceans-0.1.1-debug.apk) | Búsqueda en Audius con filtros y mejoras a la cola. [Notas de versión](https://github.com/moreno1922009-rgb/Music-Project/releases/tag/v0.1.1) |",
  "| **v0.1.0** | [Descargar APK](https://github.com/moreno1922009-rgb/Music-Project/releases/download/v0.1.0/Oceans-debug.apk) | Primera compilación: modo invitado, Audius y demo sin conexión. [Notas de versión](https://github.com/moreno1922009-rgb/Music-Project/releases/tag/v0.1.0) |"
].join("\n")
let table = parseTable(fallback), published = [], selection = null
function renderDownloads() {
  const builds = mergeBuilds(table,published)
  const newest = builds.find(b => b.files.length)
  const current = builds.find(b => b.title === selection) || newest
  const pickers = document.querySelectorAll('.build-picker select')
  for (const picker of pickers) {
    picker.replaceChildren(...builds.map(build => new Option(
      build.title + (build.files.length ? '' : ' · Sin APK directa'), build.title
    )))
    picker.value = current.title
    picker.onchange = () => {
      selection = picker.value
      renderDownloads()
    }
  }
  const trial = isTrial(newest.title)
  const version = newest.title.split(' ')[0]
  document.querySelector('[data-version]').textContent = version
  document.querySelector('[data-channel]').textContent = trial ? 'Versión de prueba' : 'Última versión'
  const warning = current.title.startsWith('v1.0.0 ')
    ? 'Android 7 o posterior · APK universal de producción. Si tienes Oceans Prueba (Fast), conserva esa instalación y exporta tu biblioteca: 1.0.0 se instala aparte.'
    : current.title.startsWith('v1.0.0-B2 ')
    ? 'Android 7 o posterior · Google requiere una cuenta de prueba autorizada. Desde B1, guarda una copia de tu biblioteca y abre la APK para actualizar. Si Android pide desinstalar, cancela.'
    : current.title.startsWith('v1.0.0-B1 ')
    ? 'Android 7 o posterior · Beta con Supabase. Google requiere una cuenta de prueba autorizada. Guarda una copia de tu biblioteca antes de instalar.'
    : current.title.startsWith('v0.9.0 ')
    ? 'Android 7 o posterior · Prueba pública con perfil local. Conserva tu copia de seguridad y cancela si Android pide desinstalar.'
    : current.title.startsWith('v0.8.0-B5 ')
    ? 'Android 7 o posterior · Probada como actualización de Oceans Prueba B3.1 en el emulador.'
    : current.title.startsWith('v0.8.0-B3.1 ')
    ? 'Android 7 o posterior · Centro de personalización adaptable. Puedes actualizar desde Oceans Prueba B3.'
    : current.title.startsWith('v0.8.0-B3 ')
    ? 'Android 7 o posterior · Temas nuevos y modo oscuro. Puedes actualizar desde Oceans Prueba B2.'
    : current.title.startsWith('v0.8.0-B2')
    ? 'Android 7 o posterior · Perfil local y Google simulado. Actualiza Oceans Prueba 0.8.0. Conserva la beta 0.5.0 y su copia ZIP.'
    : current.title.startsWith('v0.8.0 ') && isTrial(current.title)
    ? 'Modo invitado · Android 7 o posterior. Se instala aparte de la beta 0.5.0. Conserva la beta y el ZIP de tu biblioteca.'
    : 'Guarda una copia de tu biblioteca antes de instalar. Si Android pide desinstalar la versión anterior, cancela.'
  function element(tag, value, parent) {
    const node = document.createElement(tag)
    node.textContent = value
    parent.append(node)
    return node
  }
  function buttons(build, container) {
    for (const url of build.files) {
      const filename = url.split('/').pop()
      const label = /arm64/i.test(filename) ? 'APK ARM64' : /universal/i.test(filename) ? 'APK universal' : filename
      const link = element('a',label,container)
      link.className = 'pill' + (build === current && url === build.files[0] ? ' primary' : '')
      link.href = url
      link.prepend(icon('Download'))
    }
    if (!build.files.length) element('span',build.artifact ? 'Archivo temporal de GitHub' : 'Sin descarga verificada',container)
  }
  const latest = document.querySelector('#latest')
  const archive = document.querySelector('#archive')
  const choices = document.querySelector('#choices')
  latest.replaceChildren()
  archive.replaceChildren()
  choices.replaceChildren()
  for (const build of [current, ...builds.filter(b => b !== current)]) {
    const row = element('article','',build === current ? latest : archive)
    row.className = 'file'
    const info = element('div','',row)
    element('h3',build.title,info)
    element('p',build.notes,info)
    if (build.source) {
      const link=element('a',build.source.includes('/releases/') ? 'Notas de versión' : 'Código fuente',info)
      link.href = build.source
      link.append(icon('ArrowUpRight'))
    }
    buttons(build,element('div','',row))
  }
  element('p',warning,latest)
  element('p',current.notes,choices)
  if (current.source) {
    const source = element('a','Ver en GitHub ↗',choices)
    source.href = current.source
  }
  element('p',warning,choices)
  if (current.files.length>1) element('p','Elige ARM64 para móviles recientes o la universal si tienes dudas. Instala solo una.',choices)
  buttons(current,choices)
}
let refreshInFlight
let lastCheck = 0

function refreshDownloads() {
  if (refreshInFlight) return refreshInFlight
  lastCheck = Date.now()
  const fetchFresh = async (url, format) => {
    const response = await fetch(url, {cache:'no-cache', signal:AbortSignal.timeout(8000)})
    if (!response.ok) throw Error(response.status)
    return format === 'json' ? response.json() : response.text()
  }
  // Each source can update the page even when the other one is slow or unavailable.
  const readme = fetchFresh(raw+'main/README.md','text').then(markdown => {
    const rows = parseTable(markdown)
    if (rows.some(build => build.files.length)) {
      const missing = parseTable(fallback).filter(old => !rows.some(build => build.title === old.title))
      table = [...rows, ...missing].sort((a,b) => newer(a.title,b.title) ? -1 : newer(b.title,a.title) ? 1 : 0)
      renderDownloads()
    }
    const deb = markdown.match(/\]\((https:\/\/[^)]+\.deb)\)/)?.[1]
    if (deb && trusted(deb)) {
      document.querySelector('#linux').href = deb
      document.querySelector('#desktopVersion').textContent = deb.match(/\d+\.\d+\.\d+/)?.[0] || ''
    }
  })
  const releases = fetchFresh('https://api.github.com/repos/'+repo+'/releases?per_page=30','json').then(items => {
    if (Array.isArray(items)) {
      published = items
      renderDownloads()
    }
  })
  refreshInFlight = Promise.allSettled([readme, releases]).finally(() => { refreshInFlight = null })
  return refreshInFlight
}

const downloadRefreshMs = 5 * 60 * 1000
function refreshVisibleDownloads() {
  if (!document.hidden && Date.now() - lastCheck >= downloadRefreshMs) refreshDownloads()
}
document.addEventListener('visibilitychange', refreshVisibleDownloads)
setInterval(refreshVisibleDownloads, downloadRefreshMs)
