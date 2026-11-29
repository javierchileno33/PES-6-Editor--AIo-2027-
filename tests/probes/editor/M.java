package editor;
import java.io.*; import java.nio.file.*;
public class M {
 static OptionFile of; 
 static LeagueGroups.Group grp(String k){ for(LeagueGroups.Group g: LeagueGroups.all(of)) if(g.key.equals(k)) return g; return null; }
 static void show(String title) throws Exception { System.out.println("== "+title); ExeLeagues e=ExeLeagues.read(ExeLeagues.exeOf(of)); StringBuilder b=new StringBuilder(" exe:"); for(int i=0;i<8;i++) b.append(" ["+e.first(i)+","+e.last(i)+"]"); System.out.println(b);
  for(LeagueGroups.Group g: LeagueGroups.all(of)) System.out.println("  "+g.key+" "+g.from+".."+g.to+" '"+LeagueGroups.name(of,g)+"'");
  File mf=PatchConfig.get(of).gdb().mapFile("uni"); int n=0; for(String l: new String(Files.readAllBytes(mf.toPath()),"ISO-8859-1").split("\r?\n")){ n++; if(l.startsWith("# ")) { String nx=""; System.out.println("   map "+n+": "+l);} } }
 static void move(int club,String key) throws Exception { LeagueMove.Plan p=LeagueMove.plan(of,club,grp(key)); System.out.println(">> move "+club+" ("+Clubs.getNames(of)[club]+") to "+key+": "+(p.problem!=null?"PROBLEM "+p.problem:"swaps="+p.swaps.size())); if(p.problem==null){ String r=LeagueMove.apply(of,p); System.out.print(r.replaceAll("(?m)^","     ")); Thread.sleep(1100);} }
 public static void main(String[] a) throws Exception { of=new OptionFile(); if(!of.readXPS(new File(a[0]))) throw new Exception("read"); PatchConfig.get(of).attach(new File(a[0]),null);
  show("start");
  move(grp("int").to,"net"); move(grp("int").to,"net");
  for(int i=0;i<8;i++) move(grp("int2").to,"lat");
  move(grp("int2").from,"int"); move(grp("int2").from,"int");
  show("page2 empty");
  System.out.println(">> one more: "); move(grp("int").to,"int2"); show("page2 refilled");
 }}
