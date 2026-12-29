package com.antigravity.ironlog.blocks

import android.util.Xml
import java.io.*
import java.util.zip.ZipInputStream
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.xmlpull.v1.XmlPullParser

/** Only local values are read. Formula text is compared against the reviewed layout, never evaluated. */
class BlockFiles(val asset:(String)->String) {
    val names by lazy { Json.decodeFromString<Map<String,String>>(asset("names.map")) }
    val programs by lazy { modes.associateWith{ Json.decodeFromString<Program>(asset("$it.json")).checked() } }
    val header="day,stage,session,order,exercise,role,sets,reps,base,percent,rir,rest,cue"
    fun export(p:Program?=null):String=buildString {
        append(header+",load,unit\r\n")
        p?.rows?.forEach{r->
            append(listOf(r.day,r.stage,r.session,r.order,r.exercise,r.role,r.sets,r.reps,r.base,r.percent,r.rir,r.rest,r.cue,r.load,r.unit).joinToString(","){field->
                val text=field?.toString().orEmpty()
                val safe=if(text.trimStart().firstOrNull() in listOf('=','+','-','@'))"'$text" else text
                "\""+safe.replace("\"","\"\"")+"\""
            }+"\r\n")
        }
    }
    fun current(b:Block):Program{
        val slots=b.plan.slots.associateBy{it.date}
        val start=java.time.LocalDate.parse(b.plan.slots.first().date)
        val count=java.time.temporal.ChronoUnit.DAYS.between(start,java.time.LocalDate.parse(b.plan.slots.last().date)).toInt()+1
        return b.source.copy(days=count,rows=(1..count).flatMap{n->
            val s=slots[start.plusDays(n-1L).toString()]
            if(s==null)listOf(Rx(n,1,"Recovery","1","Recovery","rest",0,""))
            else b.rows(s).map{r->
                val kg=s.weights[r.order]
                if(kg==null)r.copy(day=n) else r.copy(day=n,base="",percent=null,load=kg,unit="kg")
            }
        })
    }
    private fun csv(raw:String):List<List<String>> {
        val rows=mutableListOf<List<String>>()
        val row=mutableListOf<String>()
        val value=StringBuilder()
        var quoted=false
        var i=0
        val text=raw.removePrefix("\uFEFF").replace("\r\n","\n")+"\n"
        while(i<text.length){
            val c=text[i++]
            if(c=='"'){
                if(quoted && text.getOrNull(i)=='"'){value.append(c);i++}else quoted=!quoted
            }else if(!quoted && (c==','||c=='\n')){
                row+=value.toString().trim()
                value.clear()
                require(row.size<=15 && rows.size<=2001)
                if(c=='\n'){if(row.any{it.isNotEmpty()})rows+=row.toList();row.clear()}
            }else value.append(c)
        }
        require(!quoted){"Unclosed CSV quote"}
        return rows
    }
    private fun simple(data:List<List<String>>,mode:String):Program{
        val cols=data.firstOrNull()?.joinToString(",")
        require(cols==header || cols=="$header,load,unit"){"Expected Block headers · export a blank template"}
        val rows=data.drop(1).mapIndexed{i,line->
            fun col(k:Int)=line.getOrNull(k).orEmpty().trim()
            fun number(k:Int)=col(k).ifBlank{null}?.let{it.replace(',','.').toDoubleOrNull()?:error("Row ${i+2} · invalid number")}
            require(line.none{it.startsWith("=")} && line.all{it.length<=1024} && line.size<=data.first().size){"Row ${i+2} · values only"}
            Rx(col(0).toIntOrNull()?:0,col(1).toIntOrNull()?:0,col(2),col(3),col(4),col(5),col(6).toIntOrNull()?:-1,col(7),
                col(8).lowercase(),number(9),col(10),col(11),col(12),number(13),col(14).lowercase())
        }
        return Program(mode=mode,days=rows.lastOrNull()?.day?:0,rotationDays=if(mode=="powerlifting")7 else 8,rows=rows,custom=true).checked()
    }

    private fun InputStream.limited(limit:Int):ByteArray{
        val out=ByteArrayOutputStream()
        val buffer=ByteArray(8192)
        while(true){
            val n=read(buffer)
            if(n<0)break
            require(out.size()+n<=limit){"File exceeds block import limit"}
            out.write(buffer,0,n)
        }
        return out.toByteArray()
    }
    private fun ByteArray.xml(visit:(XmlPullParser)->Unit){
        val raw=decodeToString(throwOnInvalidSequence=true)
        require("<!DOCTYPE" !in raw && "<!ENTITY" !in raw)
        val p=Xml.newPullParser()
        p.setInput(StringReader(raw))
        while(p.next()!=XmlPullParser.END_DOCUMENT) if(p.eventType==XmlPullParser.START_TAG)visit(p)
    }
    private fun XmlPullParser.attr(key:String)=(0 until attributeCount).firstOrNull{getAttributeName(it)==key}?.let{getAttributeValue(it)}.orEmpty()
    fun read(input:InputStream,mode:String):Program {
        val bytes=input.limited(4_000_000)
        if(bytes.take(2)!=listOf(80.toByte(),75.toByte()))return simple(csv(bytes.decodeToString(throwOnInvalidSequence=true)),mode)
        val parts=mutableMapOf<String,ByteArray>()
        ZipInputStream(bytes.inputStream()).use{zip->
            var remaining=12_000_000
            while(true){
                val entry=zip.nextEntry?:break
                require(parts.size<128 && entry.name !in parts && !entry.name.contains("vbaProject",true))
                val item=zip.limited(remaining)
                remaining-=item.size
                parts[entry.name]=item
            }
        }
        val paths=mutableMapOf<String,String>()
        parts.getValue("xl/_rels/workbook.xml.rels").xml{p->
            if(p.name=="Relationship")paths[p.attr("Id")]="xl/"+p.attr("Target").removePrefix("/").removePrefix("xl/")
        }
        val sheets=mutableMapOf<String,String>()
        parts.getValue("xl/workbook.xml").xml{p->if(p.name=="sheet")sheets[p.attr("name")]=paths.getValue(p.attr("id"))}
        val strings=mutableListOf<String>()
        parts["xl/sharedStrings.xml"]?.xml{p->when(p.name){
            "si"->strings.add("")
            "t"->strings[strings.lastIndex]+=p.nextText()
        }}
        fun sheet(name:String):Map<String,String>{
            var ref=""
            var type=""
            val cells=mutableMapOf<String,String>()
            var size=0
            parts.getValue(sheets.getValue(name)).xml{p->
                when(p.name){
                    "c"->{
                        ref=p.attr("r")
                        type=p.attr("t")
                        require(ref.matches(Regex("[A-Z]{1,2}[0-9]{1,4}")) && ref.dropWhile{it.isLetter()}.toInt() in 1..2001 && ref !in cells && cells.size<32000)
                        cells[ref]=""
                    }
                    "f"->cells[ref]="="+p.nextText()
                    "v","t"->if(!cells[ref].orEmpty().startsWith("=")){
                        val v=p.nextText()
                        val text=if(type=="s")strings[v.toInt()] else if(type in listOf("","n"))v.removeSuffix(".0") else v
                        size+=text.length
                        require(size<=3_000_000 && text.length<=4096)
                        cells[ref]=cells[ref].orEmpty()+text
                    }
                }
            }
            return cells
        }
        if("Block" in sheets){
            val c=sheet("Block")
            require(c.keys.all{it.first() in 'A'..'O' && it[1].isDigit()})
            return simple((1..2001).map{i->('A'..'O').map{c["$it$i"].orEmpty()}.dropLastWhile{it.isBlank()}}.filter{it.isNotEmpty()},mode)
        }
        val layout=modes.map{Json.decodeFromString<Layout>(asset("$it.layout"))}.firstOrNull{it.table in sheets && it.log in sheets && it.setup in sheets}
            ?:error("Use a values-only sheet named Block")
        return original(layout,sheet(layout.table),sheet(layout.log),sheet(layout.setup))
    }
    @Serializable private data class Layout(val table:String,val log:String,val setup:String,val headers:List<List<String>>,val lines:List<Line>)
    @Serializable private data class Line(val i:Int,val j:Int,val day:Int,val order:String,val original:String,val tableCells:Map<String,String>,val logCells:Map<String,String>)
    private fun original(layout:Layout,t:Map<String,String>,l:Map<String,String>,s:Map<String,String>):Program{
        val mode=when(layout.table){"4-Week Pana Progression"->"powerlifting";"4-Week SBD Progression"->"powerbuilding";else->"bodybuilding"}
        val p=programs.getValue(mode)
        val bb=mode=="bodybuilding"
        layout.headers.forEachIndexed{n,headers->headers.forEachIndexed{k,v->
            require((if(n==0)t else l)["${'A'+k}4"].orEmpty()==v){"Unexpected ${layout.table} or log header at ${'A'+k}4"}
        }}
        fun Map<String,String>.cell(ref:String):String{
            val text=get(ref).orEmpty().trim()
            require(!text.startsWith("=")){"$ref · replace formula with a value or use Block format"}
            return text
        }
        fun Map<String,String>.num(ref:String)=cell(ref).toDoubleOrNull()?.takeIf{it.isFinite()}?:error("$ref · enter a number")
        val rows=mutableListOf<Rx>()
        val afterLog=layout.lines.maxOf{it.i}
        require(l.keys.none{it.startsWith("D") && it.drop(1).toIntOrNull()?.let{n->n>afterLog}==true && !l[it].isNullOrBlank()}){"Additional exercise rows · use the Block format"}
        for(day in 1..p.days){
            val stage=(day-1)/(if(bb)7 else p.rotationDays)+1
            for(line in layout.lines.filter{it.day==(day-1)%p.rotationDays+1}){
                val i=line.i
                val j=line.j
                fun edit(k:String):String? {
                    val v=l["$k$i"].orEmpty()
                    return if(v==line.logCells[k])null else l.cell("$k$i")
                }
                fun table(k:String)=if(j>0 && t["$k$j"].orEmpty()!=line.tableCells[k])t.cell("$k$j") else null
                require(edit("A")==null && table("A")==null && edit("E")==null){"Log row $i · use Block format to change the split"}
                require(edit("B")?.isNotBlank()!=false && edit("C")?.isNotBlank()!=false){"Log row $i · check session and order"}
                val source=p.rows.filter{it.order==line.order && (it.day-1)%p.rotationDays==line.day-1}
                val original=source.firstOrNull{it.day==day}?:source.first()
                var r=original.copy(day=day,stage=stage,session=l.cell("B$i"),order=l.cell("C$i"),exercise=edit("D")?:table("C")?:line.original)
                if(!r.recovery){
                    if(bb){
                        require(edit("G")==null){"G$i · edit the weekly sets table or use Block format"}
                        val sets=t.cell("${'F'+stage}$j").toIntOrNull()?:error("Plan row $j · integer sets required")
                        if(sets==0)continue
                        r=r.copy(sets=sets,reps=(edit("H")?:table("F")?:r.reps).dashes(),cue=edit("K")?:r.cue,
                            rir=(edit("I")?:s.cell("G${stage+5}")).removeSuffix(" RIR").dashes())
                    }else if(j>0){
                        require(listOf("F","G","H").all{edit(it)==null}){"Log row $i · edit the progression table or convert to Block"}
                        val col='F'+4*(stage-1)
                        val sets=t.cell("$col$j").toIntOrNull()?:error("$col$j · integer sets required")
                        if(sets==0)continue
                        r=r.copy(sets=sets,reps=t.cell("${col+1}$j"),percent=t.num("${col+2}$j").toBigDecimal().movePointRight(2).toDouble(),role=table("D")?:r.role)
                    }else{
                        require(edit("H")==null){"H$i · use Block for fixed loads"}
                        val sets=edit("F")?.toIntOrNull()?:if(edit("F")==null)r.sets else error("F$i · expected sets")
                        if(sets==0)continue
                        r=r.copy(sets=sets,reps=(edit("G")?:r.reps).dashes())
                    }
                    r=r.copy(rest=edit("J")?:if(!bb)table("E")?:r.rest else r.rest,
                        rir=edit("I")?.removeSuffix(" RIR")?.dashes()?:r.rir)
                }
                rows+=r
            }
        }
        return p.copy(rows=rows,inputs=if(bb)emptyMap() else lifts.keys.mapIndexedNotNull{i,key->
            val ref="B${6+i}"
            if(s.cell(ref).isBlank())null else key to s.num(ref).also{require(it in 0.01..2000.0){"Check $ref"}}
        }.toMap(),
            step=if(bb)null else s.num("B10")).checked()
    }
}
