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
  return false
}
function isTrial(title) {
  return /beta|alpha|preview|prueba|fast|debug|(?:^|[. _-])rc\d*/i.test(title)
}
function mergeBuilds(rows, releases) {
  const combined = [...rows]
  for (const release of releases) {
    const tag = release.tag_name
    if (release.draft || !/^v?\d+\.\d+\.\d+([.-][\w.-]+)?$/.test(tag)) continue
    const version = 'v' + tag.replace(/^v/,'')
    const files = release.assets.map(a => a.browser_download_url).filter(url => trusted(url) && /\.apk$/i.test(url))
    if (!files.length) continue
    const test = release.prerelease || isTrial([tag,...files.map(url=>url.split('/').pop())].join(' '))
    const sameVersion = r => r.title.split(' ')[0] === version
    if (combined.some(r => files.every(url => r.files.includes(url)) ||
      (sameVersion(r) && r.files.length && isTrial(r.title) === test))) continue
    const build = {title:version + (test ? ' · Prueba' : ''), files, notes:release.name || '', source:website + '/tree/' + tag}
    const index = combined.findIndex(r => newer(version,r.title) ||
      (!test && isTrial(r.title) && !newer(r.title,version)))
    combined.splice(index === -1 ? combined.length : index,0,build)
  }
  return combined
}
const fallback = android + "\n" + [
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
let table = parseTable(fallback), published = []
function renderDownloads() {
  const builds = mergeBuilds(table,published)
  const current = builds.find(b => b.files.length)
  const trial = isTrial(current.title)
  const version = current.title.split(' ')[0]
  document.querySelector('[data-version]').textContent = version
  document.querySelector('[data-channel]').textContent = trial ? 'Versión de prueba' : 'Última versión'
  const warning = version === 'v0.8.0' && trial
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
  for (const build of builds) {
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
  element('strong',current.title,choices)
  element('p',warning,choices)
  if (current.files.length>1) element('p','Elige ARM64 para móviles recientes o la universal si tienes dudas. Instala solo una.',choices)
  buttons(current,choices)
}
async function refreshDownloads() {
  const fetchFresh = url => fetch(url,{cache:'no-cache'}).then(response => {
    if (!response.ok) throw Error(response.status)
    return response
  })
  const [readme, releases] = await Promise.allSettled([
    fetchFresh(raw+'main/README.md').then(r=>r.text()),
    fetchFresh('https://api.github.com/repos/'+repo+'/releases?per_page=30').then(r=>r.json())
  ])
  if(readme.status==='fulfilled'){
    const rows = parseTable(readme.value)
    if(rows.some(b => b.files.length)) table = rows
    const deb = readme.value.match(/\]\((https:\/\/[^)]+\.deb)\)/)?.[1]
    if(deb && trusted(deb)){
      document.querySelector('#linux').href = deb
      document.querySelector('#desktopVersion').textContent = deb.match(/\d+\.\d+\.\d+/)?.[0] || ''
    }
  }
  if(Array.isArray(releases.value)) published = releases.value
  renderDownloads()
}
