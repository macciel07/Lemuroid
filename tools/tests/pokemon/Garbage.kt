import com.swordfish.lemuroid.app.shared.pokemon.*
import java.io.File
fun main(a:Array<String>){val t=PokemonData(File(a[1]).inputStream());val r=java.util.Random(1);var n=0;var ok=0
 for(z in listOf(0,1,8192,0x8000,0x8010,0x10000,0x20000,0x20010,0x21001,0x40000,0x65600,0x76000,0x80000,0x100000))for(k in 0..2){val b=ByteArray(z);if(k==1)b.fill(-1);if(k==2)r.nextBytes(b);n++;if(PokemonSave.open(b,t)!=null)ok++}
 for(f in File(a[0]).listFiles()!!.filter{it.name.endsWith(".sav")})repeat(60){val b=f.readBytes();repeat(1+r.nextInt(40)){b[r.nextInt(b.size)]=r.nextInt().toByte()};n++;if(PokemonSave.open(b,t)!=null)ok++}
 println("$n tentativas com lixo sem quebrar, $ok ainda validas")}
