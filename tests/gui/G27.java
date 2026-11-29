import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G27 extends G6 {
  static Dialog waitAny(java.util.Set<Window> seen) throws Exception { for(int i=0;i<60;i++){ Thread.sleep(200); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog&&!seen.contains(w)) return (Dialog)w; } return null; }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(90000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JMenu tools=ed.getJMenuBar().getMenu(1);
    for(int i=0;i<tools.getItemCount();i++){ JMenuItem it=tools.getItem(i); System.out.println("tools: "+(it==null?"---":it.getText()+(it.isEnabled()?"":" (disabled)"))); }
    final JMenuItem core=item(ed,"Install core");
    java.util.Set<Window> seen=new java.util.HashSet<>(java.util.Arrays.asList(Window.getWindows()));
    SwingUtilities.invokeLater(()->core.doClick());
    Dialog d=waitAny(seen); seen.add(d);
    // set fields
    java.util.List<JTextField> tfs=new java.util.ArrayList<>(); collect(d,tfs);
    SwingUtilities.invokeAndWait(()->{ tfs.get(0).setText(a[1]); tfs.get(1).setText(a[2]); }); Thread.sleep(1000);
    shot(d,"k_dialog.png");
    final AbstractButton inst=btn(d,"Install"); SwingUtilities.invokeLater(()->inst.doClick());
    Dialog d2=waitAny(seen); seen.add(d2); Thread.sleep(500); shot(d2,"k_done.png");
    System.exit(0);
  }
  static void collect(Container c, java.util.List<JTextField> l){ for(Component k: c.getComponents()){ if(k instanceof JTextField) l.add((JTextField)k); else if(k instanceof Container) collect((Container)k,l);} }
}
