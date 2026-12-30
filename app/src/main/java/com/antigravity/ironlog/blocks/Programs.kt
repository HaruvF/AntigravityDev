package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.data.model.*
import com.antigravity.ironlog.util.LiftingMath
import kotlinx.serialization.*
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.util.UUID
import kotlin.math.*

val modes=listOf("powerlifting","powerbuilding","bodybuilding")
val lifts=mapOf("squat" to "Barbell Squat","bench" to "Barbell Bench Press - Medium Grip","deadlift" to "Barbell Deadlift")
val cues=mapOf("squat" to "Brace before descent","bench" to "Bar over wrist","deadlift" to "Take the slack out")
val extraLifts=mapOf("Long Pause Bench Press" to "CHEST","Single-Arm Cable Overhead Extension" to "ARMS","Dumbbell Romanian Deadlift" to "LEGS")
fun String.dashes()=replace(Regex("[−–—]"),"-")
fun String.bounds()=dashes().removeSuffix("+").split("-").mapNotNull { it.trim().toDoubleOrNull() }
fun String.numeric()=trim().replace(',','.').toDoubleOrNull()?.takeIf { it.isFinite() && it>0 && it<=2000 }
@Serializable data class Rx(val day:Int,val stage:Int,val session:String,val order:String,val exercise:String,
    val role:String,val sets:Int,val reps:String,val base:String="",val percent:Double?=null,
    val rir:String="",val rest:String="",val cue:String="",val load:Double?=null,val unit:String="",val key:String=""){
    val recovery get()=role.equals("rest",true)
    val low get()=reps.bounds().first().toInt()
    val high get()=reps.bounds().last().toInt()
    val tags get()=when {
        role.equals("warmup",true) || role.equals("warm-up",true)->1
        role.startsWith("Attempt ")->2
        exercise.contains("back-off",true)||exercise.contains("backoff",true)||role.contains("backoff",true)->4
        exercise.contains("top ",true)||role.contains("heavy strength",true) && reps=="2"||role.contains("top",true)||percent!=null && reps=="1"->2
        else->0
    }
    val seconds get()=restSeconds(rest)
    fun validate(i:Int){
        fun check(b:Boolean,msg:String){ require(b){"Row $i · $msg"} }
        check(day in 1..366 && stage in 1..366 && session.isNotBlank() && order.isNotBlank() && role.isNotBlank(),"day, stage, session, role or order")
        check((base.isEmpty() && percent==null)||(base in lifts && percent!=null && percent in 1.0..150.0),"use base and percent, e.g. bench and 72.5")
        check(if(load==null)unit.isEmpty() else percent==null && load in 0.0..2000.0 && unit in listOf("kg","lb"),"fixed load needs kg or lb and no percentage")
        if(recovery) {check(sets==0 && reps.isEmpty() && load==null && percent==null,"rest needs zero sets and no load or reps");return}
        check(exercise.isNotBlank() && sets in 1..30 && reps.dashes().matches(Regex("""\d{1,3}(-\d{1,3})?""")) && low in 1..high && high<=100,"exercise, sets or rep range")
        check(rir.isBlank() || rir.equals("Pump",true) || (rir.dashes().matches(Regex("""\d+(\.\d+)?(-\d+(\.\d+)?)?\+?""")) && rir.bounds().let{it.first()<=it.last() && it.last()<=10}),"invalid RIR")
        check(rest.isBlank() || seconds!=null,"use a rest such as 2–3 min")
    }
}
fun restSeconds(raw:String):Int? {
    val match=Regex("""^(\d+(?:\.\d+)?)(?:\s*-\s*(\d+(?:\.\d+)?))?\s*(min(?:utes?)?|s(?:ec(?:onds?)?)?)$""",RegexOption.IGNORE_CASE).matchEntire(raw.dashes().trim())?:return null
    val (lo,hi,u)=match.destructured
    val n=hi.toDoubleOrNull()?:lo.toDouble()
    if(n<lo.toDouble())return null
    return (lo.toDouble()*if(u.startsWith("m",true))60 else 1).roundToInt().takeIf{it in 5..600}
}
@Serializable data class Program(val schema:Int=1,val mode:String,val days:Int,val rotationDays:Int,val rows:List<Rx>,
    val inputs:Map<String,Double> = emptyMap(),val step:Double?=null,val custom:Boolean=false){
    val required get()=rows.map{it.base}.filter{it.isNotBlank()}.distinct()
    fun checked():Program{
        require(rows.any{!it.recovery}){"Add a training day"}
        require(schema==1 && mode in modes && days in 1..366 && rows.size in 1..2000 && rotationDays>0)
        rows.forEachIndexed{i,r->r.validate(i+2)}
        require(rows.map{it.day}.distinct()==(1..days).toList() && rows.zipWithNext().all{it.first.day<=it.second.day}){"Include each day in order, starting at 1"}
        rows.groupBy{it.day}.forEach{(day,g)->
            require(g.map{it.order.uppercase()}.distinct().size==g.size && g.map{it.stage to it.session}.distinct().size==1 && (g.size==1 || g.none{it.recovery}) && g.sumOf{it.sets}<=150){"Day $day · duplicate order, inconsistent session or mixed rest"}
        }
        return this
    }
    fun mapped(names:Map<String,String>,catalog:List<ExerciseCatalogEntity>):Program{
        val index=catalog.groupBy{it.name.lowercase()}
        return copy(rows=rows.map{r->r.copy(key=names[r.exercise]?:index[r.exercise.lowercase()]?.singleOrNull()?.name.orEmpty())})
    }
    fun quick(day:Int,title:String)=copy(days=1,rows=rows.filter{it.day==day}.map{
        it.copy(day=1,session=title,reps=if(mode=="bodybuilding" && it.reps.dashes()!="12-15")"8-12" else it.reps)
    })
}
@Serializable data class Max(val value:Double,val step:Double,val unit:String,val source:String){
    val factor get()=if(unit=="lb")WeightUnit.LB.kgToUnitFactor else 1.0
    fun weight(p:Double,e:Equipment):Double {
        val target=java.math.BigDecimal.valueOf(value).multiply(java.math.BigDecimal.valueOf(p))
            .divide(java.math.BigDecimal.valueOf(step).movePointRight(2),0,java.math.RoundingMode.HALF_UP).toDouble()*step/factor
        if(target<e.barKg)return 0.0
        val feasible=LiftingMath.load(target,e).total
        return if(abs(feasible-target)>maxOf(step/factor, target*.05))0.0 else feasible
    }
}
@Serializable data class Slot(val date:String,val day:Int,val token:String=UUID.randomUUID().toString(),
    val weights:Map<String,Double> = emptyMap(),val locked:Boolean=false,val original:Map<String,Double> = emptyMap(),val finish:List<Rx> = emptyList(),val swaps:Map<String,Swap> = emptyMap())
@Serializable data class Plan(val maxes:Map<String,Max>,val slots:List<Slot>,val goals:Map<String,Double> = emptyMap())
@Serializable data class Block(val source:Program,val initial:Map<String,Max>,val plan:Plan,
    val id:String=UUID.randomUUID().toString(),val status:String="active",val previous:List<Plan> = emptyList(),val paused:String?=null,
    val adaptive:String="Assisted",val lockedLifts:Set<String> = emptySet(),
    val adjustments:List<Adjustment> = emptyList(),val reviewed:Set<String> = emptySet(),val finishVersion:Int=0){
    fun link(s:Slot)="block:$id:${s.token}"
    fun rows(s:Slot)=rawRows(s).map{r->s.swaps[r.order]?.let{r.copy(exercise=it.name,key=it.name,cue="") }?:r}
    fun rawRows(s:Slot)=if(s.finish.isNotEmpty())s.finish else if(s.day==0)listOf(Rx(0,1,"Recovery","1","Optional mobility","rest",0,"")) else source.rows.filter{it.day==s.day}
    fun recovery(date:String,done:Set<String>):Block{
        val shifted=shift(date,1,done)
        return shifted.copy(plan=shifted.plan.copy(slots=(shifted.plan.slots+Slot(date,0)).sortedBy{it.date})).checked()
    }
    fun toggleLock(s:Slot)=copy(plan=plan.copy(slots=plan.slots.map{if(it==s)it.copy(locked=!it.locked) else it}))

    fun day(date:LocalDate)=plan.slots.find{it.date==date.toString()}
    fun record()=BlockRecord(id,status,Json.encodeToString(this))
    fun revise(next:Plan)=if(next==plan)this else copy(plan=next,previous=previous+plan)
    fun modify(maxes:Map<String,Max>,from:String,done:Set<String>,e:Equipment,goals:Map<String,Double> = plan.goals)=revise(plan.copy(maxes=maxes,goals=goals,slots=plan.slots.map{s->
        if(s.date<from || s.locked || link(s) in done)s else s.copy(weights=s.weights+rows(s).mapNotNull{r->
            if(r.percent!=null && r.order !in s.swaps && (maxes[r.base]!=plan.maxes[r.base] || r.role=="Attempt 2 · goal" && goals[r.base]!=plan.goals[r.base])) r.order to r.planned(maxes.getValue(r.base),e,goals) else null
        })
    }))
    fun undo(today:String,done:Set<String>):Block{
        val old=previous.last()
        val keep=plan.slots.filter{it.date<today || link(it) in done || it.locked}
        val rest=old.slots.filter{it.date>=today && keep.none{k->k.token==it.token}}
        require(plan.slots.none { s->s.date>=today && old.slots.any{it.token==s.token && it.date<today} && s !in keep }){"Undo would move pending work into the past"}
        return copy(plan=old.copy(slots=(keep+rest).sortedBy{it.date}),previous=previous.dropLast(1)).checked()
    }
    fun shift(from:String,days:Long,done:Set<String>)=revise(plan.copy(slots=plan.slots.map{
        if(it.date<from || link(it) in done || it.locked)it else it.copy(date=LocalDate.parse(it.date).plusDays(days).toString())
    })).checked()
    fun stage(from:String,deload:Boolean,done:Set<String>):Block {
        val first=plan.slots.first{it.date==from}
        val stage=if(deload)source.rows.maxOf{it.stage} else rows(first).first().stage
        val new=source.rows.filter{it.stage==stage}.map{it.day}.distinct()
        val head=plan.slots.filter{it.date<from}
        val tail=plan.slots.drop(head.size)
        require(tail.none{link(it) in done || it.locked}){"Pick a date after locked work"}
        val base=LocalDate.parse(from)
        val add=new.mapIndexed{i,n->plan.slots.first{it.day==n}.copy(date=base.plusDays(i.toLong()).toString(),token=UUID.randomUUID().toString(),locked=false)}
        val shifted=if(deload)emptyList() else tail.map{it.copy(date=LocalDate.parse(it.date).plusDays(new.size.toLong()).toString())}
        return revise(plan.copy(slots=head+add+shifted)).checked()
    }
    fun checked():Block{
        source.checked()
        require(adaptive in listOf("Fixed","Assisted","Automatic"))
        require((paused==null || LocalDate.parse(paused).year in 1900..2300) && (status!="paused" || paused!=null))
        require(status=="draft" || source.required.all{it in plan.maxes})
        require(status in listOf("active","paused","draft","archived") && id.isNotBlank())
        for(p in previous+plan){
            require(p.slots.isNotEmpty() && p.slots.size<=730 && p.slots.distinctBy{it.token}.size==p.slots.size)
            require(p.slots.zipWithNext().all{it.first.date<it.second.date}){"Dates overlap. Move later or choose another day."}
            p.slots.forEach{
                LocalDate.parse(it.date)
                require(it.finish.size<=30 && it.finish.all{r->r.day==it.day && r.stage in 4..5})
                require(it.swaps.all{(order,x)->x.name.isNotBlank() && x.kg in 0.0..2000.0 && x.reps in 1..100 && rawRows(it).any{r->r.order==order}})
                require(p.goals.all{(base,value)->base in lifts && value in .01..2000.0})
                it.finish.forEachIndexed{i,r->r.validate(i+1)}
                require(it.day in 0..source.days && it.weights.values.all{w->w.isFinite()&&w in 0.0..3000.0})
                if(status!="draft")require(rows(it).all{r->r.recovery || r.key.isNotBlank() && (r.percent==null && r.load==null || r.order in it.weights)})
            }
            require(p.maxes.values.all{it.value in 0.01..2000.0 && it.step in 0.01..500.0 && it.unit in listOf("kg","lb")})
        }
        return this
    }
    companion object{
        fun create(p:Program,start:LocalDate,maxes:Map<String,Max>,e:Equipment):Block{
            val slots=p.checked().rows.groupBy{it.day}.map{(n,g)->
                Slot(start.plusDays(n-1L).toString(),n,weights=g.mapNotNull{r->
                    val kg=when{
                        r.load!=null->r.load/if(r.unit=="lb")WeightUnit.LB.kgToUnitFactor else 1.0
                        r.percent!=null->maxes[r.base]?.weight(r.percent,e)
                        else->null
                    }
                    kg?.let{r.order to it}
                }.toMap())
            }
            return Block(p,maxes,Plan(maxes,slots.map{it.copy(original=it.weights)}))
        }
    }
}
fun BlockRecord.decode()=Json.decodeFromString<Block>(payload).also{require(it.id==id && it.status==status)}
