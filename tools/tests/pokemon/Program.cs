using System; using System.IO; using System.Linq; using System.Collections.Generic; using System.Text; using System.Buffers.Binary; using PKHeX.Core;
static class P {
 static PersonalInfo PI(int g,ushort s)=> g switch{1=>PersonalTable.Y[s],2=>PersonalTable.C[s],3=>PersonalTable.E[s],4=>PersonalTable.HGSS[s],_=>PersonalTable.B2W2[s]};
 static EvolutionTree T(int g)=> g switch{1=>EvolutionTree.Evolves1,2=>EvolutionTree.Evolves2,3=>EvolutionTree.Evolves3,4=>EvolutionTree.Evolves4,_=>EvolutionTree.Evolves5};
 static int Max(int g)=>new[]{0,151,251,386,493,649}[g];
 static void Data(string o){
  var n=GameInfo.GetStrings("en").specieslist; var sb=new StringBuilder();
  sb.Append("species=").Append(string.Join('|',n.Take(808).Select((x,i)=>i==0?"":x))).Append('\n');
  sb.Append("gen1=").Append(string.Join(',',Enumerable.Range(0,256).Select(i=>(int)SpeciesConverter.GetNational1((byte)i)))).Append('\n');
  sb.Append("gen3=").Append(string.Join(',',Enumerable.Range(0,412).Select(i=>(int)SpeciesConverter.GetNational3((ushort)i)))).Append('\n');
  string tab(Func<int,string> f,int c)=>string.Join(',',Enumerable.Range(0,c).Select(i=>{string s;try{s=f(i);}catch{s="";} return s.Length==1?((int)s[0]).ToString("x"):"";}));
  sb.Append("text1=").Append(tab(i=>StringConverter1.GetString(new byte[]{(byte)i,0x50},false),256)).Append('\n');
  sb.Append("text2=").Append(tab(i=>StringConverter2.GetString(new byte[]{(byte)i,0x50},2),256)).Append('\n');
  sb.Append("text3=").Append(tab(i=>StringConverter3.GetString(new byte[]{(byte)i,0xFF},2),256)).Append('\n');
  sb.Append("text4=").Append(tab(i=>{var b=new byte[4];BinaryPrimitives.WriteUInt16LittleEndian(b,(ushort)i);b[2]=b[3]=0xff;return StringConverter4.GetString(b);},0x1F0)).Append('\n');
  for(int g=1;g<=5;g++) for(ushort s=1;s<=Max(g);s++) foreach(var m in T(g).Forward.GetForward(s,0).ToArray()) if(m.Method.ToString().Contains("Trade")){
   var p=PI(g,m.Species); int ab(int i)=> p is IPersonalAbility a && i<a.AbilityCount ? a.GetAbilityAtIndex(i):0;
   int t1=p.Type1,t2=p.Type2;
   var kind=m.Method.ToString(); int arg=m.Argument; if(g==2) arg=s switch{61 or 79=>82,95 or 123=>143,117=>151,137=>172,_=>0};
   sb.Append($"evolve={g},{s},{(kind.Contains("Shelmet")?0:arg)},{m.Species},{p.HP},{p.ATK},{p.DEF},{p.SPE},{p.SPA},{p.SPD},{ab(0)},{ab(1)},{ab(2)},{t1},{t2},{kind}\n");}
  // national-dex-wide gender for the DS dex
  File.WriteAllText(o,sb.ToString());
 }
 static readonly (string,GameVersion)[] V={("rb",GameVersion.RD),("yellow",GameVersion.YW),("gs",GameVersion.GD),("crystal",GameVersion.C),("rs",GameVersion.R),("emerald",GameVersion.E),("frlg",GameVersion.FR),("dp",GameVersion.D),("pt",GameVersion.Pt),("hgss",GameVersion.HG),("bw",GameVersion.B),("b2w2",GameVersion.B2),("xy",GameVersion.X),("oras",GameVersion.OR),("sm",GameVersion.SN),("usum",GameVersion.US)};
 static string Line(PKM p)=>$"{p.Species};{p.CurrentLevel};{p.Nickname};{p.HeldItem};{p.Form};{(p.IsShiny?1:0)};{p.OriginalTrainerName}";
 static string Stats(PKM p)=>$"{p.Stat_HPCurrent}/{p.Stat_HPMax},{p.Stat_ATK},{p.Stat_DEF},{p.Stat_SPE},{p.Stat_SPA},{p.Stat_SPD}|ab{p.Ability}|fr{p.OriginalTrainerFriendship}";
 static int Badges(SaveFile s)=>s switch{SAV1 a=>a.Badges,SAV2 a=>a.Badges,SAV3 a=>a.Badges,SAV4HGSS a=>a.Badges|a.Badges16<<8,SAV4 a=>a.Badges,SAV5 a=>a.Misc.Badges,SAV6XY a=>a.Badges,SAV6AO a=>a.Badges,SAV7 a=>(int)a.Misc.Stamps,_=>0};
 static void SetBadges(SaveFile s,int v){switch(s){case SAV1 a:a.Badges=v&255;break;case SAV2 a:a.Badges=v;break;case SAV3 a:a.Badges=v&255;break;case SAV4HGSS a:a.Badges=(byte)v;a.Badges16=v>>8;break;case SAV4 a:a.Badges=(byte)v;break;case SAV5 a:a.Misc.Badges=v&255;break;case SAV6XY a:a.Blocks.Misc.Badges=v&255;break;case SAV6AO a:a.Blocks.Misc.Badges=v&255;break;case SAV7 a:a.Misc.Stamps=(uint)v&0x7fff;break;}}
 static string Describe(SaveFile s){
  int c=0,e=0;for(ushort i=1;i<=s.MaxSpeciesID;i++){if(s.GetCaught(i))c++;if(s.GetSeen(i))e++;}
  return $"{s.OT}\t{s.PlayedHours}:{s.PlayedMinutes}\t{System.Numerics.BitOperations.PopCount((uint)Badges(s))}\t{c}/{e}\t"+string.Join(" , ",Enumerable.Range(0,s.PartyCount).Select(i=>Line(s.GetPartySlotAtIndex(i))));}
 static void Make(string dir,int seed){
  var r=new Random(seed);Directory.CreateDirectory(dir);
  foreach(var (n,v) in V) for(int k=0;k<4;k++){
   var s=BlankSaveFile.Get(v,k%2==0?"Ash":"Gustavo"); if(v==GameVersion.YW||v==GameVersion.RB){} 
   if(s is SAV3 s3){ // fresh files have no sector ids
     var raw=new byte[0x20000]; var d=raw.AsSpan(); for(int slot=0;slot<2;slot++)for(int i=0;i<14;i++){int o=(slot*14+i)*0x1000;int id=(i+k*3)%14;BinaryPrimitives.WriteUInt16LittleEndian(d[(o+0xFF4)..],(ushort)id);BinaryPrimitives.WriteUInt32LittleEndian(d[(o+0xFF8)..],0x08012025);BinaryPrimitives.WriteUInt32LittleEndian(d[(o+0xFFC)..],(uint)(5+(slot==0&&k%2==0?1:slot==1&&k%2==1?1:0)));}
     for(int o=0;o<0x1C000;o+=0x1000)if(raw[o+0xFF4]==0){for(int q=0;q<8;q++)raw[o+q]=0xFF; if(v==GameVersion.E){raw[o+0xAC]=7;raw[o+0x900]=1;} if(v==GameVersion.FR)raw[o+0xAC]=1;}
     s=v==GameVersion.E?new SAV3E(raw):v==GameVersion.FR?new SAV3FRLG(raw):new SAV3RS(raw); s.Language=2; s.OT=k%2==0?"Ash":"Gustavo";
     var sm=((SAV3)s).Small; if(v==GameVersion.E)BinaryPrimitives.WriteUInt32LittleEndian(sm[0xAC..],0x1234567); if(v==GameVersion.E)sm[0x900]=1; if(v==GameVersion.FR)BinaryPrimitives.WriteUInt32LittleEndian(sm[0xAC..],1);
   }
   s.ID32=(uint)r.Next(1,60000); s.PlayedHours=r.Next(1,200);s.PlayedMinutes=r.Next(60); SetBadges(s,r.Next(0x7fff));
   int g=s.Generation; int cnt=r.Next(2,7); var ev=g<=5?Enumerable.Range(1,Max(g)).Where(x=>T(g).Forward.GetForward((ushort)x,0).ToArray().Any(m=>m.Method.ToString().Contains("Trade"))).ToArray():new int[0];
   for(int i=0;i<cnt;i++){
    var p=s.BlankPKM; ushort sp=(ushort)(ev.Length>0&&i<2?ev[r.Next(ev.Length)]:r.Next(1,s.MaxSpeciesID+1)); if(sp is 29 or 32)sp=25; p.Species=sp;
    if(p is GBPKM gb){gb.DV16=(ushort)r.Next(65536);} else {p.PID=(uint)r.NextInt64(1L<<32); p.Language=2; p.IV32s(r);}
    if(p.Format>=6)p.EncryptionConstant=(uint)r.NextInt64(1L<<32);
    p.ID32=(uint)r.NextInt64(p.Format<=2?65536:1L<<32); p.OriginalTrainerName=i==0?s.OT:"Misty";
    p.Gender=p.Format>=4?(byte)Math.Min(2,(int)EntityGender.GetFromPIDAndRatio(p.PID,p.PersonalInfo.Gender)):p.Gender;
    p.EXP=Experience.GetEXP((byte)r.Next(5,101),p.PersonalInfo.EXPGrowth);
    if(i%3==2){p.Nickname=new[]{"Bob","Zé 1","Rex-2","TOTO"}[r.Next(4)].Replace("é",g<3?"E":"é");p.IsNicknamed=true;} else {p.Nickname=SpeciesName.GetSpeciesNameGeneration(sp,2,(byte)g);p.IsNicknamed=false;}
    if(p is GBPKM q){q.EV_HP=r.Next(65536);q.EV_ATK=r.Next(65536);q.EV_DEF=r.Next(65536);q.EV_SPE=r.Next(65536);} else {p.EV_HP=r.Next(200);p.EV_SPA=r.Next(200);}
    if(g is >=2 and <=5 && i<2){var m=T(g).Forward.GetForward(sp,0).ToArray().Where(x=>x.Method.ToString().Contains("Trade")).ToArray(); if(r.Next(4)>0)p.HeldItem=g==2?sp switch{61 or 79=>82,95 or 123=>143,117=>151,137=>172,_=>112}:m[0].Method.ToString().Contains("Shel")?0:m[r.Next(m.Length)].Argument;}
    if(p.Format>=4) p.RefreshAbility(r.Next(2)); p.OriginalTrainerFriendship=(byte)r.Next(256); p.Move1=33; p.Move1_PP=20;
    p.ResetPartyStats(); if(p.Stat_HPMax>20)p.Stat_HPCurrent-=5; p.RefreshChecksum();
    s.SetPartySlotAtIndex(p,i,EntityImportSettings.None);
    s.SetDexPublic(p);
   }
   byte[] outb=s is SAV4 s4?Gen4(s4,k):s.Write().ToArray();
   if(s is SAV1||s is SAV2){ outb=outb.Take(0x8000).ToArray(); foreach(int o in s is SAV1?new[]{0x30C0}:v==GameVersion.C?new[]{0x2D10}:new[]{0x2D6C}) if(outb[o]==0)outb[o+1]=0xFF; if(s is SAV1){byte q=0;for(int j=0x2598;j<0x3523;j++)q+=outb[j];outb[0x3523]=(byte)~q;} else {int st=0x2009,en=v==GameVersion.C?0x2B82:0x2D68;ushort q=0;for(int j=st;j<=en;j++)q+=outb[j];foreach(int w in v==GameVersion.C?new[]{0x2D0D,0x1F0D}:new[]{0x2D69,0x7E6D})BinaryPrimitives.WriteUInt16LittleEndian(outb.AsSpan(w),q);}}
   if(g>=6) BinaryPrimitives.WriteUInt32LittleEndian(outb.AsSpan(outb.Length-0x1F0),0x42454546);
   var file=$"{dir}/{n}{k}.sav"; File.WriteAllBytes(file,outb);
   if(!SaveUtil.TryGetSaveFile(outb,out var back)) {Console.WriteLine($"RELEITURA FALHOU {n}{k}");continue;}
   File.WriteAllText(file+".txt",Describe(back)+"\n");
  }}
 static byte[] Gen4(SAV4 s,int k){ var d=new byte[0x80000]; var g=s.General.ToArray(); var st=((Memory<byte>)typeof(SAV4).GetField("StorageBuffer",System.Reflection.BindingFlags.NonPublic|System.Reflection.BindingFlags.Instance).GetValue(s)).ToArray();
   int so=s is SAV4HGSS?0xF700:g.Length, foot=s is SAV4HGSS?0x10:0x14;
   for(int p=0;p<2;p++){ bool cur=p==k%2; var gg=(byte[])g.Clone(); if(!cur)Array.Clear(gg,0x60,0x400); gg.CopyTo(d,p*0x40000); st.CopyTo(d,p*0x40000+so);
     foreach(var (off,len) in new[]{(0,g.Length),(so,st.Length)}){int e=p*0x40000+off+len; BinaryPrimitives.WriteUInt32LittleEndian(d.AsSpan(e-0x14),(uint)(cur?9:8)); BinaryPrimitives.WriteUInt32LittleEndian(d.AsSpan(e-0xC),(uint)len);BinaryPrimitives.WriteUInt32LittleEndian(d.AsSpan(e-8),0x20060623);}}
   SAV4 t=s is SAV4HGSS?new SAV4HGSS(d):s is SAV4Pt?new SAV4Pt(d):new SAV4DP(d); return t.Write().ToArray(); }
 static void Check(string dir){int bad=0,all=0;foreach(var f in Directory.GetFiles(dir,"*.sav").OrderBy(x=>x)){var b=File.ReadAllBytes(f);all++;
   if(!SaveUtil.TryGetSaveFile(b,out var s)){Console.WriteLine($"NAO ABRE {f}");bad++;continue;}
   if(!s.ChecksumsValid){Console.WriteLine($"SOMA {Path.GetFileName(f)} {s.ChecksumInfo}");bad++;}
   var sb=new StringBuilder(Describe(s)+"\n");
   for(int i=0;i<s.PartyCount;i++){var p=s.GetPartySlotAtIndex(i); var had=Stats(p); if(!p.ChecksumValid){Console.WriteLine($"PKM SOMA {f} {i}");bad++;} int hurt=p.Stat_HPMax-p.Stat_HPCurrent; var q=p.Clone(); q.ResetPartyStats(); q.Stat_HPCurrent-=hurt; var want=Stats(q); if(had!=want){Console.WriteLine($"ATRIBUTOS {Path.GetFileName(f)} {i} {p.Species}: {had} != {want}");bad++;} if(s.Generation>=4&&s.Generation<=5){var pi=p.PersonalInfo as IPersonalAbility; if(pi.GetIndexOfAbility(p.Ability)<0){Console.WriteLine($"HABILIDADE {f} {i}");bad++;}}
     if(!s.GetCaught(p.Species)||!s.GetSeen(p.Species)){Console.WriteLine($"DEX {f} {p.Species}");bad++;} sb.Append(Stats(p)+"\n");}
   File.WriteAllText(f+".check",sb.ToString());}
  Console.WriteLine($"{all} saves, {bad} problemas");}
 static void Main(string[] a){ if(a[0]=="data")Data(a[1]); else if(a[0]=="make")Make(a[1],int.Parse(a[2])); else Check(a[1]); }
}
static class X{ public static void IV32s(this PKM p,Random r){p.IV_HP=r.Next(32);p.IV_ATK=r.Next(32);p.IV_DEF=r.Next(32);p.IV_SPE=r.Next(32);p.IV_SPA=r.Next(32);p.IV_SPD=r.Next(32);}
 public static void SetDexPublic(this SaveFile s,PKM p){ typeof(SaveFile).GetMethod("SetDex",System.Reflection.BindingFlags.NonPublic|System.Reflection.BindingFlags.Instance).Invoke(s,new object[]{p}); } }
