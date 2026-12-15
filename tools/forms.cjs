// Run from the repository root with @napi-rs/canvas and gifenc installed.
const { createCanvas } = require('@napi-rs/canvas')
const { GIFEncoder, applyPalette } = require('gifenc')
const fs = require('node:fs')
const root = 'app/src/main/assets/'
const catalog = require('../' + root + 'exercises_db.json')
const motions = {
  bench: 'Barbell Bench Press - Medium Grip|Bench Press - Powerlifting|Close-Grip Barbell Bench Press|Wide-Grip Barbell Bench Press|Dumbbell Bench Press|Dumbbell Bench Press with Neutral Grip|Barbell Incline Bench Press - Medium Grip|Incline Dumbbell Press',
  squat: 'Barbell Squat|Barbell Full Squat|Pause Back Squat|Tempo Back Squat|Bodyweight Squat|Front Barbell Squat|Front Squat (Clean Grip)|Goblet Squat|Dumbbell Squat|Olympic Squat',
  hinge: 'Barbell Deadlift|Sumo Deadlift|Romanian Deadlift|Stiff-Legged Barbell Deadlift|Stiff-Legged Dumbbell Deadlift|Pause Deadlift|Clean Deadlift',
  press: 'Standing Military Press|Barbell Shoulder Press|Dumbbell Shoulder Press|Arnold Dumbbell Press|Seated Dumbbell Press|Standing Dumbbell Press|Standing Palms-In Dumbbell Press',
  row: 'Bent Over Barbell Row|Bent Over Two-Dumbbell Row|Bent Over Two-Dumbbell Row With Palms In',
  cableRow: 'Seated Cable Rows',
  pull: 'Pullups|Chin-Up|Weighted Pull-Up|Weighted Chin-Up|Weighted Pull Ups',
  lat: 'Wide-Grip Lat Pulldown|Close-Grip Front Lat Pulldown|Neutral-Grip Lat Pulldown|V-Bar Pulldown|Underhand Cable Pulldowns',
  extend: 'Leg Extensions',
  curl: 'Barbell Curl|Close-Grip Standing Barbell Curl|Wide-Grip Standing Barbell Curl|Hammer Curls|Dumbbell Bicep Curl',
  push: 'Pushups',
  lateral: 'Side Lateral Raise|Seated Side Lateral Raise',
  triceps: 'Triceps Pushdown|Triceps Pushdown - Rope Attachment|Triceps Pushdown - V-Bar Attachment',
  dip: 'Parallel Bar Dip|Weighted Chest Dip',
  calves: 'Standing Calf Raises|Standing Barbell Calf Raise|Standing Dumbbell Calf Raise',
  split: 'Split Squats|Split Squat with Dumbbells|Bulgarian Split Squat',
  thrust: 'Barbell Hip Thrust'
}
const palette = ['121521','24293a','3a4257','697896','9babc7','d2e1f4','f6f9ff','ff674e','ffc585','913e40']
const rgb = palette.map(hex => hex.match(/../g).map(v => parseInt(v,16)))
const W = 400, H = 260
const ctx = createCanvas(W,H).getContext('2d')
function line(a,b,w=9,c=6) {
  ctx.strokeStyle = '#' + palette[c]
  ctx.lineWidth = w
  ctx.lineCap = 'round'
  ctx.beginPath(); ctx.moveTo(...a); ctx.lineTo(...b); ctx.stroke()
}
function dot(p,r,c) {
  ctx.beginPath(); ctx.arc(...p,r,0,Math.PI*2)
  ctx.fillStyle = '#' + palette[c]; ctx.fill()
}
function plate(p,r=20) {
  dot(p,r,7); dot(p,r-4,9); dot(p,5,8); dot(p,2,0)
}
function equipment(a,b,w=8) { line(a,b,w,3) }
function head(p) {
  dot(p,16,6); dot(p,11,0)
  line([p[0]+5,p[1]-2],[p[0]+8,p[1]-2],3,8)
}
function body(h,s) {
  line(h,s,15); dot(s,10,6)
  line([s[0],s[1]+4],[s[0]*.63+h[0]*.37,s[1]*.63+h[1]*.37],19)
}
function leg(h,k,f,c=5) {
  line(h,k,13,c); line(k,f,9,c); line(f,[f[0]+(f[0]<170 && k[0]<170 ? -12 : 16),f[1]],8,c)
  dot(k,4,7)
}
function arm(s,e,p,c=6) {
  line(s,e,10,c); line(e,p,8,c); dot(e,4,7); dot(p,5,8)
}
function seat(y=159) {
  equipment([157,y],[244,y],13); equipment([183,y],[183,230])
}
function draw(type,name,t) {
  ctx.fillStyle='#121521'; ctx.fillRect(0,0,W,H)
  for(let i=20;i<W;i+=20) for(let j=10;j<230;j+=20) dot([i,j],1,1)
  line([52,232],[348,232],3,2)
  const db = /Dumbbell|Hammer/.test(name)
  const seated = /Seated|Arnold|^Dumbbell Shoulder|^Barbell Shoulder/.test(name)
  let h=[180,148], s=[180,83], k=[184,187], f=[180,226], p,e
  let face, load=0, front=false
  switch(type) {
    case 'bench': {
      const tilt = name.includes('Incline') ? 34 : 0
      equipment([108,164-tilt],[212,164],14); equipment([212,164],[252,164],14)
      equipment([125,170-tilt],[125,228]); equipment([235,170],[235,228])
      h=[215,149]; s=[150,149-tilt*.7]; face=[121,146-tilt]
      k=[266,151]; f=[256,225]; p=[150+22*t,s[1]-69+48*t]
      e=[150+23*t,s[1]-33+51*t]; load=db?12:21
      break
    }
    case 'squat': {
      const deep = /Full|Olympic/.test(name) ? 10 : 0
      h=[185-29*t,145+(47+deep)*t]; k=[190+27*t,185-14*t]; f=[187,226]
      s=[186+6*t,78+(56+deep)*t]; p=[s[0]-7,s[1]]; e=[s[0]-29,s[1]+23]; load=19
      if (/Front|Goblet/.test(name)) { p=[s[0]+17,s[1]+3]; e=[s[0]+35,s[1]+16]; load=name.includes('Goblet')?12:18 }
      if (/Bodyweight/.test(name)) { p=[s[0]+67,s[1]]; e=[s[0]+33,s[1]]; load=0 }
      if(db) { e=[s[0],s[1]+32]; p=[s[0],s[1]+62]; load=11 }
      break
    }
    case 'hinge': {
      const stiff=/Romanian|Stiff/.test(name)
      h=[189-40*t,145+(stiff?4:26)*t]; s=[202+7*t,79+(stiff?49:56)*t]
      k=[191+9*t,186]; f=[189,226]; p=[210,s[1]+68]; e=[(s[0]+210)/2,s[1]+34]; load=db?13:26
      break
    }
    case 'row':
      h=[151,151]; s=[207,119]; k=[199,183]; f=[181,226]
      e=[207-40*t,152-33*t]; p=[207-20*t,186-35*t]; load=db?13:20
      break
    case 'cableRow':
      h=[143,183]; s=[145+13*(1-t),116]; k=[207,166]; f=[256,219]
      p=[225-54*t,151]; e=[190-58*t,139+14*t]
      equipment([270,225],[316,225]); equipment([316,225],[316,102]); line(p,[316,156],3,7)
      equipment([109,195],[177,195],12)
      break
    case 'extend':
      seat(); h=[171,145]; s=[161,79]; k=[227,146]
      f=[227+66*Math.sin(t*Math.PI/2),146+66*Math.cos(t*Math.PI/2)]
      e=[149,113]; p=[158,153]; plate(f,12)
      break
    case 'lat': case 'pull': case 'press': case 'lateral': {
      front=true
      const pull=type==='pull', lat=type==='lat', raise=type==='lateral'
      if(lat||seated) seat(165)
      const y=pull?93-47*t:94
      s=[200,y]; h=[200,y+60]
      if(pull) equipment([113,21],[287,21],7)
      if(lat) { equipment([115,225],[115,9]); equipment([115,9],[200,9]); line([200,9],[200,24+77*t],3,7) }
      const grip=/Close|Neutral|V-Bar/.test(name)?24:57
      if((!db&&!raise&&!pull)||lat) line([128,24+77*t],[272,24+77*t],5,7)
      body(h,s); head([200,y-22])
      for(const q of [-1,1]) {
        const stance = seated || lat ? 38 : 17
        leg(h,[200+q*stance,h[1]+34],[200+q*stance,h[1]+71])
        const shoulder=[200+q*19,y]
        line(s,shoulder,12)
        p=[200+q*(lat||pull?grip:34+13*t),pull?21:24+77*t]
        e=[200+q*(40+25*t),y-34+64*t]
        if(lat||pull) e=[200+q*(39+24*t),y-32+63*t]
        if(raise) {
          const a=t*Math.PI/2
          e=[200+q*(19+34*Math.sin(a)),y+34*Math.cos(a)]
          p=[200+q*(24+65*Math.sin(a)),y+65*Math.cos(a)+4]
        }
        if(name.includes('Arnold')) {p[0]=200+q*(34-17*t); e[0]=200+q*(40-15*t)}
        arm(shoulder,e,p)
        if(db||raise) plate(p,10)
        else if(type==='press') line([200+q*67,p[1]-13],[200+q*67,p[1]+13],9,7)
      }
      break
    }
    case 'curl': case 'triceps': {
      e=[195,118]
      const a=type==='curl'?0.15+2.32*t:1.75*(1-t)
      p=[195+37*Math.sin(a),118+37*Math.cos(a)]
      if(type==='curl') load=db?11:16
      else { equipment([276,225],[276,30]); line([276,30],p,3,7) }
      break
    }
    case 'push':
      h=[193,160+38*t]; s=[261,151+53*t]; face=[287,s[1]-9]
      k=[139,188+17*t]; f=[88,225]; p=[260,226]; e=[260-34*t,189+35*t]
      break
    case 'dip':
      h=[185,132+41*t]; s=[204,71+41*t]; k=[196,171+40*t]; f=[152,190+33*t]
      e=[194-31*t,105+29*t]; p=[184,138]; equipment(p,[184,227]); equipment([156,138],[218,138])
      break
    case 'calves':
      h=[180,148-12*t]; s=[180,82-12*t]; k=[182,187-12*t]; f=[182,226-12*t]
      e=[151,s[1]+24]; p=[175,s[1]]; load=name.includes('Barbell')?17:0
      if(!load) {e=[190,s[1]+34];p=[187,s[1]+66];load=db?10:0}
      line(f,[203,226],8,5)
      break
    case 'split':
      h=[187,153+42*t]; s=[197,88+42*t]; k=[219+19*t,182-8*t]; f=[232,226]
      leg(h,[151+24*t,184+37*t],[107,name.includes('Bulgarian')?162:226],3)
      if(name.includes('Bulgarian')) equipment([81,169],[123,169],11)
      e=[199,s[1]+34]; p=[201,s[1]+66]; load=db?11:0
      break
    case 'thrust':
      equipment([90,158],[154,158],12); equipment([113,158],[113,225])
      h=[205,149+50*t]; s=[140,143]; face=[118,126]; k=[262,154+12*t]; f=[265,226]
      e=[170,152+21*t];p=h;load=23
      break
  }
  if(front) return
  leg(h,k,f); body(h,s); head(face||[s[0]+(s[0]-h[0])*.25,s[1]-24]); arm(s,e,p)
  if(load) plate(p,load)
}

// Static muscle focus cards for exercises without a dedicated form loop.
for (const group of new Set(catalog.map(x=>x.muscleGroup))) {
  ctx.fillStyle='#121521'; ctx.fillRect(0,0,W,H)
  const color = region => group===region || group==='CARDIO' ? 7 : 5
  head([200,39])
  line([200,76],[200,142],22,color('CORE'))
  for (const q of [-1,1]) {
    const shoulder=[200+q*36,76], elbow=[200+q*51,111], knee=[200+q*21,186]
    line([200,76],shoulder,18,color('CHEST'))
    line([200+q*26,83],[200+q*9,111],12,color('BACK'))
    line(shoulder,elbow,12,color('ARMS'))
    line(elbow,[200+q*71,139],9,color('ARMS'))
    dot(shoulder,10,color('SHOULDERS'))
    leg([200+q*8,142],knee,[200+q*31,226],color('LEGS'))
  }
  fs.writeFileSync(root+'forms/'+group+'.png', ctx.canvas.toBuffer('image/png'))
}
const index={}
for(const [type,names] of Object.entries(motions)) {
  for(const name of names.split('|')) {
    if(!catalog.some(x=>x.name===name)) throw Error(name)
    const gif=GIFEncoder()
    for(let i=0;i<32;i++) {
      const t=(1-Math.cos(i*Math.PI/16))/2
      draw(type,name,t)
      const frame=applyPalette(ctx.getImageData(0,0,W,H).data,rgb)
      gif.writeFrame(frame,W,H,{palette:rgb,delay: i===16 && name.includes('Pause')?600:80})
    }
    gif.finish()
    const file=name.toLowerCase().replace(/[^a-z0-9]+/g,'-')+'.gif'
    fs.writeFileSync(root+'forms/'+file,gif.bytes())
    index[name.toLowerCase()]=file
  }
}
fs.writeFileSync(root+'forms.json',JSON.stringify(index,null,2)+'\n')
console.log(Object.keys(index).length+' animations')
