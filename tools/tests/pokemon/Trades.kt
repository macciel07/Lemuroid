import com.swordfish.lemuroid.app.shared.pokemon.*
import java.io.File
import java.util.Random
fun line(e:Entity)="${e.national};${e.level};${e.nickname};${e.item};${e.form};${if(e.isShiny)1 else 0};${e.trainer}"
fun describe(s:PokemonSave)="${s.trainer}\t${s.hours}:${s.minutes}\t${s.badges}\t${s.caught}/${s.seen}\t"+s.party.joinToString(" , "){line(it)}
fun main(a:Array<String>){ val t=PokemonData(File(a[2]).inputStream()); val files=File(a[0]).listFiles()!!.filter{it.name.endsWith(".sav")}.sortedBy{it.name}
 var bad=0; val saves=files.mapNotNull{f-> val s=PokemonSave.open(f.readBytes(),t); if(s==null){println("NAO ABRE ${f.name}");bad++;null} else {val want=File(f.path+".txt").readText().trimEnd('\n'); val got=describe(s); if(got!=want){println("${f.name}\n  quer $want\n  tem  $got");bad++}; f to s}}
 println("leitura: ${files.size} arquivos, $bad diferentes"); val out=File(a[1]); out.deleteRecursively(); out.mkdirs(); val r=Random(5); var done=0; var evo=0; val why=HashMap<String,Int>()
 for((f,s) in saves) for((g,_) in saves) { if(f.name>=g.name||s.game.generation>5) continue; val x=PokemonSave.open(f.readBytes(),t)!!; val y=PokemonSave.open(g.readBytes(),t)!!; if(Trade.problem(x,y)!=null) continue
  repeat(3){ val i=r.nextInt(x.party.size); val j=r.nextInt(y.party.size); val p=Trade.problem(x.party[i],y)?:Trade.problem(y.party[j],x); if(p!=null){why.merge(p.name,1,Int::plus)} else { val (k,l)=Trade.run(x,i,y,j,t); done++; listOf(k,l).forEach{if(it.evolvedInto!=null)evo++} } }
  val n="${f.nameWithoutExtension}-${g.nameWithoutExtension}"; for((z,w) in listOf("a" to x,"b" to y)){ val b=w.export(); File(out,"$n.$z.sav").writeBytes(b); val back=PokemonSave.open(b,t); if(back==null||describe(back)!=describe(w)) println("RELER $n $z"); File(out,"$n.$z.mine").writeText(describe(w)+"\n") } }
 println("trocas $done, evolucoes $evo, recusas $why") }
