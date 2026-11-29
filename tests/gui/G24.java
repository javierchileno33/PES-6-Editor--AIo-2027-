import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G24 extends G6 {
  static void clickIn(Dialog d,String t) throws Exception { final AbstractButton b=btn(d,t); SwingUtilities.invokeLater(()->b.doClick()); }
  static Dialog waitAny(java.util.Set<Window> seen) throws Exception { for(int i=0;i<60;i++){ Thread.sleep(200); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog&&!seen.contains(w)) return (Dialog)w; } return null; }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(120000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JTabbedPane tp=(JTabbedPane)f(ed,"tabbedPane"); int idx=tp.indexOfTab("Chants");
    SwingUtilities.invokeAndWait(()->tp.setSelectedIndex(idx)); Thread.sleep(2500);
    final Object cp=f(ed,"chantsPan"); final JList L=(JList)f(cp,"list");
    int row=-1; for(int i=0;i<L.getModel().getSize();i++){ Object o=L.getModel().getElementAt(i); if(o instanceof Integer && ((Integer)o)==98) row=i; }
    final int r=row; SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(r); L.ensureIndexIsVisible(r); }); Thread.sleep(1500);
    shot(ed,"s0.png");
    final JPanel pb=(JPanel)f(cp,"partsBox");
    java.util.List<JButton> dels=new java.util.ArrayList<>(), imps=new java.util.ArrayList<>(); for(Component c: pb.getComponents()) if(c instanceof JButton){ if(((JButton)c).getText().equals("Delete")) dels.add((JButton)c); if(((JButton)c).getText().equals("Import...")) imps.add((JButton)c);}
    java.util.Set<Window> seen=new java.util.HashSet<>(java.util.Arrays.asList(Window.getWindows()));
    final JButton d2=dels.get(1); SwingUtilities.invokeLater(()->d2.doClick());
    Dialog q=waitAny(seen); seen.add(q); shot(q,"s_q1.png"); clickIn(q,"OK"); Thread.sleep(2000); shot(ed,"s1.png");
    // import song 3
    final JButton i3=imps.get(2); SwingUtilities.invokeLater(()->i3.doClick());
    final JFileChooser fc=waitChooser(); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog) seen.add(w);
    SwingUtilities.invokeAndWait(()->{ fc.setCurrentDirectory(new File("/tmp/ex")); fc.setSelectedFile(new File("/tmp/ex/e.adx")); }); Thread.sleep(300); SwingUtilities.invokeLater(()->fc.approveSelection());
    Thread.sleep(2500); shot(ed,"s2.png");
    // delete song 2 again (now imported silence) -> restore
    java.util.List<JButton> dels2=new java.util.ArrayList<>(); for(Component c: pb.getComponents()) if(c instanceof JButton && ((JButton)c).getText().equals("Delete")) dels2.add((JButton)c);
    final JButton dd=dels2.get(1); SwingUtilities.invokeLater(()->dd.doClick());
    Dialog q2=waitAny(seen); seen.add(q2); shot(q2,"s_q2.png"); clickIn(q2,"OK"); Thread.sleep(2000); shot(ed,"s3.png");
    System.exit(0);
  }}
