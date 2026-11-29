import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G22 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(90000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JTabbedPane tp=(JTabbedPane)f(ed,"tabbedPane"); int idx=tp.indexOfTab("Chants");
    SwingUtilities.invokeAndWait(()->tp.setSelectedIndex(idx)); Thread.sleep(2500);
    final Object cp=f(ed,"chantsPan"); final JList L=(JList)f(cp,"list");
    int row=-1; for(int i=0;i<L.getModel().getSize();i++){ Object o=L.getModel().getElementAt(i); if(o instanceof Integer && ((Integer)o)==Integer.parseInt(a[1])) row=i; }
    final int r=row; SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(r); L.ensureIndexIsVisible(r); }); Thread.sleep(2000);
    shot(ed,"chants1.png");
    final int r2=r+1; SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(r2); }); Thread.sleep(1500); shot(ed,"chants2.png");
    System.exit(0);
  }}
