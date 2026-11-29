package editor;
import java.io.*;
public class M2 { public static void main(String[] a) throws Exception { OptionFile of=new OptionFile(); of.readXPS(new File(a[0])); PatchConfig.get(of).attach(new File(a[0]),null);
 String[] c=Clubs.getNames(of); ChantTable t=ChantTable.of(of); java.util.Map<String,Integer> before=new java.util.HashMap<>(); for(int i=0;i<140;i++) before.put(c[i]+"#"+i, t.get(i+64));
 java.util.Map<String,Integer> byName=new java.util.HashMap<>(); for(int i=0;i<140;i++) byName.put(c[i], t.get(i+64));
 LeagueGroups.Group target=null; for(LeagueGroups.Group g: LeagueGroups.all(of)) if(g.key.equals("lat")) target=g;
 LeagueMove.Plan p=LeagueMove.plan(of, 99, target); System.out.println("move "+c[99]+" swaps="+p.swaps.size()+" "+p.problem); System.out.println(LeagueMove.apply(of,p));
 String[] c2=Clubs.getNames(of); ChantTable t2=ChantTable.of(of); int bad=0; for(int i=0;i<140;i++){ Integer want=byName.get(c2[i]); if(want!=null && want!=t2.get(i+64)){bad++; System.out.println("MISMATCH "+c2[i]);} } System.out.println("chant mismatches: "+bad);
}}
