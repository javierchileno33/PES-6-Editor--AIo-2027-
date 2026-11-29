import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G21 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(80000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    for(Window w: Window.getWindows()) if(w.isShowing()) System.out.println("win: "+(w instanceof Dialog?((Dialog)w).getTitle():w.getClass().getName()));
    final Object tp=f(ed,"teamPan"); final JList L=(JList)f(tp,"list");
    final int r1=(Integer)call(tp,"rowOf",130);
    SwingUtilities.invokeAndWait(()->{ L.ensureIndexIsVisible(L.getModel().getSize()-1); L.ensureIndexIsVisible(r1-26); }); Thread.sleep(800); shot(ed,"split_int.png");
    final int r2=(Integer)call(tp,"rowOf",118);
    SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(r2-1); }); Thread.sleep(1500); shot(ed,"split_int2_header.png");
    final int r3=(Integer)call(tp,"rowOf",140+15);
    SwingUtilities.invokeAndWait(()->{ L.clearSelection(); L.ensureIndexIsVisible(L.getModel().getSize()-1); L.ensureIndexIsVisible(0); L.ensureIndexIsVisible(r3+12);}); Thread.sleep(800); shot(ed,"split_eur.png");
    System.exit(0);
  }}
