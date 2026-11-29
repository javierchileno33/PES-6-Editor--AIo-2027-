package editor;
import java.io.*;
public class B { public static void main(String[] a) throws Exception { OptionFile of=new OptionFile(); of.readXPS(new File(a[0])); PatchConfig.get(of).attach(new File(a[0]),null);
 int pid=-1; for(int id=1;id<5000;id++) if(CallnameList.get(of,id)==11437){pid=id;break;}
 byte[] adx=CallnameSounds.recording(CallnameSounds.openOther(new File(a[1])),9476);
 System.out.println("other rec "+(adx==null?null:adx.length)+" player with 11437: "+pid+" "+new Player(of,pid,0).name);
 CallnameSounds cs=new CallnameSounds("T1");
 cs.bring(of,pid,adx,11437); System.out.println(cs.report()+" now "+CallnameList.get(of,pid)+" audible="+CallnameSounds.audible(of,CallnameList.get(of,pid)));
 int q=-1; for(int id=1;id<5000;id++) if(CallnameList.get(of,id)==9476){q=id;break;}
 cs.bring(of,q,adx,9476); System.out.println(cs.report()+" "+new Player(of,q,0).name+" now "+CallnameList.get(of,q)+" audible="+CallnameSounds.audible(of,9476));
}}
