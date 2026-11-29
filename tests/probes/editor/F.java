package editor;
import java.io.*; import java.awt.*; import java.awt.image.*; import javax.imageio.*;
public class F { public static void main(String[] a) throws Exception {
 String D=a[0]; // GDB folder, ending in /
 String[][] ps={{"faces/Importados/Palestino/Chile/Sebastian Perez","hair/Importados/Palestino/Chile/Sebastian Perez"},{"faces/Importados/Palestino/Chile/Enzo Roco","hair/Importados/Palestino/Chile/Sebastian Perez"}};
 BufferedImage out=new BufferedImage(1200,700,BufferedImage.TYPE_INT_RGB); Graphics2D g=out.createGraphics(); g.setColor(Color.GRAY); g.fillRect(0,0,1200,700);
 int x=0;
 for(String[] p: ps){ File fb=new File(D+p[0]+".bin"), hb=new File(D+p[1]+".bin");
  BufferedImage ft=new File(D+p[0]+".png").exists()?ImageIO.read(new File(D+p[0]+".png")):null; BufferedImage ht=new File(D+p[1]+".png").exists()?ImageIO.read(new File(D+p[1]+".png")):null;
  HeadRender.Mesh fm=HeadRender.load(fb,ft), hm=HeadRender.load(hb,ht);
  System.out.println(p[0]+" face="+(fm!=null)+" hair="+(hm!=null));
  for(int k=0;k<2;k++){ BufferedImage r=HeadRender.render(fm,k==0?hm:null,k==0?-18:160,280,330,Color.DARK_GRAY); g.drawImage(r,x,0,null); x+=290; }
 }
 // textures
 g.drawImage(ImageIO.read(new File(D+ps[0][0]+".png")),0,340,340,340,null);
 g.drawImage(ImageIO.read(new File(D+ps[0][1]+".png")),350,340,340,340,null);
 BufferedImage bt=GdbAssets.decodeBin(GdbAssets.readAll(new File(D+ps[0][0]+".bin"))); if(bt!=null){ System.out.println("bin face tex "+bt.getWidth()+"x"+bt.getHeight()); g.drawImage(bt,700,340,bt.getWidth()*2,bt.getHeight()*2,null);}
 BufferedImage bh=GdbAssets.decodeBin(GdbAssets.readAll(new File(D+ps[0][1]+".bin"))); if(bh!=null){ System.out.println("bin hair tex "+bh.getWidth()+"x"+bh.getHeight()); g.drawImage(bh,860,340,bh.getWidth()*2,bh.getHeight()*2,null);}
 ImageIO.write(out,"png",new File(a.length>1?a[1]:"faces.png")); }}
