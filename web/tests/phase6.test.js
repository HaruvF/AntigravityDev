import test from 'node:test'
import assert from 'node:assert/strict'
import {start,initial,templateEx} from '../src/core.js'
import {csv,restore,backup} from '../src/backup.js'
import {importCsv} from '../src/history.js'
const session=(id,start)=>({id,start,end:start+60000,name:'Day',ex:[{name:'Bench',notes:'session',sets:[{w:110,r:0,t:32,targetReps:5,done:true}]}]})
const rows=[session('a',1712123456789),session('b',1712123756789)]
test('failed attempt repeats target, no session note',()=>{
 assert.equal(start(rows[0]).ex[0].sets[0].r,5)
 assert.ok(!templateEx(rows[0])[0].notes)
})
test('same day CSV retains identity and time',()=>{
 const parsed=importCsv(csv(rows),[])
 assert.deepEqual(parsed.map(w=>[w.id,w.start]),rows.map(w=>[w.id,w.start]))
 assert.equal(importCsv(csv(rows),parsed).length,0)
})
test('reject duplicate archive IDs',()=>{
 const d=initial([]);d.history=[rows[0],rows[0]]
 assert.throws(()=>restore(JSON.parse(backup(d))))
})
import {attempt,recommendations} from '../src/progression.js'
import {readFileSync} from 'node:fs'
test('intent excludes overrides and future targets',()=>{
 for(const line of readFileSync(new URL('../../app/src/test/resources/accepted.csv',import.meta.url),'utf8').trim().split('\n').slice(1)){
 const [r,w,t,result]=line.split(',')
 const row={id:'s',intent:{name:'Bench',row:'s',batch:'a',count:1,rule:'READY',load:102.5,step:2.5,reps:8,band:'5-8',role:0,sourceTime:1},w:+w,r:+r,t:+t,targetReps:8,done:true,rpe:10}
 const out=attempt([row],2,'5-8')
 assert.equal(out?out.hit?'hit':'miss':'exclude',result)
 assert.equal(attempt([row],1,'5-8'),null)
 }
})
test('prior attributed misses temper a baseline increase',()=>{
 const d=initial([]),day=86400000;
 for(let i=1;i<=6;i++){
 const s={w:100,r:i<=3?4:8,t:0,done:true,targetReps:5,id:String(i)}
 d.history.unshift({name:'A',start:i*day,end:i*day+1,ex:[{name:'Bench',notes:'5-8',sets:[s]}]})
 }
 const at=n=>recommendations(d,new Map(),n*day+1).get('Bench')
 assert.equal(at(6).status,'READY')
 for(const w of d.history.slice(3)){const s=w.ex[0].sets[0];s.intent={name:'Bench',row:s.id,batch:s.id,count:1,rule:'READY',load:100,step:2.5,reps:5,band:'5-8',role:0,sourceTime:w.start-1}}
 assert.notEqual(at(6).status,'READY')
 assert.match(at(6).reason,/0 of 3/)
 assert.equal(at(1),undefined)
})
