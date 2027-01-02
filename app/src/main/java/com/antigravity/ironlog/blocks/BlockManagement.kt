package com.antigravity.ironlog.blocks

import com.antigravity.ironlog.data.local.Equipment
import java.time.LocalDate

// Calendar assignments are projected from the running block. Archiving removes
// them together, without deleting history or touching manual calendar rows.
fun Block.cancelSchedule():Block {
    require(status=="active" || status=="paused")
    return copy(status="archived",paused=null)
}

fun Block.resetSchedule(today:LocalDate,protected:Set<String>,equipment:Equipment):Block{
    require(status=="active" || status=="paused")
    val baseline=previous.firstOrNull()?:plan
    val start=LocalDate.parse(baseline.slots.first().date)
    val defaults=Block.create(source,start,initial,equipment).upgradeFinish(start.toString(),emptySet(),equipment,false)
    val fixed=plan.slots.filter{it.date<today.toString() || link(it) in protected}
    val used=fixed.map{it.token}.toSet()
    val occupied=fixed.map{it.date}.toSet()
    val future=defaults.plan.slots.mapNotNull{slot->
        val old=baseline.slots.firstOrNull{it.day==slot.day}
        if(old?.token in used || slot.date<today.toString())return@mapNotNull null
        require(slot.date !in occupied){"An active, completed or manual date conflicts with the original schedule."}
        slot.copy(token=old?.token?:slot.token)
    }
    val restored=(fixed+future).sortedBy{it.date}
    require(restored.isNotEmpty()){"No original dates remain."}
    return copy(plan=defaults.plan.copy(slots=restored),adaptive="Assisted",lockedLifts=emptySet(),
        previous=emptyList(),finishVersion=defaults.finishVersion,
        adjustments=adjustments.filter{it.heavy==null}+plan.maxes.mapNotNull{(key,m)->
            val base=initial.getValue(key)
            if(m==base)null else Adjustment(key,m.value/m.factor*base.factor,base.value,"Reset to starting max",today.toString(),unit=base.unit)
        }).checked()
}
