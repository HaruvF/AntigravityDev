package com.antigravity.ironlog.util

import org.json.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit.DAYS

/** Each edit replaces future rules only. Zero denotes rest, null denotes no assignment. */
data class Cycle(val from:LocalDate,val days:List<Long>,val pos:Int=0,val repeat:Boolean=true,
                 val paused:Boolean=false,val holds:Set<LocalDate> = emptySet()){
    init { require(days.isEmpty() && pos==0 || pos in days.indices);require(days.all { it>=0 }) }
    fun elapsed(date:LocalDate)=DAYS.between(from,date).toInt()-holds.count { it<date }
    fun index(date:LocalDate):Int? {
        if(date<from || days.isEmpty())return null
        val n=if(paused)0 else elapsed(date)
        if(!repeat && n>=days.size)return null
        return (pos+n)%days.size
    }
    fun at(date:LocalDate)=if(paused)null else index(date)?.let { days[it] }
    fun boundary(n:Int):LocalDate {
        var end=from.plusDays(n.toLong())
        for(h in holds.sorted()) if(h<end)end=end.plusDays(1)
        return end
    }
}

data class Rotation(val rules:List<Cycle> = emptyList(),val skip:Set<LocalDate> = emptySet(),val preference:String=""){
    fun rule(d:LocalDate)=rules.lastOrNull { it.from<=d }
    fun at(d:LocalDate)=if(d in skip)null else rule(d)?.at(d)
    fun change(c:Cycle)=copy(rules=rules.filter { it.from<c.from }+c)
    fun shift(d:LocalDate)=copy(rules=rules.map { if(it==rule(d)) it.copy(holds=it.holds+d) else it })
    fun closed(today:LocalDate):TrainingWindow? {
        for(i in rules.indices.reversed()){
            val c=rules[i]
            if(c.from>=today||c.paused||c.days.isEmpty())continue
            val until=minOf(today,rules.getOrNull(i+1)?.from ?: today)
            val n=(c.elapsed(until)/c.days.size).coerceAtMost(if(c.repeat) Int.MAX_VALUE else 1)
            if(n<1)continue
            val end=c.boundary(n*c.days.size)
            return TrainingWindow(c.from,end,7.0/DAYS.between(c.from,end))
        }
        return null
    }
    fun encode()=JSONObject().put("rules",JSONArray(rules.map { c->
        JSONObject().put("from",c.from.toString()).put("days",JSONArray(c.days)).put("pos",c.pos)
            .put("repeat",c.repeat).put("paused",c.paused).put("holds",JSONArray(c.holds.map { it.toString() }))
    })).put("skip",JSONArray(skip.map { it.toString() })).put("preference",preference).toString()
    companion object {
        fun decode(raw:String):Rotation {
            if(raw.isBlank())return Rotation()
            val root=JSONObject(raw)
            fun dates(obj:JSONObject,key:String):Set<LocalDate>{
                val a=obj.getJSONArray(key)
                return (0 until a.length()).map { LocalDate.parse(a.getString(it)) }.toSet()
            }
            val a=root.getJSONArray("rules")
            val rules=(0 until a.length()).map { i->
                val obj=a.getJSONObject(i)
                val days=obj.getJSONArray("days")
                val start=LocalDate.parse(obj.getString("from"))
                Cycle(start,(0 until days.length()).map { days.getLong(it) },obj.getInt("pos"),
                    obj.getBoolean("repeat"),obj.getBoolean("paused"),dates(obj,"holds").also { require(it.all { d->d>=start }) })
            }
            require(rules.zipWithNext().all { it.first.from<it.second.from })
            return Rotation(rules,dates(root,"skip"),root.optString("preference"))
        }
    }
}
