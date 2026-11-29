import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G26 extends G6 {
  static Dialog waitAny(java.util.Set<Window> seen) throws Exception { for(int i=0;i<60;i++){ Thread.sleep(200); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog&&!seen.contains(w)) return (Dialog)w; } return null; }
  static void seenAll(java.util.Set<Window> seen){ for(Window w: Window.getWindows()) seen.add(w); }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(120000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    System.out.println("size "+ed.getSize());
    final JTabbedPane tp=(JTabbedPane)f(ed,"tabbedPane");
    SwingUtilities.invokeAndWait(()->tp.setSelectedIndex(tp.indexOfTab("Chants"))); Thread.sleep(2000);
    final Object chp=f(ed,"chantsPan"); final JList L=(JList)f(chp,"list");
    int row=-1; for(int i=0;i<L.getModel().getSize();i++){ Object o=L.getModel().getElementAt(i); if(o instanceof Integer && ((Integer)o)==98) row=i; }
    final int r=row; SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(r); L.ensureIndexIsVisible(r); }); Thread.sleep(1500); shot(ed,"x_chants.png");
    SwingUtilities.invokeAndWait(()->tp.setSelectedIndex(tp.indexOfTab("Callnames"))); Thread.sleep(2000);
    final Object cp=f(ed,"callPan"); final JTable t=(JTable)f(cp,"table"); final JComboBox tb=(JComboBox)f(cp,"teamBox");
    SwingUtilities.invokeAndWait(()->tb.setSelectedItem("Palestino")); Thread.sleep(1200);
    // select Sebastián Pérez
    int rr=-1; for(int i=0;i<t.getRowCount();i++) if(String.valueOf(t.getValueAt(i,1)).startsWith("Sebastián P")) rr=i;
    final int fr=rr; SwingUtilities.invokeAndWait(()->t.setRowSelectionInterval(fr,fr)); Thread.sleep(500); shot(ed,"x_call0.png");
    java.util.Set<Window> seen=new java.util.HashSet<>(); seenAll(seen);
    final AbstractButton ib=btn(ed.getContentPane(),"Import callname..."); SwingUtilities.invokeLater(()->ib.doClick());
    final JFileChooser fc=waitChooser(); seenAll(seen);
    SwingUtilities.invokeAndWait(()->{ fc.setCurrentDirectory(new File("/tmp/ex")); fc.setSelectedFile(new File("/tmp/ex/e.adx")); }); Thread.sleep(300); SwingUtilities.invokeLater(()->fc.approveSelection());
    Dialog d=waitAny(seen); seen.add(d); shot(d,"x_imp_q.png"); final AbstractButton ok=btn(d,"OK"); SwingUtilities.invokeLater(()->ok.doClick()); Thread.sleep(1500);
    shot(ed,"x_call1.png");
    // export it
    final AbstractButton eb=btn(ed.getContentPane(),"Export callname..."); SwingUtilities.invokeLater(()->eb.doClick());
    final JFileChooser fc2=waitChooser(); seenAll(seen);
    SwingUtilities.invokeAndWait(()->{ fc2.setCurrentDirectory(new File("/tmp/ex")); fc2.setSelectedFile(new File("/tmp/ex/out_call.adx")); }); Thread.sleep(300); SwingUtilities.invokeLater(()->fc2.approveSelection());
    Thread.sleep(1500); shot(ed,"x_call2.png");
    System.exit(0);
  }}
