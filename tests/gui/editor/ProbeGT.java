package editor;
import java.io.*; import java.util.*; import java.awt.image.BufferedImage;
public class ProbeGT { public static void main(String[] a) throws Exception {
  List<File> roots=new ArrayList<File>(); roots.add(new File(a[1]));
  GameTexts t=new GameTexts(new File(a[0]), roots);
  List<String> ns=t.names("emb_eng_leag_"); System.out.println("names "+ns+" where "+t.where(ns.get(0)));
  BufferedImage img=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB); for(int y=0;y<64;y++)for(int x=0;x<64;x++) img.setRGB(x,y,0xFF000000|(x*4<<16)|(y*4<<8));
  System.out.println(t.replace(ns,img));
  GameTexts t2=new GameTexts(new File(a[0]), roots); System.out.println("after where "+t2.where(ns.get(0))+" img="+(t2.image(ns.get(0))!=null)+" px="+Integer.toHexString(t2.image(ns.get(0)).getRGB(40,40)));
  // no afs2fs
  GameTexts t3=new GameTexts(new File(a[0]), new ArrayList<File>());
  try { t3.replace(ns,img); System.out.println("NO ERROR?"); } catch(IOException e){ System.out.println("expected: "+e.getMessage()); }
}}
