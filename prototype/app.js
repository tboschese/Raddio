'use strict';
(() => {
const $ = (selector, scope = document) => scope.querySelector(selector);
const $$ = (selector, scope = document) => [...scope.querySelectorAll(selector)];
const escape = value => String(value ?? '').replace(/[&<>"']/g, char => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[char]));
const icon = name => `<svg class="ic" aria-hidden="true"><use href="#i-${name}"/></svg>`;
const norm = value => String(value || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
const fmt = value => Number(value).toLocaleString('pt-BR');
const two = value => String(value).padStart(2,'0');
const hash = value => {
  let h = 2166136261;
  for (let i=0; i<value.length; i++) h = Math.imul(h ^ value.charCodeAt(i), 16777619);
  return h >>> 0;
};
const secure = value => {
  try { const u = new URL(value); return u.protocol === 'https:' && !u.username && !u.password; }
  catch { return false; }
};
let canSave = true;
function read(key, fallback) {
  try { return JSON.parse(localStorage.getItem('raddio.v1.' + key)) ?? fallback; }
  catch { return fallback; }
}
function write(key, value) {
  try { localStorage.setItem('raddio.v1.' + key, JSON.stringify(value)); }
  catch { canSave = false; }
}
const genres = [
  ['pop','Pop',/\bpop\b|top.?40|hits/], ['rock','Rock',/rock|metal|punk|grunge/],
  ['electronic','Eletrônica',/electro|dance|house|techno|trance|edm|drum.and.bass|dubstep/],
  ['jazz','Jazz',/jazz|bebop|swing/], ['brazil','Brasileira',/brasil|brazil|mpb|samba|sertanej|bossa|forro|pagode|axe/],
  ['classical','Clássica',/classic(al|a)|baroque|orchestra|opera/],
  ['hiphop','Hip-hop',/hip.?hop|\brap\b|trap/], ['soul','Soul e R&B',/soul|rnb|r.b|funk|motown/],
  ['indie','Indie',/indie|alternative|shoegaze/], ['ambient','Ambient',/ambient|chill|lounge|relax|downtempo/],
  ['retro','Anos 80/90',/\b(?:80s|90s|1980s|1990s)\b/], ['reggae','Reggae',/reggae|dub\b|ska\b|dancehall/]
];
const genreBy = new Map(genres.map(g => [g[0],g[1]]));
const maps = window.RADDIO_MAP || [];
const displays = typeof Intl.DisplayNames === 'function' ? new Intl.DisplayNames(['pt-BR'],{type:'region'}) : null;
const geoNames = new Map(maps.map(([code,name]) => [code,name]));
const country = c => { try { return displays?.of(c) || geoNames.get(c) || c; } catch { return geoNames.get(c) || c; } };
const rows = (window.RADDIO_CATALOG || []).filter(r => typeof r[1] === 'string' && secure(r[2])).map(r => {
  const tags = norm(r[6]), matches = genres.filter(g => g[2].test(tags)).map(g => g[0]);
  return {
    id:'r'+hash(r[0]+'|'+r[1]+'|'+r[2]).toString(36), c:r[0], name:r[1].trim(), url:r[2],
    codec:r[4], rate:r[5], tags, genres:matches, votes:Number(r[7]) || 0, clicks:Number(r[8]) || 0,
    search:norm([r[1],r[0],country(r[0]),r[6],r[9],...matches.map(k => genreBy.get(k))].join(' '))
  };
});
const byId = new Map(rows.map(s => [s.id,s]));
const countryCounts = new Map();
rows.forEach(s => countryCounts.set(s.c,(countryCounts.get(s.c)||0)+1));
const countries = [...countryCounts.keys()].sort((a,b) => country(a).localeCompare(country(b),'pt-BR'));
const byClicks = rows.slice().sort((a,b) => b.clicks-a.clicks || b.votes-a.votes || a.name.localeCompare(b.name,'pt-BR'));
const picks = [
  ['US','SomaFM Groove Salad (128k MP3)','SomaFM Groove Salad'], ['BR','Bossa Jazz Brasil','Bossa Jazz Brasil'],
  ['FR','RADIO NOVA','Radio Nova'], ['CH','Radio Swiss Jazz (AAC 192)','Radio Swiss Jazz'],
  ['HU','Dance Wave!','Dance Wave!'], ['JP','J-Pop Powerplay','J-Pop Powerplay']
];
const editorial = picks.map(([code,name,label]) => {
  const s = rows.find(st => st.c === code && st.name === name);
  if (s) s.short = label;
  return s;
}).filter(Boolean);
if (!editorial.length && byClicks.length) editorial.push(...byClicks.slice(0,6));
const date = (window.RADDIO_CATALOG_DATE || '2026-08-26').split('-').reverse().join('/');
const navs = [['home','discover','Descobrir'],['map','globe','Mapa'],['genres','styles','Estilos'],['favorites','heart','Favoritas']];
const navText = navs.map(([key,ico,label]) => `<button class="navbtn" data-nav="${key}">${icon(ico)}<span>${label}</span></button>`).join('');
$('.desktop-nav').innerHTML = $('.bottomnav').innerHTML = navText;
const app = $('#app'), sheet = $('#sheet'), mini = $('#mini');
const arrayLocal = key => { const a=read(key,[]); return Array.isArray(a) ? a.filter(id=>byId.has(id)) : []; };
const favorites = new Set(arrayLocal('favorites'));
let recent = arrayLocal('recent'), volume = Number(read('volume',.85));
volume = Number.isFinite(volume) ? Math.max(0,Math.min(1,volume)) : .85;
let current = byId.get(read('last','')) || null, state = current ? 'paused' : 'idle';
let queue=[], audio=null, playDeadline=0, playToken=0, stopAt=0, clockTimer=0, errorDetail='';
const native = window.RaddioAndroid && typeof window.RaddioAndroid.play==='function' ? window.RaddioAndroid : null;
let page='home', homeGenre='', genre='', region='', mapGenre='', selectedCountry='BR';
let genreSort='clicks', mapSort='clicks', query='', countryQuery='', favTab='saved', limit=30;
let dialogMode='', detailId='', lastFocus=null, dialogReturn=null, toastTimer=0, searchAnnounceTimer=0;
let view={x:0,y:0,z:1}, drag=null, ignoreMapClick=false;
const stateText={idle:'Pronta para ouvir', loading:'Conectando…', playing:'Tocando agora', paused:'Pausada', error:'Falha na transmissão'};
const pageScroll = new Map();
const announce = text => { $('#announce').textContent=text; };
const labelOf = s => s.short || s.name;
function subtitle(s, preferred='') {
  const g=s.genres.includes(preferred)?preferred:s.genres[0];
  return [country(s.c),genreBy.get(g)].filter(Boolean).join(' · ');
}
const playerState = s => current?.id === s.id ? state : 'idle';
const isBusy = st => st==='loading'||st==='playing';
function playVerb(s) {
  const st = playerState(s);
  return st==='loading'?'Cancelar':st==='playing'?'Pausar':st==='error'?'Tentar de novo':'Ouvir rádio';
}
function playIcon(s) {
  const st=playerState(s);
  return st==='loading'?'<span class="spin" aria-hidden="true"></span>':icon(st==='playing'?'pause':st==='error'?'reload':'play');
}
function favButton(s, withText=false, style='') {
  const saved=favorites.has(s.id);
  const verb=saved?'Remover das favoritas':'Adicionar às favoritas';
  return `<button class="fav ${style} ${saved?'saved':''}" data-fav="${s.id}" aria-pressed="${saved}" aria-label="${verb} · ${escape(labelOf(s))}">${icon('heart')}${withText?'<span data-fav-label>'+(saved?'Salva':'Salvar')+'</span>':''}</button>`;
}
function playButton(s, withText=false, style='', source='') {
  return `<button class="play ${style}" data-play="${s.id}" data-source="${source}" data-caption="${withText}" aria-label="${playVerb(s)} · ${escape(labelOf(s))}">${playIcon(s)}${withText?'<span>'+playVerb(s)+'</span>':''}</button>`;
}
function option(value,label,selected) {
  return `<option value="${escape(value)}"${value===selected?' selected':''}>${escape(label)}</option>`;
}
function countryOptions(selected) { return option('','Todos os países',selected)+countries.map(c=>option(c,country(c),selected)).join(''); }
function genreOptions(selected) { return option('','Todos os estilos',selected)+genres.map(g=>option(g[0],g[1],selected)).join(''); }
function selectField(id,label,options) {
  return `<label class="field"><span>${label}</span><span class="selectwrap"><select id="${id}">${options}</select>${icon('down')}</span></label>`;
}
function sortField(sort) {
  return selectField('sort','Ordenar por',[['clicks','Mais clicadas'],['votes','Mais votadas'],['name','Nome A–Z']].map(([k,v])=>option(k,v,sort)).join(''));
}
function sorted(data,sort) {
  return sort==='clicks'?data:data.slice().sort(sort==='votes'?(a,b)=>b.votes-a.votes||b.clicks-a.clicks||a.name.localeCompare(b.name,'pt-BR'):(a,b)=>a.name.localeCompare(b.name,'pt-BR'));
}
function filteredData() {
  if(page==='map') return sorted(byClicks.filter(s=>s.c===selectedCountry&&(!mapGenre||s.genres.includes(mapGenre))),mapSort);
  if(page==='genres') return sorted(byClicks.filter(s=>(!genre||s.genres.includes(genre))&&(!region||s.c===region)),genreSort);
  if(page==='favorites') return (favTab==='saved'?[...favorites].reverse():recent).map(id=>byId.get(id)).filter(Boolean);
  if(page==='search') {
    const terms=norm(query).trim().split(/\s+/).filter(Boolean);
    return terms.length?byClicks.filter(s=>terms.every(term=>s.search.includes(term))):[];
  }
  return byClicks.filter(s=>!homeGenre||s.genres.includes(homeGenre));
}
const colors=[['#db683d','#251914'],['#b8da62','#263523'],['#b2a1df','#292032'],['#9dcbd0','#192e37'],['#dcac83','#49301f'],['#e0a6ac','#4a2434'],['#9ab0e8','#1f2e4a']];
const patterns=[
 '<g fill="none" stroke="currentColor" stroke-width="3">'+[12,19,26,33,40,47,54,61,68].map(r=>'<circle cx="91" cy="89" r="'+r+'"/>').join('')+'</g>',
 '<g fill="currentColor">'+[0,1,2,3,4,5,6,7].map(i=>'<path d="M'+(7+i*13)+' 100l48-100h4l-48 100z"/>').join('')+'</g>',
 '<g fill="none" stroke="currentColor" stroke-width="2.8">'+[0,1,2,3,4,5,6,7].map(i=>'<path d="M-8 '+(40+i*6)+'Q20 '+(0+i*4)+' 48 '+(50+i*4)+'T108 '+(35+i*6)+'"/>').join('')+'</g>',
 '<g fill="currentColor">'+[0,1,2,3,4,5,6,7,8].map(i=>'<ellipse cx="65" cy="55" rx="4" ry="40" transform="rotate('+i*20+' 65 55)"/>').join('')+'</g>',
 '<g fill="none" stroke="currentColor" stroke-width="3">'+[0,1,2,3,4,5,6,7].map(i=>'<ellipse cx="70" cy="62" rx="'+(8+i*6)+'" ry="'+(29+i*2)+'" transform="rotate(-43 70 62)"/>').join('')+'</g>',
 '<g fill="currentColor">'+[0,1,2,3,4,5,6,7,8].map(i=>'<rect x="'+(i*12)+'" y="'+(18+Math.abs(4-i)*8)+'" width="6" height="'+(65-Math.abs(4-i)*14)+'" rx="3"/>').join('')+'</g>'
];
function art(s){
 const seed=hash(s.name),[bg,fg]=colors[seed%colors.length], initial=s.name.replace(/^(rádio|radio)\s+/i,'').split(/\s+/).slice(0,2).map(w=>Array.from(w)[0]||'').join('').toUpperCase();
 return '<div aria-hidden="true" class="cover" style="--cover-bg:'+bg+';--cover-fg:'+fg+'"><svg viewBox="0 0 100 100"><g opacity=".58">'+patterns[Math.floor(seed/13)%patterns.length]+'</g></svg><span class="station-initials">'+escape(initial)+'</span><span class="covercode">R / '+escape(s.c)+'</span></div>';
}
const tilePalette=[
  ['#c9f476',0],['#ffa884',1],['#a3bee9',2],['#eab8de',3],['#edce81',4],['#b8a5eb',5],
  ['#e9a897',3],['#8acdc1',0],['#d4c3a6',1],['#9cbee5',4],['#c1cdc3',2],['#d2df95',5]
];
const genreCounts=new Map(genres.map(([key])=>[key,rows.filter(s=>s.genres.includes(key)).length]));
function genreTile(g,home=false) {
  const [key,label]=g,[color,pattern]=tilePalette[genres.indexOf(g)], active=key===(home?homeGenre:genre);
  return `<button class="genre-tile ${active?'on':''}" data-${home?'homegenre':'genre'}="${key}" aria-pressed="${active}" style="--tile:${color}"><svg class="genre-pattern" viewBox="0 0 100 100" aria-hidden="true">${patterns[pattern]}</svg><strong>${escape(label)}</strong><small>${fmt(genreCounts.get(key))} rádios</small></button>`;
}
function station(s,i,ranked,source) {
  const genreContext=source==='map'?mapGenre:source==='genres'?genre:source==='home'?homeGenre:'';
  return `<article class="station ${ranked?'':'no-rank'}" data-row="${s.id}">${ranked?'<span class="rank rank-num" aria-hidden="true">'+two(i+1)+'</span>':''}<button class="station-name" data-details="${s.id}" data-source="${source}" aria-label="Detalhes de ${escape(labelOf(s))}">${art(s)}<span class="station-info"><strong>${escape(labelOf(s))}</strong><small>${escape(subtitle(s,genreContext))}</small></span></button>${playButton(s,false,'rowplay',source)}${favButton(s,false,'rowfav')}</article>`;
}
function list(data,ranked=true,count=limit,source=page) {
  if(!data.length) return '';
  const more=count<data.length&&page!=='home'?'<button class="secondary more" data-act="more">Mostrar mais rádios</button>':'';
  return `<div class="station-list">${data.slice(0,count).map((s,i)=>station(s,i,ranked,source)).join('')}</div>${more}`;
}
function empty(title,body,action='',label='',ico='radio') {
  return `<div class="empty"><span class="empty-icon">${icon(ico)}</span><h2>${escape(title)}</h2><p>${escape(body)}</p>${action?'<button class="secondary" data-act="'+action+'">'+escape(label)+'</button>':''}</div>`;
}
const aboutBtn=()=>`<footer class="foot"><button class="footnav" data-act="about">${icon('info')}Sobre o catálogo</button></footer>`;
const pagehead=(title,help)=>`<header class="pagehead"><h1 tabindex="-1">${escape(title)}</h1><p>${escape(help)}</p></header>`;
function rankNote(sort) {
  const criteria=sort==='name'?'Ordem alfabética':sort==='votes'?'Votos do diretório':'Cliques do diretório';
  return `<p class="datafoot">${criteria} · ${date}</p>`;
}
function mapPaths(selected, preview=false) {
  return maps.map(([c,,d]) => `<path d="${d}" class="${countryCounts.has(c)?'land':'emptyland'}${c===selected?' chosen':''}"${preview?'':' data-country="'+escape(c)+'"'}>${preview?'':'<title>'+escape(country(c))+'</title>'}</path>`).join('');
}
const miniAtlas=`<svg aria-hidden="true" class="teaser-map" viewBox="0 0 1000 500">${mapPaths('BR',true)}</svg>`;
function homeRank() {
  const data=filteredData();
  const title=homeGenre?'Em alta em '+genreBy.get(homeGenre):'Em alta no mundo';
  const action=homeGenre?'<button class="textlink" data-act="clear-home">Limpar filtro '+icon('close')+'</button>':'<span class="chartlabel">'+icon('rank')+' TOP RÁDIOS</span>';
  return `<div class="sectionhead"><h2>${escape(title)}</h2>${action}</div>${list(data,true,7,'home')}${rankNote('clicks')}`;
}
function featuredStation() {
  return editorial.includes(current)?current:editorial[0];
}
function home() {
  const s=featuredStation();
  return `<section class="hero"><img class="heroart" src="assets/globe.webp" alt=""><div class="herocopy"><div class="eyebrow">${icon('globe')} SELEÇÃO RADDIO</div><h1 tabindex="-1">Sons sem<br><em>fronteiras.</em></h1><p>Uma volta ao mundo pelas ondas do rádio.</p>${s?playButton(s,true,'herocta','editorial'):''}</div><button class="globe-link" data-nav="map" aria-label="Explorar mapa-múndi"><span>Mapa ${icon('up-right')}</span></button></section>
    <section class="section homegenres"><div class="sectionhead"><h2>Explore por estilo</h2><button class="textlink" data-act="genres">Ver todos ${icon('arrow')}</button></div><div class="genre-rail" aria-label="Estilos em destaque">${genres.slice(0,7).map(g=>genreTile(g,true)).join('')}</div></section>
    <div class="homebody"><section class="section" id="home-rank">${homeRank()}</section><aside class="sidemodule"><div class="sidecard"><div class="sidetop">${miniAtlas}</div><div class="sidecard-body"><div class="kicker">Atlas sonoro</div><h2>O rádio pelo mapa</h2><p>Escolha um país e descubra suas emissoras.</p><button class="textlink" data-nav="map">Explorar mapa ${icon('arrow')}</button></div></div>${aboutBtn()}</aside></div>`;
}
function resultsHeading(title,count) {
  return `<div class="resulthead"><h2>${escape(title)}</h2><span>${fmt(count)} ${count===1?'rádio':'rádios'}</span></div>`;
}
function filtersReset(show,action) {
  return show?`<button class="clearfilters" data-act="${action}">${icon('close')}Limpar filtros</button>`:'';
}
function genrePage() {
  const data=filteredData(), title=genre?genreBy.get(genre):'Todas as rádios';
  return `<div class="inner">${pagehead('Estilos','Encontre as rádios mais clicadas de cada estilo.')}<div class="genres directory-genres">${genres.map(g=>genreTile(g)).join('')}</div><div class="filters" id="genre-filters">${selectField('genre-filter','Estilo',genreOptions(genre))}${selectField('region-filter','País',countryOptions(region))}${sortField(genreSort)}</div>${filtersReset(genre||region||genreSort!=='clicks','reset-genres')}<section id="genre-results">${resultsHeading(title,data.length)}${list(data,genreSort!=='name')||empty('Nenhuma rádio com esses filtros','Experimente todos os países ou outro estilo.','reset-genres','Limpar filtros')}${rankNote(genreSort)}</section>${aboutBtn()}</div>`;
}
function mapPage() {
  const data=filteredData();
  return `<div class="inner">${pagehead('Mapa do rádio','Toque no mapa ou escolha um país pelo nome.')}<div class="atlas-layout"><div>
    <button class="country-button" data-act="countries" aria-haspopup="dialog"><span class="country-icon">${icon('globe')}</span><span><small>Escolher país</small><strong>${escape(country(selectedCountry))}</strong></span>${icon('down')}</button>
    <div class="mapwrap"><svg id="world" class="mapworld" role="img" aria-label="Mapa-múndi com ${escape(country(selectedCountry))} em destaque" viewBox="0 0 1000 500">${mapPaths(selectedCountry)}</svg><div class="maptools"><button data-zoom="out" aria-label="Diminuir zoom">−</button><button data-zoom="in" aria-label="Aumentar zoom">+</button><button data-zoom="reset" aria-label="Restaurar mapa">${icon('reload')}</button></div></div></div>
    <div class="map-filter-panel"><div class="filters">${selectField('map-genre','Estilo',genreOptions(mapGenre))}${sortField(mapSort)}</div></div></div>
    <section id="map-results">${resultsHeading(country(selectedCountry),data.length)}${list(data,mapSort!=='name')||empty('Nenhuma rádio nesta seleção',mapGenre?'Veja os outros estilos deste país.':'O catálogo ainda não tem estações nesta região.',mapGenre?'all-map-genres':'countries',mapGenre?'Ver todos os estilos':'Escolher outro país','globe')}${rankNote(mapSort)}</section>${aboutBtn()}</div>`;
}
function favoritesPage() {
  const data=filteredData(),saved=favTab==='saved';
  return `<div class="inner">${pagehead('Favoritas',canSave?'Suas estações ficam guardadas neste aparelho.':'Neste navegador as favoritas ficam disponíveis nesta sessão.')}<div class="segmented"><button data-tab="saved" aria-pressed="${saved}">Salvas <span>${favorites.size}</span></button><button data-tab="recent" aria-pressed="${!saved}">Recentes</button></div>${list(data,false)|| (saved?empty('Guarde sua primeira rádio','Toque no coração ao lado de uma estação para encontrá-la aqui.','home','Descobrir rádios','heart'):empty('Suas últimas escutas','As rádios aparecem aqui quando a transmissão começa.','search','Buscar uma rádio','clock'))}${aboutBtn()}</div>`;
}
function searchResults() {
  if(!query.trim())return `<h2 class="sub">Sugestões</h2><div class="quick">${['Brasil','Jazz','Groove Salad','Rock'].map(q=>`<button data-query="${q}">${q}</button>`).join('')}</div>`;
  const data=filteredData();
  return resultsHeading('Resultados',data.length)+(list(data,false)||empty('Nenhuma rádio encontrada','Confira o nome ou tente um país ou estilo.','clear-search','Limpar busca','search'));
}
function searchPage() {
  return `<div class="inner">${pagehead('Buscar','Encontre uma estação por nome, país ou estilo.')}<div class="searchfield">${icon('search')}<input type="search" id="query" aria-label="Nome, país ou estilo" placeholder="Nome, país ou estilo" maxlength="100" autocomplete="off" value="${escape(query)}"><button data-act="clear-search" aria-label="Limpar busca" ${query?'':'hidden'}>${icon('close')}</button></div><section id="search-results">${searchResults()}</section></div>`;
}
function focusKey(el) {
  if(!el || el===document.body) return '';
  if(el.id && /^[\w-]+$/.test(el.id)) return '#'+el.id;
  for(const attr of ['data-play','data-fav','data-details','data-act','data-genre','data-tab','data-homegenre','data-pick-country','data-nav']) {
    if(el.hasAttribute?.(attr)) return 'button['+attr+'="'+CSS.escape(el.getAttribute(attr))+'"]';
  }
  return '';
}
function render(preserve=false) {
  const key=preserve && app.contains(document.activeElement)?focusKey(document.activeElement):'';
  app.dataset.page=page;
  app.innerHTML=({home,genres:genrePage,map:mapPage,favorites:favoritesPage,search:searchPage}[page])();
  $$('.navbtn,.searchbtn').forEach(b=>{
    b.classList.toggle('on',b.dataset.nav===page);
    if(b.dataset.nav===page) b.setAttribute('aria-current','page');
    else b.removeAttribute('aria-current');
  });
  if(page==='map') applyView();
  refreshPlayback();
  if(key) $(key,app)?.focus({preventScroll:true});
}
function setPage(p,restoring=false) {
  if(!['home','map','genres','favorites','search'].includes(p))return;
  if(!restoring && page===p){window.scrollTo(0,0);if(p==='search')$('#query')?.focus();return;}
  pageScroll.set(page,{y:scrollY,limit});
  page=p;
  limit=pageScroll.get(p)?.limit||30;
  render();
  window.scrollTo(0,pageScroll.get(p)?.y||0);
  if(p==='search'&&!restoring)$('#query')?.focus({preventScroll:true});
  else $('h1',app)?.focus({preventScroll:true});
}
function pushRoute(modal='',id='',source='') {
  try { history.pushState({raddio:true,page,modal,id,source},'');return true; }
  catch { return false; }
}
function navigate(p) {
  if(!['home','map','genres','favorites','search'].includes(p))return;
  if(p===page){setPage(p);return;}
  setPage(p);
  pushRoute();
}
function applyView() {
  const world=$('#world');if(!world)return;
  const w=1000/view.z,h=500/view.z;
  view.x=Math.max(0,Math.min(1000-w,view.x));view.y=Math.max(0,Math.min(500-h,view.y));
  world.setAttribute('viewBox',[view.x,view.y,w,h].join(' '));
  world.classList.toggle('zoomed',view.z>1);
  $('[data-zoom="out"]').disabled=view.z<=1;
  $('[data-zoom="in"]').disabled=view.z>=6;
  $('[data-zoom="reset"]').disabled=view.z<=1;
}
function zoom(dir) {
  if(dir==='reset')view={x:0,y:0,z:1};
  else {
    const old=view.z;view.z=Math.max(1,Math.min(6,old*(dir==='in'?1.6:1/1.6)));
    view.x+=(1000/old-1000/view.z)/2;view.y+=(500/old-500/view.z)/2;
  }
  applyView();
}
function pickCountry(code) {
  if(!/^[A-Z]{2}$/.test(code))return;
  selectedCountry=code;limit=30;countryQuery='';
  if(dialogMode==='countries')closeDialog();
  render(true);
  announce(country(code)+', '+fmt(filteredData().length)+' rádios');
}
function countryChoices() {
  const text=norm(countryQuery.trim());
  const opts=countries.filter(c=>!text||norm(country(c)).includes(text)||c.toLowerCase()===text);
  if(!opts.length)return '<p class="no-country">Nenhum país encontrado. Tente outro nome.</p>';
  return opts.map(c=>`<button class="pick-country" data-pick-country="${c}" aria-pressed="${c===selectedCountry}"><span>${escape(country(c))}</span><small>${fmt(countryCounts.get(c))} ${countryCounts.get(c)===1?'rádio':'rádios'}</small>${c===selectedCountry?icon('check'):''}</button>`).join('');
}
function toast(msg,undoId='') {
  const t=$('#toast');
  t.innerHTML='<span>'+escape(msg)+'</span>'+(undoId?'<button data-undo="'+undoId+'">Desfazer</button>':'');
  t.classList.add('show');
  clearTimeout(toastTimer);toastTimer=setTimeout(()=>t.classList.remove('show'),undoId?6500:2700);
}
function renderMini() {
  document.body.classList.toggle('has-mini',!!current);
  if(!current){mini.innerHTML='';delete mini.dataset.id;return;}
  if(mini.dataset.id!==current.id) {
    mini.dataset.id=current.id;
    mini.innerHTML=`<div class="minibox"><button class="mini-main" data-details="${current.id}" data-source="current" aria-label="Abrir player de ${escape(labelOf(current))}"><span class="mini-art">${art(current)}</span><span class="mini-name"><strong>${escape(labelOf(current))}</strong><small></small></span>${icon('up')}</button>${favButton(current,false,'mini-fav')}${playButton(current,false,'mini-play','current')}</div>`;
  }
  $('.mini-name small',mini).textContent=stateText[state]+' · '+country(current.c);
}
function refreshPlayback() {
  renderMini();
  const feature=$('.herocta');
  if(feature&&featuredStation())feature.dataset.play=featuredStation().id;
  $$('[data-play]').forEach(b=>{
    const s=byId.get(b.dataset.play);if(!s)return;
    const st=playerState(s),key=s.id+st;
    if(b.dataset.seen===key)return;
    b.dataset.seen=key;b.dataset.state=st;
    const caption=b.dataset.source==='editorial'&&playVerb(s)==='Ouvir rádio'?'Ouvir seleção':playVerb(s);
    b.innerHTML=playIcon(s)+(b.dataset.caption==='true'?'<span>'+caption+'</span>':'');
    b.setAttribute('aria-label',caption+' · '+labelOf(s));
  });
  $$('[data-fav]').forEach(b=>{
    const s=byId.get(b.dataset.fav);if(!s)return;
    const saved=favorites.has(s.id);
    b.classList.toggle('saved',saved);b.setAttribute('aria-pressed',String(saved));
    b.setAttribute('aria-label',(saved?'Remover das favoritas · ':'Adicionar às favoritas · ')+labelOf(s));
    const label=$('[data-fav-label]',b);if(label)label.textContent=saved?'Salva':'Salvar';
  });
  $$('[data-row]').forEach(row=>row.classList.toggle('playing',row.dataset.row===current?.id && state==='playing'));
  if(dialogMode==='player') {
    const s=byId.get(detailId),el=$('.readout-state',sheet),error=$('.stream-error',sheet);
    if(el&&s){const st=playerState(s);el.dataset.state=st;el.textContent=stateText[st];error.hidden=st!=='error';error.textContent=st==='error'?errorDetail:'';}
  }
}
function remember(s) { recent=[s.id,...recent.filter(id=>id!==s.id)].slice(0,60);write('recent',recent); }
function cancelAudio(){if(audio){const a=audio;audio=null;a.pause();a.removeAttribute('src');a.load();}}
function setStatus(next,msg=''){
 clearTimeout(playDeadline);const prev=state;state=next;errorDetail=next==='error'?msg:'';
 if(next==='playing'&&prev!=='playing'&&current){
   remember(current);
   if(page==='favorites'&&favTab==='recent'){render(true);return;}
 }
 refreshPlayback();
}
function arm(token){clearTimeout(playDeadline);playDeadline=setTimeout(()=>{if(token===playToken&&state==='loading'){pause();setStatus('error','A emissora demorou para responder. Tente novamente.');}},25000);}
function pause(){
 playToken++;clearTimeout(playDeadline);if(native){try{native.pause();}catch{}}else cancelAudio();
 setStatus('paused');
}
function start(s, q=null){
 if(!s||!secure(s.url))return;if(q)queue=q.map(x=>typeof x==='string'?x:x.id);
 const token=++playToken;clearTimeout(playDeadline);cancelAudio();current=s;write('last',s.id);state='loading';errorDetail='';refreshPlayback();arm(token);
 if(native){try{native.play(s.id,s.url,s.name,subtitle(s));native.volume(volume);}catch{setStatus('error','Não foi possível iniciar esta transmissão.');}return;}
 const a=new Audio();audio=a;a.preload='none';a.volume=volume;
 const valid=()=>a===audio&&token===playToken;
 a.addEventListener('playing',()=>{if(valid())setStatus('playing');});
 a.addEventListener('waiting',()=>{if(valid()){setStatus('loading');arm(token);}});
 a.addEventListener('error',()=>{if(valid())setStatus('error','A emissora está indisponível ou o formato não é compatível.');});
 a.addEventListener('ended',()=>{if(valid())setStatus('paused');});
 a.addEventListener('pause',()=>{if(valid()&&state==='playing')setStatus('paused');});
 a.src=s.url;
 try{const p=a.play();if(p)p.catch(()=>{if(valid())setStatus('error','Não foi possível conectar. Verifique a rede e tente novamente.');});}catch{setStatus('error','Não foi possível conectar à emissora.');}
}
function sourceQueue(source,s) {
  if(source==='editorial')return editorial;
  if(source==='current'&&queue.length)return queue;
  if(source==='player'&&dialogReturn==='editorial')return editorial;
  if(source==='player'&&s.id===current?.id&&queue.length)return queue;
  const items=filteredData();
  return items.some(item=>item.id===s.id)?items:[s];
}
function toggle(s,source) {
  if(current?.id===s.id&&isBusy(state)){pause();return;}
  start(s,sourceQueue(source,s));
}
function advance(random=false) {
  const s=byId.get(detailId);if(!s)return;
  const ids=sourceQueue('player',s).map(x=>typeof x==='string'?x:x.id);
  if(ids.length<2)return;
  const i=ids.indexOf(s.id),offset=random?1+Math.floor(Math.random()*(ids.length-1)):1;
  const next=byId.get(ids[(Math.max(-1,i)+offset)%ids.length]);
  if(next){detailId=next.id;showPlayerContent();start(next,ids);announce('Próxima rádio, '+labelOf(next));}
}
function nativeEvent(e,initial=false){
 if(!e||!['idle','loading','playing','paused','error'].includes(e.state))return;
 if(typeof e.sleepUntil==='number')stopAt=e.sleepUntil;
 if(e.state==='idle'&&initial){refreshPlayback();return;}
 const s=byId.get(String(e.id||''));if(!initial&&s&&current&&s.id!==current.id)return;
 if(s)current=s;if(!current)return;
 if(e.state==='idle'){setStatus('paused');return;}
 setStatus(e.state,e.state==='error'?'Não foi possível conectar à emissora. Tente novamente.':'');if(e.state==='loading')arm(playToken);
}
window.raddioNativeEvent=e=>nativeEvent(e);
function heart(id) {
  if(!byId.has(id))return;
  const inSaved=page==='favorites' && favTab==='saved';
  const buttons=inSaved?$$('.station [data-fav]'):[];
  const at=buttons.indexOf(document.activeElement);
  const removing=favorites.has(id);
  if(removing) favorites.delete(id);else favorites.add(id);
  write('favorites',[...favorites]);
  const msg=removing?'Rádio removida das favoritas':canSave?'Rádio salva nas favoritas':'Rádio salva para esta sessão';
  toast(msg,removing&&inSaved&&!sheet.open?id:'');
  if(page==='favorites') {
    render(true);
    if(inSaved&&removing&&at>=0) {
      const rest=$$('.station [data-fav]');
      (rest[Math.min(at,rest.length-1)]||$('.empty button'))?.focus({preventScroll:true});
    }
  } else refreshPlayback();
}
function sleepOptions() {
  const left=Math.max(0,Math.ceil((stopAt-Date.now())/60000));
  return (left?option('active',left+' min restantes','active'):'')+[0,5,15,30,45,60].map(m=>option(String(m),m?m+' min':'Desligado',left?'active':'0')).join('');
}
function setSleep(minutes) {
  clearTimeout(clockTimer);stopAt=minutes?Date.now()+minutes*60000:0;
  if(native&&typeof native.sleepTimer==='function'){try{native.sleepTimer(minutes);}catch{}}
  else if(minutes)clockTimer=setTimeout(()=>{stopAt=0;pause();toast('Temporizador encerrado');if($('#sleep'))$('#sleep').innerHTML=sleepOptions();},minutes*60000);
  toast(minutes?'Reprodução encerra em '+minutes+' min':'Temporizador desativado');
  if($('#sleep'))$('#sleep').innerHTML=sleepOptions();
}
const closeButton=()=>`<button class="xbutton" data-act="close" autofocus aria-label="Fechar">${icon('close')}</button>`;
function showPlayerContent() {
  const s=byId.get(detailId);if(!s)return;
  const was=sheet.contains(document.activeElement)?focusKey(document.activeElement):'';
  const st=playerState(s),hasQueue=sourceQueue('player',s).length>1;
  const info=[['País',country(s.c)],['Estilo',genreBy.get(s.genres[0])],['Formato',s.codec?.toUpperCase()],['Bitrate',s.rate?s.rate+' kbps':'']].filter(pair=>pair[1]);
  sheet.innerHTML=`<div class="sheetbody"><div class="sheetbar"><span class="micro">Player</span>${closeButton()}</div>
  <div class="big-cover">${art(s)}</div><div class="sheettitle"><span class="readout-state" role="status" data-state="${st}">${stateText[st]}</span><h2 id="sheet-title">${escape(labelOf(s))}</h2><p>${escape(subtitle(s))}</p></div>
  <p class="stream-error" role="status" ${st==='error'?'':'hidden'}>${st==='error'?escape(errorDetail):''}</p>
  <div class="sheet-actions">${playButton(s,true,'primary','player')}${favButton(s,true,'outlined')}</div>
  ${hasQueue?'<div class="queue-actions"><button data-act="random">'+icon('random')+'Aleatória</button><button data-act="next">'+icon('next')+'Próxima</button></div>':''}
  <div class="audio-settings"><label class="volume-row"><span>${icon('volume')}Volume</span><input id="volume" type="range" min="0" max="100" value="${Math.round(volume*100)}" aria-label="Volume" aria-valuetext="${Math.round(volume*100)} por cento"></label>
  <label class="timer-row"><span>${icon('clock')}Temporizador</span><span class="selectwrap"><select id="sleep">${sleepOptions()}</select>${icon('down')}</span></label></div>
  <dl class="metadata">${info.map(([k,v])=>`<div><dt>${escape(k)}</dt><dd>${escape(v)}</dd></div>`).join('')}</dl></div>`;
  if(was) $(was,sheet)?.focus({preventScroll:true});
}
function showCountries() {
  countryQuery='';
  sheet.innerHTML=`<div class="sheetbody"><div class="sheetbar"><h2 id="sheet-title">Escolher país</h2>${closeButton()}</div><div class="searchfield">${icon('search')}<input type="search" id="country-query" placeholder="Buscar país" aria-label="Buscar país" autocomplete="off" maxlength="65"></div><div class="country-options" id="country-choices">${countryChoices()}</div></div>`;
}
function showAbout() {
  sheet.innerHTML=`<div class="sheetbody about"><div class="sheetbar"><h2 id="sheet-title">Sobre o catálogo</h2>${closeButton()}</div><p>O Raddio é gratuito e funciona sem conta. As favoritas e o histórico ficam no aparelho.</p><h3>Transmissões</h3><p>O áudio vem diretamente das emissoras. O Raddio não insere anúncios. Cada estação decide a própria programação e pode veicular publicidade.</p><h3>Dados e ranking</h3><p>O protótipo reúne ${fmt(rows.length)} transmissões HTTPS do diretório Radio Browser, na edição de ${date}. Os rankings usam cliques ou votos desse catálogo. Uma estação pode mudar de endereço ou sair do ar.</p><p>Os contornos do mapa são do Natural Earth.</p></div>`;
}
function openDialog(mode,id='',source='',record=true) {
  if(mode==='player'&&!byId.has(id))return;
  if(!sheet.open)lastFocus={node:document.activeElement,key:focusKey(document.activeElement)};
  dialogMode=mode;detailId=id;dialogReturn=source;sheet.dataset.mode=mode;
  if(mode==='player')showPlayerContent();else if(mode==='countries')showCountries();else showAbout();
  if(!sheet.open)sheet.showModal();
  if(record)pushRoute(mode,id,source);
  refreshPlayback();
}
function closeOnly() {
  dialogMode='';dialogReturn=null;
  if(sheet.open)sheet.close();
  const target=lastFocus?.node?.isConnected?lastFocus.node:lastFocus?.key?$(lastFocus.key,app):null;
  if(target)target.focus({preventScroll:true}); else if(lastFocus)$('h1',app)?.focus({preventScroll:true});
  lastFocus=null;
}
function closeDialog() {
  if(!sheet.open)return;
  const hasRoute=history.state?.raddio&&history.state.modal;
  closeOnly(); if(hasRoute)history.back();
}
sheet.addEventListener('cancel',e=>{e.preventDefault();closeDialog();});
sheet.addEventListener('click',e=>{
  if(e.target!==sheet)return;
  const r=sheet.getBoundingClientRect();
  if(e.clientX<r.left||e.clientX>r.right||e.clientY<r.top||e.clientY>r.bottom)closeDialog();
});
window.addEventListener('popstate',e=>{
  if(sheet.open)closeOnly();
  const route=e.state?.raddio?e.state:{page:'home'};
  if(route.page!==page)setPage(route.page,true);
  if(route.modal)openDialog(route.modal,route.id||'',route.source||'',false);
});
window.raddioBack=()=>{
  if(sheet.open){closeDialog();return true;}
  if(page==='home')return false;
  if(history.state?.raddio)history.back();else setPage('home',true);
  return true;
};
function changeFilter() {
  limit=30;render(true);announce(fmt(filteredData().length)+' rádios');
}
function searchUpdate() {
  limit=30;$('#search-results').innerHTML=searchResults();
  $('.searchfield [data-act="clear-search"]').hidden=!query;
  clearTimeout(searchAnnounceTimer);
  if(query.trim())searchAnnounceTimer=setTimeout(()=>{if(page==='search'&&query.trim())announce(fmt(filteredData().length)+' rádios encontradas');},300);
  refreshPlayback();
}
document.addEventListener('click',e=>{
  const path=e.target.closest?.('path[data-country]');
  if(path){if(!ignoreMapClick)pickCountry(path.dataset.country);return;}
  const b=e.target.closest?.('button');if(!b||b.disabled)return;
  const d=b.dataset;
  if(d.nav){navigate(d.nav);return;}
  if(d.play){const s=byId.get(d.play);if(s)toggle(s,d.source);return;}
  if(d.fav){heart(d.fav);return;}
  if(d.undo){if(!favorites.has(d.undo))heart(d.undo);return;}
  if(d.details){openDialog('player',d.details,d.source);return;}
  if(d.genre){
    genre=genre===d.genre?'':d.genre;changeFilter();
    const results=$('#genre-results h2');
    if(results){results.tabIndex=-1;results.focus({preventScroll:true});$('#genre-filters').scrollIntoView({block:'start'});}
    return;
  }
  if('homegenre' in d){
    homeGenre=homeGenre===d.homegenre?'':d.homegenre;
    $$('.genre-rail [data-homegenre]').forEach(tile=>{
      const active=tile.dataset.homegenre===homeGenre;
      tile.classList.toggle('on',active);tile.setAttribute('aria-pressed',String(active));
    });
    $('#home-rank').innerHTML=homeRank();refreshPlayback();announce(homeGenre?'Ranking de '+genreBy.get(homeGenre):'Ranking mundial');return;
  }
  if(d.tab){favTab=d.tab;limit=30;render(true);return;}
  if(d.zoom){zoom(d.zoom);return;}
  if(d.pickCountry){pickCountry(d.pickCountry);return;}
  if(d.query){query=d.query;$('#query').value=query;searchUpdate();$('#query').focus();return;}
  switch(d.act) {
    case 'home':case 'search':case 'map':navigate(d.act);break;
    case 'genres':genre=homeGenre;region='';genreSort='clicks';pageScroll.delete('genres');navigate('genres');if(homeGenre)$('#genre-filters')?.scrollIntoView({block:'start'});break;
    case 'clear-home':{const was=homeGenre;homeGenre='';render();$('[data-homegenre="'+was+'"]')?.focus({preventScroll:true});break;}
    case 'countries':openDialog('countries');break;
    case 'close':closeDialog();break;
    case 'about':openDialog('about');break;
    case 'next':case 'random':advance(d.act==='random');break;
    case 'clear-search':query='';$('#query').value='';searchUpdate();$('#query').focus();break;
    case 'all-map-genres':mapGenre='';changeFilter();break;
    case 'reset-genres':genre='';region='';genreSort='clicks';changeFilter();$('#genre-filter').focus({preventScroll:true});break;
    case 'more':{
      const previous=limit;limit+=30;render();
      $$('.station-name')[previous]?.focus({preventScroll:true});announce('Mais rádios na lista');break;
    }
  }
});
document.addEventListener('input',e=>{
  const el=e.target;
  if(el.id==='query'){query=el.value;searchUpdate();return;}
  if(el.id==='country-query'){countryQuery=el.value;$('#country-choices').innerHTML=countryChoices();return;}
  if(el.id==='volume'){
    volume=Number(el.value)/100;el.setAttribute('aria-valuetext',el.value+' por cento');write('volume',volume);
    if(audio)audio.volume=volume;try{native?.volume(volume);}catch{}
  }
});
document.addEventListener('change',e=>{
  const el=e.target;
  switch(el.id) {
    case 'genre-filter':genre=el.value;changeFilter();break;
    case 'region-filter':region=el.value;changeFilter();break;
    case 'map-genre':mapGenre=el.value;changeFilter();break;
    case 'sort':if(page==='map')mapSort=el.value;else genreSort=el.value;changeFilter();break;
    case 'sleep':if(el.value!=='active')setSleep(Number(el.value));break;
  }
});
document.addEventListener('pointerdown',e=>{
  if(e.target.closest?.('#world')&&view.z>1)drag={id:e.pointerId,x:e.clientX,y:e.clientY,startX:view.x,startY:view.y,moved:false};
});
document.addEventListener('pointermove',e=>{
  if(!drag||drag.id!==e.pointerId)return;
  const x=e.clientX-drag.x,y=e.clientY-drag.y;
  if(Math.hypot(x,y)<6&&!drag.moved)return;
  const world=$('#world');if(!world)return;
  drag.moved=true;world.setPointerCapture(e.pointerId);
  const r=world.getBoundingClientRect(),factor=Math.max(1000/r.width,500/r.height)/view.z;
  view.x=drag.startX-x*factor;view.y=drag.startY-y*factor;applyView();
});
function endDrag(){if(drag?.moved){ignoreMapClick=true;setTimeout(()=>{ignoreMapClick=false;},140);}drag=null;}
document.addEventListener('pointerup',endDrag);document.addEventListener('pointercancel',endDrag);
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&native){try{nativeEvent(JSON.parse(native.getState()),true);}catch{}}});
try { history.replaceState({raddio:true,page:'home'},''); } catch {}
render();
if(native){try{nativeEvent(JSON.parse(native.getState()),true);}catch{}}
})();
