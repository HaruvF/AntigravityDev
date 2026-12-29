package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.*
import com.antigravity.ironlog.util.Rotation
import java.time.*

fun calendarId(date:LocalDate,id:Long)="calendar:$date:$id"

fun canCopyCalendar(entries:List<ScheduledWorkoutEntity>,existing:Set<String>,block:Block?,rotation:Rotation)=
    entries.distinctBy{it.dateIso}.size==entries.size && entries.none{
        val d=LocalDate.parse(it.dateIso)
        it.dateIso in existing || block?.day(d)!=null || rotation.at(d)!=null || d in rotation.skip
    }

fun Block.protectedLinks(dates:Collection<String>)=plan.slots.filter{it.date in dates}.map{link(it)}.toSet()

data class Agenda(val block:Block?,val rotation:Rotation,val manual:Map<String,Long>,
    val templates:Map<Long,WorkoutTemplateWithExercises>,val history:List<WorkoutWithSets>,val zone:ZoneId,val live:WorkoutWithSets?=null){
    val linked=history.mapNotNull{it.workout.exchangeId?.let{key->key to it}}.toMap()
    val byDate=history.groupBy{Instant.ofEpochMilli(it.workout.startedAtEpochMs).atZone(zone).toLocalDate()}
    fun activeOn(date:LocalDate):Boolean{
        val w=live?.workout?:return false
        return Instant.ofEpochMilli(w.startedAtEpochMs).atZone(zone).toLocalDate()==date ||
            block?.day(date)?.let{block.link(it)==w.exchangeId}==true ||
            w.exchangeId?.startsWith("calendar:$date:")==true
    }
    fun day(date:LocalDate,underlying:Boolean=false):Day {
        val override=manual[date.toString()].takeUnless{underlying}
        val slot=block?.day(date)
        val row=slot?.let{block!!.rows(it).first()}
        val id=override?:if(slot==null)rotation.at(date) else null
        val template=templates[id]
        val actual=byDate[date].orEmpty()
        val assigned=if(id!=null)linked[calendarId(date,id)]?:actual.find{it.workout.sourceTemplateId==id && it.workout.exchangeId?.startsWith("calendar:")!=true}
            else slot?.let{linked[block!!.link(it)]}
        return Day(date,slot,template,override!=null,if(id!=null)template?.template?.title else row?.session,
            if(id!=null)id==0L else row?.recovery==true,
            override==null && slot!=null && block!!.isDeload(slot),assigned,(actual+listOfNotNull(assigned)).distinctBy{it.workout.id})
    }
}
data class Day(val date:LocalDate,val slot:Slot?,val template:WorkoutTemplateWithExercises?,val manual:Boolean,
    val title:String?,val rest:Boolean,val deload:Boolean,val completed:WorkoutWithSets?,val sessions:List<WorkoutWithSets>){
    val pending get()=title!=null && !rest && completed==null
    fun missed(today:LocalDate)=pending && date<today
    fun status(today:LocalDate)=listOfNotNull(if(sessions.isNotEmpty())"Completed" else null,when{
        rest->"Rest";missed(today)->"Missed";pending->"Scheduled";else->null
    },if(deload)"Deload" else null,title).joinToString(" · ")
}
