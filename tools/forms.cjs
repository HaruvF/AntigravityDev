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
const W = 640, H = 416
const ctx = createCanvas(W,H).getContext('2d')
ctx.scale(W/400,H/260)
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
  dot(p,r+1,0); dot(p,r,7); dot(p,r*.86,9); dot(p,r*.65,7)
  dot(p,r*.42,0); dot(p,r*.28,8); dot(p,r*.13,2)
}
function equipment(a,b,w=8) { line(a,b,w,3) }
function joint(a,b,l1,l2,bend) {
  // Intersection of the two limb-length circles, projected in the sagittal plane.
  const dx=b[0]-a[0], dy=b[1]-a[1], d=Math.max(.01,Math.hypot(dx,dy))
  const along=(d*d+l1*l1-l2*l2)/(2*d)
  const offset=bend*Math.sqrt(Math.max(0,l1*l1-along*along))
  return [a[0]+(along*dx-offset*dy)/d,a[1]+(along*dy+offset*dx)/d]
}
function stack(x,y,t) {
  equipment([x,228],[x,y],6)
  line([x-9,y+8],[x-9,224],2,2)
  for(let i=0;i<6;i++) line([x-21,218-i*8-40*t],[x+4,218-i*8-40*t],6,i===5?7:3)
  dot([x,y],8,3);dot([x,y],4,0)
}
function head(p) {
  dot(p,16,6); dot(p,11,0)
  line([p[0]+5,p[1]-2],[p[0]+8,p[1]-2],3,8)
}
function body(h,s) {
  line(h,s,15); dot(s,10,6)
  line([s[0],s[1]+4],[s[0]*.63+h[0]*.37,s[1]*.63+h[1]*.37],19)
}
function leg(h,k,f,c=5,shoe=true) {
  line(h,k,13,c); line(k,f,9,c)
  const a = Math.atan2(f[1]-k[1], f[0]-k[0])-Math.PI/2
  if(shoe) line(f,[f[0]+16*Math.cos(a),Math.min(227,f[1]+16*Math.sin(a))],7,c)
  dot(k,4,7)
}
function arm(s,e,p,c=6) {
  line(s,e,13,0); line(e,p,11,0); line(s,e,10,c); line(e,p,8,c); dot(e,4,7); dot(p,5,8)
}
function seat(y=159) {
  equipment([157,y],[244,y],13); equipment([183,y],[183,230])
}
function draw(type,name,t) {
  ctx.fillStyle='#121521'; ctx.fillRect(0,0,400,260)
  for(let i=20;i<400;i+=20) for(let j=10;j<230;j+=20) dot([i,j],1,1)
  line([52,232],[348,232],3,2)
  const db = /Dumbbell|Hammer/.test(name)
  const seated = /Seated|Arnold|^Dumbbell Shoulder|^Barbell Shoulder/.test(name)
  let h=[180,148], s=[180,83], k=[184,187], f=[180,226], p,e
  let face, load=0, foot=true
  switch(type) {
    case 'bench': {
      const tilt = name.includes('Incline') ? 55 : 0
      equipment([108,164-tilt],[212,164],14); equipment([212,164],[252,164],14)
      equipment([125,170-tilt],[125,228]); equipment([235,170],[235,228])
      h=[215,149]; s=[150,149-tilt*.7]; face=[121,146-tilt]
      k=[266,158]; f=[256,225]; p=[150+22*t,s[1]-69+48*t]
      e=[p[0],p[1]+35]; load=db?12:21
      break
    }
    case 'squat': {
      const deep = /Full|Olympic/.test(name) ? 8 : 0
      const front = /Front|Goblet/.test(name)
      h=[185-(front?21:31)*t,139+(42+deep)*t]; f=[187,226]; k=joint(h,f,48,42,-1)
      s=[186+(front?-4:7)*t,76+(front?45:53)*t+deep*t]; p=[s[0]-7,s[1]]; e=[s[0]-29,s[1]+23]; load=19
      if (/Front|Goblet/.test(name)) { p=[s[0]+17,s[1]+3]; e=[s[0]+35,s[1]+16]; load=name.includes('Goblet')?12:18 }
      if (/Bodyweight/.test(name)) { p=[s[0]+67,s[1]]; e=[s[0]+33,s[1]]; load=0 }
      if(db) { e=[s[0],s[1]+32]; p=[s[0],s[1]+62]; load=11 }
      break
    }
    case 'hinge': {
      const stiff=/Romanian|Stiff/.test(name)
      const sumo=name.includes("Sumo")
      h=[189-(stiff?42:sumo?25:36)*t,139+(stiff?7:sumo?32:25)*t]
      s=[194+18*t,76+(stiff?48:60)*t]
      f=[189,226]; k=joint(h,f,47,41,-1); p=[205,s[1]+68]; e=[(s[0]+205)/2,s[1]+34]; load=db?13:26
      break
    }
    case 'row':
      h=[151,151]; s=[207,119]; k=[199,183]; f=[181,226]
      p=[207-27*t,186-43*t]; e=joint(s,p,34,34,1); load=db?13:20
      break
    case 'cableRow':
      h=[143,183]; s=[145+13*(1-t),116]; k=[207,166]; f=[256,219]
      p=[219-54*t,151]; e=joint(s,p,36,35,1)
      stack(316,70,t); equipment([277,225],[316,225]); dot([294,172],8,3)
      line(p,[294,172],2,8); line([294,172],[316,70],2,8); equipment([254,228],[271,192],7)
      equipment([109,195],[177,195],12)
      break
    case 'extend':
      seat(); h=[171,145]; s=[161,79]; k=[227,146]
      f=[227+66*Math.sin(t*Math.PI/2),146+66*Math.cos(t*Math.PI/2)]
      e=[149,113]; p=[158,153]; equipment(k,f,14); plate(f,13)
      break
    case 'lat': {
      // Fixed seat and thigh restraint. The handle descends in front of the face to the upper chest.
      h=[167,161]; k=[222,161]; f=[228,226]; s=[157-10*t,96+3*t]
      seat(175); equipment([215,146],[215,172],6)
      equipment([195,151],[224,151],12)
      stack(303,15,t); equipment([303,15],[202,15],5); dot([202,15],8,3)
      const wide=name.includes("Wide")
      p=[194-24*t,34+70*t]
      line([202,15],p,2,8); line([202,15],[303,15],2,8)
      e=[p[0]-17+(wide?12:5)*Math.sin(Math.PI*t),p[1]+34]
      if(/V-Bar|Neutral/.test(name)) line([p[0]-5,p[1]+4],[p[0]+7,p[1]-5],6,7)
      if(wide) line([p[0]-8,p[1]],[p[0]+8,p[1]],5,7)
      load=6
      break
    }
    case 'pull': {
      equipment([115,229],[115,53]); equipment([115,53],[207,53])
      p=[207,53]; s=[187-7*t,119-58*t]; h=[179,179-55*t]
      k=[212,209-55*t]; f=[168,222-55*t]
      e=[201-14*t,87]; load=6
      break
    }
    case 'press': case 'lateral': {
      if(seated) {
        seat(170); equipment([152,168],[147,77],10)
        h=[173,155]; k=[224,155]; f=[225,226]; s=[169,91]
      } else {
        h=[181,150]; s=[180,93]; f=[181,226]; k=[185,188]
      }
      if(type==='press') {
        const arnold=name.includes('Arnold')
        p=[s[0]+6+24*Math.sin(t*1.95)+(arnold?8*t:0),s[1]-69+68*t]
        e=[p[0]-(arnold?8*t:3),p[1]+34]
        if(arnold) line([p[0]-12*t,p[1]],[p[0]+12*t,p[1]],5,8)
        load=db?11:17
      } else {
        // Slight forward angle in the scapular plane; the arm foreshortens toward the viewer.
        const a=t*Math.PI/2
        e=[s[0]+5+9*t,s[1]+34*Math.cos(a)]
        p=[e[0]+10+7*t,e[1]+31*Math.cos(a)+4]
        load=10+3*t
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
      h=[193,179+31*t]; s=[261,151+49*t]; face=[287,s[1]-5]
      k=[139,201+17*t]; f=[88,225]; p=[260,226]; e=joint(s,p,38,38,1)
      break
    case 'dip':
      h=[185,132+41*t]; s=[204,71+41*t]; k=[196,171+40*t]; f=[152,190+33*t]
      p=[184,138]; e=joint(s,p,35,35,1); equipment(p,[184,227]); equipment([156,138],[218,138])
      break
    case 'calves':
      h=[180,148-12*t]; s=[180,82-12*t]; k=[182,187-12*t]; f=[182,226-12*t]
      e=[151,s[1]+24]; p=[175,s[1]]; load=name.includes('Barbell')?17:0
      if(!load) {e=[190,s[1]+34];p=[187,s[1]+66];load=db?10:0}
      if(name==='Standing Calf Raises') {
        stack(265,34,t); equipment([265,64-12*t],[174,64-12*t],9)
        equipment([174,64-12*t],[174,75-12*t],13)
      }
      foot=false; line(f,[203,226],8,5)
      break
    case 'split':
      if (name==='Split Squats') {
        const step=Math.sin(t*Math.PI/2)
        h=[188,119+53*t]; s=[194,56+53*t]; f=[190+43*step,202+24*t]
        k=joint(h,f,49,44,-1)
        const rear=[190-54*step,202+24*t]
        leg(h,joint(h,rear,51,46,-1),rear,3)
        p=[220,90+53*t]; e=[190,95+53*t]
        break
      }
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
  if(name.includes("Weighted")) {line(h,[h[0],h[1]+23],3,8); plate([h[0],h[1]+23],13)}
  leg(h,k,f,5,foot); body(h,s); head(face||[s[0]+(s[0]-h[0])*.25,s[1]-24]); arm(s,e,p)
  if(load) {
    plate(p,load)
    if(db && /Neutral|Hammer|Palms-In/.test(name)) {
      line([p[0]-10,p[1]],[p[0]+10,p[1]],5,8)
      for(const dx of [-11,11]) line([p[0]+dx,p[1]-8],[p[0]+dx,p[1]+8],6,7)
    }
  }
}

const index={}
for(const [type,names] of Object.entries(motions)) {
  for(const name of names.split('|')) {
    if(!catalog.some(x=>x.name===name)) throw Error(name)
    const gif=GIFEncoder()
    for(let i=0;i<48;i++) {
      const t=(1-Math.cos(i*Math.PI/24))/2
      draw(type,name,type==='hinge' && !/Stiff|Romanian/.test(name)?1-t:t)
      const frame=applyPalette(ctx.getImageData(0,0,W,H).data,rgb)
      gif.writeFrame(frame,W,H,{palette:rgb,delay: name.includes('Pause') && i===(type==='hinge'?7:24)?520:name.includes('Tempo') && i<24?100:60})
    }
    gif.finish()
    const file=name.toLowerCase().replace(/[^a-z0-9]+/g,'-')+'.gif'
    fs.writeFileSync(root+'forms/'+file,gif.bytes())
    index[name.toLowerCase()]=file
  }
}
fs.writeFileSync(root+'forms.json',JSON.stringify(index,null,2)+'\n')
console.log(Object.keys(index).length+' animations')
