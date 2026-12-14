const $ = selector => document.querySelector(selector)
const all = selector => document.querySelectorAll(selector)
function icon(name){
  const el = document.createElement('i')
  el.dataset.icon = name
  el.setAttribute('aria-hidden','true')
  el.innerHTML = '<svg><use href="assets/icons.svg#'+name+'"/></svg>'
  return el
}
all('[data-icon]').forEach(el=>el.replaceWith(icon(el.dataset.icon)))
const audio = $('#audio')
const reduced = matchMedia('(prefers-reduced-motion: reduce)')
const secs = () => audio.duration || 36
const time = t => Math.floor(t/60)+':'+String(Math.floor(t%60)).padStart(2,'0')
const lines = ['♪ Instrumental ♪','La ciudad se apaga','Luces sobre el agua','Sigue encendida la marea','La luna dibuja el mar','Respiro al ritmo de las olas','El horizonte vuelve a brillar','Todo regresa en azul','♪ Instrumental ♪']
const styles = ['Default','Vintage','Escenario','Pulso']
let style = 0, countdown=false, toastTimer
function toast(message){
  $('#toast').textContent = message
  clearTimeout(toastTimer)
  toastTimer=setTimeout(()=>$('#toast').textContent='',2200)
}
function button(label,action){
  const el = document.createElement('button')
  el.textContent = label
  el.onclick = action
  return el
}
function columns(el,count){
  for(let i=0;i<count;i++){
    const bar = document.createElement('span')
    bar.style.height = (18+Math.abs(Math.cos(i*.21)*44+Math.sin(i*2.45)*27+10))+'%'
    bar.style.animationDelay = -(i*.16)+'s'
    el.append(bar)
  }
}
columns($('.waveform'),66)
columns($('.noise'),6)
all('.bars').forEach(el=>columns(el,40))
const peaks = all('.waveform span')
function sync(){
  const t=audio.currentTime
  $('#elapsed').textContent=time(t)
  $('#remaining').textContent=countdown ? '−'+time(Math.ceil(secs()-t)) : time(secs())
  $('#seek').max=secs()
  $('#seek').value=t
  $('#seek').setAttribute('aria-valuetext',time(t))
  peaks.forEach((bar,i)=>bar.classList.toggle('heard',i<=t/secs()*peaks.length))
  const index=Math.min(lines.length-1,Math.floor(t/4))
  if($('#caption').dataset.line!=index){
    $('#caption').dataset.line=index
    $('#caption').textContent=lines[index]
    if(!reduced.matches) $('#caption').animate([{opacity:0,transform:'translateY(8px)'},{opacity:1,transform:'none'}],300)
  }
  all('[data-line-index]').forEach((el,i)=>el.classList.toggle('current',index===i))
}
function playing(){
  document.body.classList.toggle('playing',!audio.paused)
  all('[data-toggle]').forEach(el=>{
    el.querySelector('i').replaceWith(icon(audio.paused?'Play':'Pause'))
    el.setAttribute('aria-label',audio.paused?'Reproducir Pulso azul':'Pausar Pulso azul')
  })
  $('.secondary span').textContent=audio.paused?'Escuchar demo':'Pausar demo'
}
async function start(){
  try{await audio.play()}catch(e){if(e.name!=='AbortError')toast('No se pudo reproducir el audio. Vuelve a intentarlo.')}
}
all('[data-toggle]').forEach(btn=>btn.onclick=()=>audio.paused?start():audio.pause())
all('[data-delta]').forEach(btn=>btn.onclick=()=>{
  audio.currentTime=Math.min(secs(),Math.max(0,audio.currentTime+Number(btn.dataset.delta)))
  sync()
})
audio.onplay=audio.onpause=playing
audio.ontimeupdate=audio.onloadedmetadata=sync
$('#seek').oninput=e=>{audio.currentTime=Number(e.target.value);sync()}
$('#remaining').onclick=()=>{countdown=!countdown;sync()}
$('#repeat').onclick=()=>{
  audio.loop=!audio.loop
  $('#repeat').setAttribute('aria-pressed',audio.loop)
  toast(audio.loop?'Repetición activada':'Repetición desactivada')
}
const liked=()=>$('#heart').getAttribute('aria-pressed')==='true'
try { $('#heart').setAttribute('aria-pressed',localStorage.getItem('pulso-liked')==='true') } catch {}
$('#heart').onclick=()=>{
  $('#heart').setAttribute('aria-pressed',!liked())
  try { localStorage.setItem('pulso-liked',liked()) } catch {}
  if(!reduced.matches) $('#heart').animate([{transform:'scale(.7)'},{transform:'scale(1.45)'},{transform:'scale(1)'}],320)
  toast(liked()?'Pulso azul en favoritos':'Se quitó de favoritos')
}
function changeStyle(i){
  style=i
  all('.art').forEach(el=>{
    el.dataset.style=i
    if(!reduced.matches) el.animate([{transform:'scale(.93)',opacity:.6},{transform:'scale(1)',opacity:1}],300)
  })
  all('.switches button').forEach((el,id)=>el.setAttribute('aria-pressed',id===i))
}
styles.forEach((s,i)=>{
  const option=button(s,()=>changeStyle(i))
  option.className='pill'
  $('.switches').append(option)
})
all('[data-select-style]').forEach(link=>link.addEventListener('click',event=>{
  if(event.metaKey || event.ctrlKey || event.shiftKey || event.altKey)return
  changeStyle(Number(link.dataset.selectStyle))
  $('#vista-estilo').focus({preventScroll:true})
}))
$('#art').onclick=()=>{changeStyle((style+1)%4);toast(styles[style])}
const sheet=$('.sheet')
const panel=$('#sheetBody')
const names={lyrics:'Letras',queue:'Cola',library:'Biblioteca',styles:'Estilo',sound:'Sonido',options:'Opciones'}
let returnFocus
function closeSheet(){
  sheet.hidden=true
  for(const el of sheet.parentElement.children)el.inert=false
  returnFocus?.focus({preventScroll:true})
}
function showSheet(name){
  if(sheet.hidden) returnFocus=document.activeElement
  for(const el of sheet.parentElement.children) el.inert=el!==sheet
  panel.replaceChildren()
  sheet.hidden=false
  $('#sheetName').textContent=names[name]
  const note=text=>{const p=document.createElement('p');p.textContent=text;panel.append(p)}
  if(name==='lyrics'){
    lines.forEach((line,i)=>{
      const lyric=button(line,()=>{audio.currentTime=i*4;sync();start()})
      lyric.dataset.lineIndex=i
      panel.append(lyric)
    })
    sync()
  }else if(name==='styles'){
    styles.forEach((s,i)=>panel.append(button(s+(i===style?' ✓':''),()=>{changeStyle(i);closeSheet()})))
  }else if(name==='queue'||name==='library'){
    note(name==='queue'?'Pista 1 de 1 · Demo web':liked()?'Favoritos · 1 canción':'Demo web · 1 canción')
    panel.append(button('Pulso azul · Oceans',()=>{closeSheet();start()}))
  }else if(name==='sound'){
    note('Volumen de la canción')
    const volume=document.createElement('input')
    volume.type='range'
    volume.value=audio.volume*100
    volume.setAttribute('aria-label','Volumen de la canción')
    volume.oninput=()=>audio.volume=volume.value/100
    panel.append(volume,button('Sonido del mar',()=>$('#ambient').click()))
  }else{
    for(const key of ['library','lyrics','styles','sound','queue'])panel.append(button(names[key],()=>showSheet(key)))
    panel.append(button('Descargar APK',()=>{closeSheet();$('#download').click()}))
  }
  panel.scrollTop=0
  $('#closePanel').focus({preventScroll:true})
  if(!reduced.matches) sheet.animate([{transform:'translateY(32%)',opacity:0},{transform:'none',opacity:1}],{duration:250,easing:'ease-out'})
}
all('[data-sheet]').forEach(el=>el.onclick=()=>showSheet(el.dataset.sheet))
$('#minimize').onclick=()=>showSheet('library')
$('#closePanel').onclick=closeSheet
$('#download').onclick=()=> $('dialog').showModal()
$('#closeModal').onclick=()=>$('dialog').close()
$('dialog').onclick=e=>{const bounds=$('dialog').getBoundingClientRect()
  if(e.clientX<bounds.left || e.clientX>bounds.right || e.clientY<bounds.top || e.clientY>bounds.bottom) $('dialog').close()}
function menu(open){
  $('#nav').classList.toggle('open',open)
  $('#menu').setAttribute('aria-expanded',open)
  $('#menu i').replaceWith(icon(open?'X':'Menu'))
}
$('#menu').onclick=()=>menu(!$('#nav').classList.contains('open'))
document.addEventListener('click',e=>{if(!e.composedPath().includes($('#menu')) && $('#nav').classList.contains('open'))menu(false)})
document.addEventListener('keydown',e=>{
  if(e.key==='Escape' && !$('dialog').open){
    if(!sheet.hidden)closeSheet()
    menu(false)
  }
})
// Slow changes in the cutoff and gain mimic the arrival and retreat of a wave.
function surf(){
  const ctx=new AudioContext()
  const data=ctx.createBuffer(1,ctx.sampleRate*6,ctx.sampleRate)
  const samples=data.getChannelData(0)
  for(let i=0;i<samples.length;i++)samples[i]=Math.random()*2-1
  const source=ctx.createBufferSource()
  source.buffer=data
  source.loop=true
  const filter=ctx.createBiquadFilter()
  filter.frequency.value=680
  const gain=ctx.createGain()
  gain.gain.value=.11
  const cycle=ctx.createOscillator()
  cycle.frequency.value=.125
  for(const [param,value] of [[filter.frequency,420],[gain.gain,.075]]){
    const amount=ctx.createGain()
    amount.gain.value=value
    cycle.connect(amount).connect(param)
  }
  source.connect(filter).connect(gain).connect(ctx.destination)
  cycle.start()
  source.start()
  return ctx
}
let sea
$('#ambient').onclick=async()=>{
  try{
    if(!sea) sea=surf()
    else if(sea.state==='running')await sea.suspend()
    else await sea.resume()
    $('#ambient').setAttribute('aria-pressed',sea.state==='running')
    toast(sea.state==='running'?'Sonido del mar activado':'Sonido del mar desactivado')
  }catch{toast('Audio ambiental no disponible')}
}
renderDownloads()
refreshDownloads()
let lastChecked=Date.now()
document.addEventListener('visibilitychange',()=>{
  if(!document.hidden && Date.now()-lastChecked>300000){
    lastChecked=Date.now()
    refreshDownloads()
  }
})
sync()
playing()
changeStyle(0)
gsap.matchMedia().add('(prefers-reduced-motion: no-preference)',()=>{
  const sequence=gsap.timeline({defaults:{ease:'power3.out',duration:.85}})
  sequence.from('.intro > *',{y:26,opacity:0,stagger:.085})
    .from('.tilt',{rotation:5,y:55,opacity:0,clearProps:'transform'},.12)
    .from('.heroBottom',{opacity:0},.55)
  const observer=new IntersectionObserver(entries=>entries.forEach(entry=>{
    if(entry.isIntersecting){
      const artwork=entry.target.querySelector('.style-figure')
      if(artwork){
        gsap.from(artwork,{y:32,rotation:entry.target.matches(':nth-child(even)')?4:-4,
          scale:.93,duration:.8,ease:'power3.out',clearProps:'transform'})
      }else{
        gsap.from(entry.target,{y:32,opacity:.2,duration:.65,ease:'power2.out'})
      }
      observer.unobserve(entry.target)
    }
  }))
  all('.block,.style-card').forEach(section=>observer.observe(section))
  const hero=$('.hero')
  const player=$('#reproductor')
  // The same scene follows the surface and the player. A single, reversible
  // timeline keeps the layers in sync on slow scroll, fast jumps and backscroll.
  const camera=gsap.timeline({paused:true,defaults:{ease:'none',duration:1}})
    .to('.ocean',{scale:1.64,yPercent:-12},0)
    .to('.water-depth',{opacity:1},0)
    .to('.water-light',{opacity:.28,xPercent:-8},0)
    .to('.phone-orbit',{rotationY:-44,rotationX:17,rotationZ:-20,y:48,scale:.88},0)
  let frame=0
  function renderDive(){
    frame=0
    const distance=Math.max(1,player.offsetTop-Math.min(innerHeight*.24,190))
    camera.progress(gsap.utils.clamp(0,1,-hero.getBoundingClientRect().top/distance))
  }
  function updateDive(){
    if(!frame)frame=requestAnimationFrame(renderDive)
  }
  window.addEventListener('scroll',updateDive,{passive:true})
  window.addEventListener('resize',updateDive)
  updateDive()
  function parallax(e){
    if(e.pointerType!=='mouse')return
    gsap.to('.tilt',{rotateY:(e.clientX/innerWidth-.5)*9,rotateX:(.5-e.clientY/innerHeight)*7,duration:.65,overwrite:'auto'})
  }
  hero.addEventListener('pointermove',parallax)
  const lenis=new Lenis({autoRaf:true,anchors:true,lerp:.15,prevent:node=>node.tagName==='DIALOG'})
  return ()=>{
    observer.disconnect()
    hero.removeEventListener('pointermove',parallax)
    window.removeEventListener('scroll',updateDive)
    window.removeEventListener('resize',updateDive)
    cancelAnimationFrame(frame)
    lenis.destroy()
  }
})
