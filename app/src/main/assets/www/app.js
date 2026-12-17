const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];

const palette = ['#55d6ff','#ffb855','#b8f05a','#ff6f91','#a68bff','#ffffff'];
const defaultProject = () => ({
  version: '1.0.0', name: 'Neon Quest', activeMode: '2d',
  scenes: {
    '2d': [
      { id:'player', name:'Player', type:'PLAYER', x:118, y:132, w:42, h:42, color:'#55d6ff', rotation:0, locked:false },
      { id:'crate', name:'Energy Crate', type:'BLOCK', x:305, y:220, w:62, h:62, color:'#ffb855', rotation:0, locked:false },
      { id:'orb', name:'Power Orb', type:'GOAL', x:490, y:118, w:34, h:34, color:'#b8f05a', rotation:0, locked:false },
      { id:'wall', name:'North Wall', type:'BLOCK', x:180, y:365, w:260, h:24, color:'#ff6f91', rotation:0, locked:false }
    ],
    '3d': [
      { id:'cube_hero', name:'Hero Cube', type:'CUBE', x:0, y:.5, z:0, sx:1.2, sy:1.2, sz:1.2, color:'#55d6ff', rotation:0, locked:false },
      { id:'cube_gold', name:'Gold Block', type:'CUBE', x:2, y:.5, z:-1, sx:1, sy:1, sz:1, color:'#ffb855', rotation:0, locked:false },
      { id:'cube_lime', name:'Goal Crystal', type:'CUBE', x:-2, y:.7, z:-2, sx:.75, sy:1.5, sz:.75, color:'#b8f05a', rotation:0, locked:false }
    ]
  }
});

let project = loadLocal() || defaultProject();
let state = { mode: project.activeMode || '2d', selectedId: null, playing: false, dragging: false, dragOffset:{x:0,y:0}, lastTime:0 };
const canvas2d = $('#canvas2d');
const ctx = canvas2d.getContext('2d');
const canvas3d = $('#canvas3d');
let renderer, scene3d, camera3d, raycaster, pointer3d, threeMeshes = new Map(), threeReady = false;

function currentObjects(){ return project.scenes[state.mode]; }
function selected(){ return currentObjects().find(o=>o.id===state.selectedId) || null; }
function persist(){ project.name = $('#projectName').value.trim() || 'Untitled Scene'; project.activeMode = state.mode; localStorage.setItem('gameforge-project', JSON.stringify(project)); $('#saveStatus').textContent='บันทึกอัตโนมัติ'; }
function loadLocal(){ try { return JSON.parse(localStorage.getItem('gameforge-project')); } catch { return null; } }
function uid(prefix='obj'){ return `${prefix}_${Math.random().toString(36).slice(2,7)}`; }
function colorForType(type){ return type==='GOAL' ? '#b8f05a' : type==='PLAYER' ? '#55d6ff' : palette[Math.floor(Math.random()*palette.length)]; }
function labelForType(type){ return ({PLAYER:'PLAYER',BLOCK:'BLOCK',GOAL:'GOAL',CUBE:'CUBE'})[type] || type; }
function titleForMode(){ return state.mode==='2d' ? '2D SCENE' : '3D SCENE'; }
function objectColor(o){ return o.color || '#55d6ff'; }

function setupThree(){
  if(!window.THREE) return;
  scene3d = new THREE.Scene(); scene3d.background = new THREE.Color('#091827');
  camera3d = new THREE.PerspectiveCamera(50, 1, .1, 100); camera3d.position.set(5,5,7); camera3d.lookAt(0,0,0);
  renderer = new THREE.WebGLRenderer({canvas:canvas3d, antialias:true, alpha:false}); renderer.setPixelRatio(Math.min(devicePixelRatio,2));
  renderer.shadowMap.enabled = true; renderer.shadowMap.type = THREE.PCFSoftShadowMap;
  scene3d.add(new THREE.HemisphereLight('#bfeaff','#17243a',2));
  const key = new THREE.DirectionalLight('#ffffff',3); key.position.set(4,8,4); key.castShadow=true; scene3d.add(key);
  const grid = new THREE.GridHelper(14,14,'#2e5a73','#173149'); grid.position.y=0; scene3d.add(grid);
  const floor = new THREE.Mesh(new THREE.PlaneGeometry(14,14),new THREE.MeshStandardMaterial({color:'#0b1a2b',roughness:.9,metalness:.05})); floor.rotation.x=-Math.PI/2; floor.position.y=-.02; floor.receiveShadow=true; scene3d.add(floor);
  raycaster = new THREE.Raycaster(); pointer3d = new THREE.Vector2(); threeReady=true; syncThree(); resize();
}
function syncThree(){
  if(!threeReady) return;
  for(const [id,mesh] of threeMeshes){ if(!currentObjects().some(o=>o.id===id)){ scene3d.remove(mesh); mesh.geometry.dispose(); mesh.material.dispose(); threeMeshes.delete(id); } }
  for(const o of project.scenes['3d']){
    let mesh=threeMeshes.get(o.id);
    if(!mesh){ mesh=new THREE.Mesh(new THREE.BoxGeometry(1,1,1),new THREE.MeshStandardMaterial({color:o.color,roughness:.35,metalness:.25})); mesh.castShadow=true; mesh.userData.id=o.id; scene3d.add(mesh); threeMeshes.set(o.id,mesh); }
    mesh.position.set(o.x,o.y,o.z); mesh.scale.set(o.sx,o.sy,o.sz); mesh.rotation.y=o.rotation||0; mesh.material.color.set(o.color); mesh.material.emissive.set(state.selectedId===o.id ? '#16465b':'#000000'); mesh.material.emissiveIntensity=state.selectedId===o.id?.35:0;
  }
}
function resize(){
  const r=$('#stageWrap').getBoundingClientRect(); const dpr=Math.min(devicePixelRatio||1,2);
  canvas2d.width=Math.max(1,Math.floor(r.width*dpr)); canvas2d.height=Math.max(1,Math.floor(r.height*dpr)); canvas2d.style.width=r.width+'px'; canvas2d.style.height=r.height+'px'; ctx.setTransform(dpr,0,0,dpr,0,0);
  if(renderer && camera3d){ camera3d.aspect=r.width/r.height; camera3d.updateProjectionMatrix(); renderer.setSize(r.width,r.height,false); renderer.setPixelRatio(dpr); }
  draw2d();
}
function draw2d(){
  const w=canvas2d.clientWidth,h=canvas2d.clientHeight; if(!w||!h)return; ctx.clearRect(0,0,w,h);
  // editor-only soft vignette and axes
  ctx.save(); ctx.strokeStyle='rgba(95,177,211,.18)'; ctx.lineWidth=1;
  ctx.beginPath();ctx.moveTo(w/2,0);ctx.lineTo(w/2,h);ctx.moveTo(0,h/2);ctx.lineTo(w,h/2);ctx.stroke();ctx.restore();
  for(const o of currentObjects()) drawObject2d(o);
  if(state.playing){ const p=project.scenes['2d'].find(o=>o.id==='player'); if(p) drawPlayerGlow(p); }
  $('#emptyStage').hidden=currentObjects().length>0;
}
function drawObject2d(o){
  const selected=o.id===state.selectedId; ctx.save(); ctx.translate(o.x+o.w/2,o.y+o.h/2);ctx.rotate((o.rotation||0)*Math.PI/180);ctx.translate(-o.w/2,-o.h/2);
  ctx.shadowColor=selected?o.color:'transparent';ctx.shadowBlur=selected?16:0;
  if(o.type==='GOAL'){ ctx.fillStyle=o.color;ctx.globalAlpha=.19;ctx.beginPath();ctx.arc(o.w/2,o.h/2,Math.min(o.w,o.h)/2,0,Math.PI*2);ctx.fill();ctx.globalAlpha=1;ctx.strokeStyle=o.color;ctx.lineWidth=2;ctx.beginPath();ctx.arc(o.w/2,o.h/2,Math.min(o.w,o.h)/2-2,0,Math.PI*2);ctx.stroke();ctx.fillStyle=o.color;ctx.beginPath();ctx.arc(o.w/2,o.h/2,4,0,Math.PI*2);ctx.fill(); }
  else { ctx.fillStyle=o.color;ctx.globalAlpha=o.type==='PLAYER'?.92:.72;ctx.beginPath();ctx.roundRect(0,0,o.w,o.h,o.type==='PLAYER'?9:4);ctx.fill();ctx.globalAlpha=1; if(o.type==='PLAYER'){ctx.strokeStyle='#d9f8ff';ctx.lineWidth=2;ctx.stroke();ctx.fillStyle='#08233a';ctx.fillRect(o.w*.27,o.h*.3,5,7);ctx.fillRect(o.w*.63,o.h*.3,5,7)} }
  ctx.restore();
  if(selected){ctx.save();ctx.strokeStyle='#d4f8ff';ctx.setLineDash([5,4]);ctx.lineWidth=1;ctx.strokeRect(o.x-5,o.y-5,o.w+10,o.h+10);ctx.restore();}
  if(selected && !state.playing){ctx.fillStyle='#b5d8e8';ctx.font='10px DM Mono, monospace';ctx.fillText(o.name,o.x,o.y-11);}
}
function drawPlayerGlow(p){ctx.save();ctx.globalAlpha=.16;ctx.fillStyle=p.color;ctx.beginPath();ctx.arc(p.x+p.w/2,p.y+p.h/2,34,0,Math.PI*2);ctx.fill();ctx.restore();}
function render3d(){ if(renderer&&camera3d&&state.mode==='3d'){ for(const mesh of threeMeshes.values()){if(state.playing)mesh.rotation.y+=.008;} renderer.render(scene3d,camera3d); } requestAnimationFrame(render3d); }

function select(id){ state.selectedId=id; renderUI(); draw2d(); syncThree(); }
function renderUI(){
  const objs=currentObjects(); $('#modeLabel').textContent=titleForMode(); $('#sceneTitle').innerHTML=`${escapeHTML(project.name)} <span>/ Level 01</span>`; $('#objectCount').textContent=String(objs.length).padStart(2,'0'); $('#layerCount').textContent=String(objs.length).padStart(2,'0');
  $$('.mode-btn,.mobile-mode').forEach(b=>b.classList.toggle('active',b.dataset.mode===state.mode)); $('#canvas2d').style.display=state.mode==='2d'?'block':'none'; $('#canvas3d').style.display=state.mode==='3d'?'block':'none';
  $('#playLabel').textContent=state.playing?'หยุดเล่น':'เล่นตัวอย่าง'; $('#playBtn').classList.toggle('is-playing',state.playing); $('#playOverlay').hidden=!state.playing;
  $('#layerList').innerHTML=objs.slice().reverse().map(o=>`<div class="layer-item ${o.id===state.selectedId?'selected':''}" data-id="${o.id}"><span class="layer-thumb" style="background:${o.color}">${o.type==='GOAL'?'✦':o.type==='PLAYER'?'●':state.mode==='3d'?'◇':'■'}</span><span class="layer-name">${escapeHTML(o.name)}</span><span class="layer-type">${labelForType(o.type)}</span><span class="visibility">◉</span></div>`).join('');
  $$('.layer-item').forEach(el=>el.addEventListener('click',()=>select(el.dataset.id)));
  renderInspector();
}
function renderInspector(){
  const o=selected(), box=$('#inspectorBody'); if(!o){box.innerHTML='<div class="inspector-empty">เลือกวัตถุจากฉากหรือ Layers<br />เพื่อแก้ไขคุณสมบัติ</div>';return;}
  const pos=state.mode==='2d'?`<div class="form-row"><div><label class="form-label">X <span>px</span></label><input class="number-input" data-key="x" type="number" value="${Math.round(o.x)}"></div><div><label class="form-label">Y <span>px</span></label><input class="number-input" data-key="y" type="number" value="${Math.round(o.y)}"></div></div>`:`<div class="form-row"><div><label class="form-label">X <span>world</span></label><input class="number-input" data-key="x" type="number" step=".1" value="${o.x}"></div><div><label class="form-label">Y <span>world</span></label><input class="number-input" data-key="y" type="number" step=".1" value="${o.y}"></div></div><div class="form-group"><label class="form-label">Z <span>world</span></label><input class="number-input" data-key="z" type="number" step=".1" value="${o.z}"></div>`;
  const size=state.mode==='2d'?`<div class="form-row"><div><label class="form-label">Width <span>px</span></label><input class="number-input" data-key="w" type="number" min="8" value="${Math.round(o.w)}"></div><div><label class="form-label">Height <span>px</span></label><input class="number-input" data-key="h" type="number" min="8" value="${Math.round(o.h)}"></div></div>`:`<div class="form-row"><div><label class="form-label">Scale X</label><input class="number-input" data-key="sx" type="number" min=".1" step=".1" value="${o.sx}"></div><div><label class="form-label">Scale Y</label><input class="number-input" data-key="sy" type="number" min=".1" step=".1" value="${o.sy}"></div></div><div class="form-group"><label class="form-label">Scale Z</label><input class="number-input" data-key="sz" type="number" min=".1" step=".1" value="${o.sz}"></div>`;
  box.innerHTML=`<div class="form-group"><label class="form-label">Name <span class="object-badge">${labelForType(o.type)}</span></label><input class="text-input" data-key="name" value="${escapeAttr(o.name)}"></div><div class="form-group"><label class="form-label">Color</label><div class="color-row"><input class="color-input" data-key="color" type="color" value="${o.color}"><input class="text-input color-hex" data-key="colorText" value="${o.color}"></div></div><div class="property-header"><span>TRANSFORM</span><span>↗</span></div><div class="form-group">${pos}</div><div class="form-group">${size}</div><div class="form-group"><label class="form-label">Rotation <span>degrees</span></label><input class="number-input" data-key="rotation" type="number" value="${Math.round(o.rotation||0)}"></div>`;
  box.querySelectorAll('[data-key]').forEach(input=>input.addEventListener('input',()=>updateObject(input.dataset.key,input.value)));
}
function updateObject(key,value){ const o=selected();if(!o)return; if(key==='colorText'){o.color=value;o.colorText=value;const ci=$('[data-key="color"]');if(ci)ci.value=value;} else if(key==='color'){o.color=value;const ht=$('[data-key="colorText"]');if(ht)ht.value=value;} else if(key==='name'){o.name=value;} else {o[key]=Number(value)||0;} persist(); renderUI(); draw2d(); syncThree(); }
function escapeHTML(s=''){return s.replace(/[&<>'"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;',"'":'&#39;','"':'&quot;'}[c]));}
function escapeAttr(s=''){return escapeHTML(s);}

function setMode(mode){ state.mode=mode; state.selectedId=project.scenes[mode][0]?.id||null; state.playing=false; renderUI(); resize(); syncThree(); }
function addObject(kind='BLOCK'){
  if(state.mode==='2d'){
    const names={BLOCK:'New Block',GOAL:'Goal Marker',PLAYER:'Player'}; const o={id:uid(kind.toLowerCase()),name:names[kind]||'New Object',type:kind,x:80+(currentObjects().length*36)%360,y:95+(currentObjects().length*27)%220,w:kind==='GOAL'?34:kind==='PLAYER'?42:58,h:kind==='GOAL'?34:kind==='PLAYER'?42:58,color:colorForType(kind),rotation:0,locked:false}; project.scenes['2d'].push(o);state.selectedId=o.id;
  } else { const o={id:uid('cube'),name:kind==='GOAL'?'Goal Crystal':'New Cube',type:'CUBE',x:(Math.random()-.5)*4,y:.5,z:(Math.random()-.5)*4,sx:kind==='GOAL'?.75:1,sy:kind==='GOAL'?1.5:1,sz:kind==='GOAL'?.75:1,color:colorForType(kind),rotation:0,locked:false};project.scenes['3d'].push(o);state.selectedId=o.id; }
  persist();renderUI();draw2d();syncThree();
}
function deleteSelected(){const o=selected();if(!o)return;project.scenes[state.mode]=currentObjects().filter(x=>x.id!==o.id);state.selectedId=currentObjects()[0]?.id||null;persist();renderUI();draw2d();syncThree();}
function reset(){project=defaultProject();$('#projectName').value=project.name;state.mode='2d';state.selectedId='player';state.playing=false;persist();renderUI();resize();syncThree();}
function togglePlay(){state.playing=!state.playing; if(state.playing){state.mode==='2d'&&select('player');}renderUI();draw2d();}

function pointerPos(e){const r=canvas2d.getBoundingClientRect();return{x:e.clientX-r.left,y:e.clientY-r.top};}
canvas2d.addEventListener('pointerdown',e=>{if(state.mode!=='2d'||state.playing)return;const p=pointerPos(e);const hit=currentObjects().slice().reverse().find(o=>p.x>=o.x&&p.x<=o.x+o.w&&p.y>=o.y&&p.y<=o.y+o.h);if(hit){select(hit.id);state.dragging=true;state.dragOffset={x:p.x-hit.x,y:p.y-hit.y};canvas2d.setPointerCapture(e.pointerId);}});
canvas2d.addEventListener('pointermove',e=>{if(!state.dragging)return;const o=selected();if(!o)return;const p=pointerPos(e);o.x=Math.max(0,Math.round((p.x-state.dragOffset.x)/16)*16);o.y=Math.max(0,Math.round((p.y-state.dragOffset.y)/16)*16);persist();draw2d();renderInspector();});
canvas2d.addEventListener('pointerup',()=>{state.dragging=false;});
canvas3d.addEventListener('pointerdown',e=>{if(!threeReady)return;const r=canvas3d.getBoundingClientRect();pointer3d.x=((e.clientX-r.left)/r.width)*2-1;pointer3d.y=-((e.clientY-r.top)/r.height)*2+1;raycaster.setFromCamera(pointer3d,camera3d);const hit=raycaster.intersectObjects([...threeMeshes.values()])[0];if(hit)select(hit.object.userData.id);});
window.addEventListener('keydown',e=>{if(e.target.matches('input'))return;if(e.code==='Space'){e.preventDefault();togglePlay();}if(e.key.toLowerCase()==='q')addObject('BLOCK');if(e.key.toLowerCase()==='w')addObject('GOAL');if(e.key.toLowerCase()==='e')addObject('PLAYER');if(e.key==='Delete'||e.key==='Backspace')deleteSelected();if(state.playing&&state.mode==='2d'){const p=project.scenes['2d'].find(o=>o.id==='player');if(p){const speed=6;if(e.key==='ArrowLeft'||e.key.toLowerCase()==='a')p.x-=speed;if(e.key==='ArrowRight'||e.key.toLowerCase()==='d')p.x+=speed;if(e.key==='ArrowUp'||e.key.toLowerCase()==='w')p.y-=speed;if(e.key==='ArrowDown'||e.key.toLowerCase()==='s')p.y+=speed;p.x=Math.max(0,Math.min(canvas2d.clientWidth-p.w,p.x));p.y=Math.max(0,Math.min(canvas2d.clientHeight-p.h,p.y));draw2d();}}});

function exportJSON(){persist();const blob=new Blob([JSON.stringify(project,null,2)],{type:'application/json'});downloadBlob(blob,`${slug(project.name)}.json`);}
function importJSON(file){const reader=new FileReader();reader.onload=()=>{try{const incoming=JSON.parse(reader.result);if(!incoming.scenes||!incoming.scenes['2d']||!incoming.scenes['3d'])throw Error('invalid');project=incoming;$('#projectName').value=project.name||'Imported Scene';state.mode=project.activeMode||'2d';state.selectedId=currentObjects()[0]?.id||null;persist();renderUI();resize();syncThree();}catch{alert('ไฟล์ JSON นี้ไม่ใช่โปรเจกต์ GameForge ที่ถูกต้อง');}};reader.readAsText(file);}
async function downloadZip(){
  const zip=new JSZip(); const root='gameforge-project'; const www=zip.folder(root+'/www');
  const files=[['index.html','index.html'],['style.css','style.css'],['app.js','app.js']];
  for(const [name,url] of files){try{www.file(name,await (await fetch(url)).text());}catch{}}
  www.file('README.md',`# GameForge Studio\n\nเปิดไฟล์ index.html เพื่อเริ่มใช้งาน GameForge Studio\n\nโปรเจกต์นี้ใช้ Three.js และ JSZip ผ่าน CDN จึงต้องเชื่อมต่ออินเทอร์เน็ตในครั้งแรกที่เปิด 3D editor หรือดาวน์โหลด ZIP\n`);
  zip.file(root+'/package.json',JSON.stringify({name:'gameforge-studio-apk',version:'1.0.0',scripts:{'cap:sync':'npx cap sync android'},dependencies:{'@capacitor/core':'^6.0.0','@capacitor/android':'^6.0.0','@capacitor/cli':'^6.0.0'}},null,2));
  zip.file(root+'/capacitor.config.json',JSON.stringify({appId:'com.gameforge.studio',appName:'GameForge Studio',webDir:'www',server:{androidScheme:'https'}},null,2));
  zip.file(root+'/.github/workflows/build-apk.yml',`name: Build GameForge APK\n\non:\n  push:\n    branches: [ main ]\n  workflow_dispatch:\n\njobs:\n  build-android-apk:\n    runs-on: ubuntu-latest\n    steps:\n      - uses: actions/checkout@v4\n      - uses: actions/setup-node@v4\n        with:\n          node-version: 20\n          cache: npm\n      - uses: actions/setup-java@v4\n        with:\n          distribution: temurin\n          java-version: 17\n      - uses: android-actions/setup-android@v3\n      - run: npm install\n      - run: if [ ! -d android ]; then npx cap add android; fi\n      - run: npx cap sync android\n      - working-directory: android\n        run: chmod +x gradlew && ./gradlew assembleDebug\n      - uses: actions/upload-artifact@v4\n        with:\n          name: gameforge-debug-apk\n          path: android/app/build/outputs/apk/debug/app-debug.apk\n`);
  zip.file(root+'/PROJECT_DATA.json',JSON.stringify(project,null,2));
  const blob=await zip.generateAsync({type:'blob'});downloadBlob(blob,`${slug(project.name)}-gameforge.zip`);$('#saveStatus').textContent='สร้าง ZIP แล้ว';
}
function slug(s){return (s||'gameforge').toLowerCase().replace(/[^a-z0-9ก-๙]+/gi,'-').replace(/^-|-$/g,'')||'gameforge';}
function downloadBlob(blob,name){const a=document.createElement('a');a.href=URL.createObjectURL(blob);a.download=name;a.click();setTimeout(()=>URL.revokeObjectURL(a.href),1000);}

$('#projectName').addEventListener('input',()=>{project.name=$('#projectName').value;$('#sceneTitle').innerHTML=`${escapeHTML(project.name)} <span>/ Level 01</span>`;persist();});
$$('.mode-btn,.mobile-mode').forEach(b=>b.addEventListener('click',()=>setMode(b.dataset.mode)));
$('#addSquare').addEventListener('click',()=>addObject('BLOCK'));$('#addCircle').addEventListener('click',()=>addObject('GOAL'));$('#addGoal').addEventListener('click',()=>addObject('PLAYER'));$('#deleteBtn').addEventListener('click',deleteSelected);$('#resetBtn').addEventListener('click',()=>{if(confirm('รีเซ็ตฉากกลับเป็นค่าเริ่มต้นหรือไม่?'))reset();});$('#playBtn').addEventListener('click',togglePlay);$('#mobilePlay').addEventListener('click',togglePlay);$('#mobileAdd').addEventListener('click',()=>addObject('BLOCK'));$('#saveBtn').addEventListener('click',exportJSON);$('#loadBtn').addEventListener('click',()=>$('#jsonInput').click());$('#jsonInput').addEventListener('change',e=>e.target.files[0]&&importJSON(e.target.files[0]));$('#zipBtn').addEventListener('click',downloadZip);$('#collapseLayers').addEventListener('click',()=>$('.layers-section').classList.toggle('collapsed'));
window.addEventListener('resize',resize);
$('#projectName').value=project.name;state.selectedId=currentObjects()[0]?.id||null;setupThree();renderUI();resize();requestAnimationFrame(render3d);
let last=performance.now(); function gameLoop(now){const dt=Math.min(32,now-last);last=now;if(state.playing&&state.mode==='2d'){const p=project.scenes['2d'].find(o=>o.id==='player');if(p&&keys.size){const sp=dt*.22;if(keys.has('ArrowLeft')||keys.has('a'))p.x-=sp;if(keys.has('ArrowRight')||keys.has('d'))p.x+=sp;if(keys.has('ArrowUp')||keys.has('w'))p.y-=sp;if(keys.has('ArrowDown')||keys.has('s'))p.y+=sp;p.x=Math.max(0,Math.min(canvas2d.clientWidth-p.w,p.x));p.y=Math.max(0,Math.min(canvas2d.clientHeight-p.h,p.y));draw2d();}}requestAnimationFrame(gameLoop);} const keys=new Set();window.addEventListener('keydown',e=>keys.add(e.key.toLowerCase()));window.addEventListener('keyup',e=>keys.delete(e.key.toLowerCase()));requestAnimationFrame(gameLoop);
