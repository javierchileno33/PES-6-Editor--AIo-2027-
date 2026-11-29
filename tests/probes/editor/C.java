package editor;
import java.io.*;
public class C { public static void main(String[] a) throws Exception { OptionFile of=new OptionFile(); of.readXPS(new File(a[0])); PatchConfig.get(of).attach(new File(a[0]),null);
 ChantTable t=ChantTable.of(of); System.out.println("ok="+t.ok()+" "+t.problem);
 String[] clubs=Clubs.getNames(of);
 for(int li: new int[]{0,98,118,119,126}){ int id=PatchConfig.kitId(li); int r=t.get(id); byte[][] p=Chants.read(of,r); System.out.println(clubs[li]+" id="+id+" ref="+r+" "+GameSounds.describe(of,r)+" parts="+Chants.count(p)+" users="+t.users(r).size()+" shared:"+Chants.teamNames(of,t,r,id,4)); }
 int free=Chants.freeRef(of,t,2); System.out.println("free="+free+" "+(free>=0?GameSounds.describe(of,free):""));
 // swap Aldosivi(98) and Velez(127) via TeamSwap
 int r98=t.get(PatchConfig.kitId(98)), r127=t.get(PatchConfig.kitId(127));
 System.out.println(TeamSwap.swap(of,98,127));
 ChantTable t2=ChantTable.of(of); System.out.println("after swap: "+t2.get(PatchConfig.kitId(98))+"=="+r127+" "+t2.get(PatchConfig.kitId(127))+"=="+r98);
 // install a chant into free ref for team 98
 byte[][] parts=Chants.read(of,136352); System.out.println(Chants.install(of,t2,PatchConfig.kitId(98),parts,free,"TEST1"));
 System.out.println("now "+ChantTable.of(of).get(PatchConfig.kitId(98))+" replaced="+Chants.replaced(of,free));
 System.out.println("restored "+Chants.restore(of,free,"TEST2")+" replaced="+Chants.replaced(of,free));
}}
