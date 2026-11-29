package editor;
import java.io.*; import java.util.*; import java.util.regex.*;
public class T { public static void main(String[] a) throws Exception {
 OptionFile o=new OptionFile(); o.readXPS(new File(a[0]));
 Set<Integer> ids=new HashSet<>(); Pattern p=Pattern.compile("^\\s*(\\d+)\\s*,");
 for(String l: new String(java.nio.file.Files.readAllBytes(new File(a[1]).toPath()),"ISO-8859-1").split("\r?\n")){ Matcher m=p.matcher(l); if(m.find()) ids.add(Integer.parseInt(m.group(1))); }
 Map<Integer,Integer> withFace=new TreeMap<>(), all=new TreeMap<>();
 List<String> zero=new ArrayList<>();
 for(int id=1;id<5000;id++){ int t=Stats.getValue(o,id,Stats.faceType); all.merge(t,1,Integer::sum); if(ids.contains(id)){ withFace.merge(t,1,Integer::sum); if(t==0) zero.add(id+" "+new Player(o,id,0).name);} }
 System.out.println("all players faceType: "+all); System.out.println("with GDB face: "+withFace); System.out.println("GDB face but Build (0): "+zero.size()+" "+zero.subList(0,Math.min(15,zero.size())));
}}
