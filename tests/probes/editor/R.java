package editor;
import java.io.*;
public class R { public static void main(String[] a) throws Exception {
 OptionFile c=new OptionFile(); c.readXPS(new File(a[0])); OptionFile d=new OptionFile(); d.readXPS(new File(a[1]));
 int[][] pairs={{Integer.parseInt(a[2]),Integer.parseInt(a[3])},{Integer.parseInt(a[4]),Integer.parseInt(a[5])}};
 for(int[] p: pairs){ int ac=TeamTransfer.playerAdr(p[0]), ad=TeamTransfer.playerAdr(p[1]);
  System.out.println(new Player(c,p[0],0).name+" ("+p[0]+") vs "+new Player(d,p[1],0).name+" ("+p[1]+")");
  StringBuilder s=new StringBuilder(); for(int i=0;i<124;i++) if(c.data[ac+i]!=d.data[ad+i]) s.append(i).append(':').append(c.data[ac+i]&255).append('/').append(d.data[ad+i]&255).append(' ');
  System.out.println("  diffs: "+s);
  System.out.println("  face clean: "+Stats.getValue(c,p[0],Stats.faceType)+" "+Stats.getValue(c,p[0],Stats.face)+" skin "+Stats.getValue(c,p[0],Stats.skin)+" hair "+Stats.getValue(c,p[0],Stats.hair));
  System.out.println("  face den  : "+Stats.getValue(d,p[1],Stats.faceType)+" "+Stats.getValue(d,p[1],Stats.face)+" skin "+Stats.getValue(d,p[1],Stats.skin)+" hair "+Stats.getValue(d,p[1],Stats.hair));
 }}}
