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
