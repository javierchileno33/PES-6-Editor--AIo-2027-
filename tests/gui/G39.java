import java.awt.*; import javax.swing.*;
public class G39 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(120000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Thread.sleep(6000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final Object tp=f(ed,"teamPan"); final JList l=(JList)f(tp,"list");
    int row=-1; for(int i=0;i<l.getModel().getSize();i++){ Object o=l.getModel().getElementAt(i); if(o instanceof Integer && ((Integer)o)==Integer.parseInt(a[2])) row=i; }
    final int r=row; SwingUtilities.invokeAndWait(()->{ l.setSelectedIndex(r); }); Thread.sleep(800);
    SwingUtilities.invokeLater(()->{ try{ call(tp,"loadEmblemPng"); }catch(Exception x){ x.printStackTrace(); } });
    final JFileChooser c2=waitChooser(); SwingUtilities.invokeAndWait(()->{ c2.setSelectedFile(new java.io.File(a[1])); c2.approveSelection(); });
    Dialog d=waitDialog("Emblem for"); Thread.sleep(800); if(d==null){ for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog) { d=(Dialog)w; } }
    System.out.println("ask dialog: "+(d==null?null:d.getTitle())); { StringBuilder s0=new StringBuilder(); G33.texts(d,s0); System.out.println("text: "+s0); } shot(d,"g39_ask.png");
    final AbstractButton rb=btn(d,"Remove background"); SwingUtilities.invokeAndWait(()->rb.doClick()); Thread.sleep(1000);
    for(Window w: Window.getWindows()) if(w.isShowing() && w instanceof JDialog){ StringBuilder s=new StringBuilder(); G33.texts((Container)w,s); System.out.println("msg: "+s); final AbstractButton ok=btn((Container)w,"OK"); if(ok!=null) SwingUtilities.invokeAndWait(()->ok.doClick()); }
    editor.OptionFile of=(editor.OptionFile)f(ed,"of");
    Class<?> tt=Class.forName("editor.TeamTransfer"); java.lang.reflect.Method m=tt.getDeclaredMethod("emblemImage",editor.OptionFile.class,int.class); m.setAccessible(true);
    java.awt.image.BufferedImage em=(java.awt.image.BufferedImage)m.invoke(null,of,Integer.parseInt(a[2]));
    System.out.println("emblem corner alpha="+(em.getRGB(2,2)>>>24)+" centre alpha="+(em.getRGB(32,32)>>>24)+" centreRGB="+Integer.toHexString(em.getRGB(32,32)));
    Thread.sleep(500); shot(ed,"g39_team.png"); System.exit(0);
  }}
