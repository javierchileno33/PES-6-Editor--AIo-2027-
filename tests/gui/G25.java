import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G25 extends G6 {
  static Dialog waitAny(java.util.Set<Window> seen) throws Exception { for(int i=0;i<60;i++){ Thread.sleep(200); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog&&!seen.contains(w)) return (Dialog)w; } return null; }
  static JTextField tf(Container c){ for(Component k: c.getComponents()){ if(k instanceof JTextField) return (JTextField)k; if(k instanceof Container){ JTextField r=tf((Container)k); if(r!=null) return r;} } return null; }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(120000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JTabbedPane tp=(JTabbedPane)f(ed,"tabbedPane"); int idx=tp.indexOfTab("Callnames");
    SwingUtilities.invokeAndWait(()->tp.setSelectedIndex(idx)); Thread.sleep(2500);
    final Object cp=f(ed,"callPan"); final JTable t=(JTable)f(cp,"table"); final JComboBox tb=(JComboBox)f(cp,"teamBox");
    shot(ed,"c_all.png");
    SwingUtilities.invokeAndWait(()->tb.setSelectedItem("Palestino")); Thread.sleep(1200); shot(ed,"c_pal.png");
    // right-click popup on row 2
    SwingUtilities.invokeAndWait(()->{ Rectangle r=t.getCellRect(2,1,true); MouseEvent pe=new MouseEvent(t,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),InputEvent.BUTTON3_DOWN_MASK,r.x+10,r.y+5,1,true,MouseEvent.BUTTON3); for(MouseListener ml: t.getMouseListeners()) ml.mousePressed(pe); });
    Thread.sleep(800); shot(ed,"c_popup.png");
    JPopupMenu pm=null; for(MenuElement m: MenuSelectionManager.defaultManager().getSelectedPath()) if(m instanceof JPopupMenu) pm=(JPopupMenu)m;
    if(pm==null){ for(Window w: Window.getWindows()) {} }
    java.util.Set<Window> seen=new java.util.HashSet<>(java.util.Arrays.asList(Window.getWindows()));
    final JPopupMenu fpm=pm; JMenuItem share=null; if(pm!=null) for(Component c: pm.getComponents()) if(c instanceof JMenuItem && ((JMenuItem)c).getText().startsWith("Share")) share=(JMenuItem)c;
    System.out.println("popup="+(pm!=null)+" share="+(share!=null && share.isEnabled()));
    final JMenuItem fs=share; SwingUtilities.invokeLater(()->{ if(fpm!=null) fpm.setVisible(false); fs.doClick(); });
    Dialog d1=waitAny(seen); seen.add(d1); final JTextField in=tf(d1); SwingUtilities.invokeAndWait(()->in.setText(a[1])); shot(d1,"c_share1.png");
    final AbstractButton ok1=btn(d1,"OK"); SwingUtilities.invokeLater(()->ok1.doClick());
    Dialog d2=waitAny(seen); seen.add(d2); shot(d2,"c_share2.png"); final AbstractButton ok2=btn(d2,"OK"); SwingUtilities.invokeLater(()->ok2.doClick()); Thread.sleep(1000);
    shot(ed,"c_after_share.png");
    // bring sounds
    final AbstractButton br=btn(ed.getContentPane(),"Bring sounds from patch..."); SwingUtilities.invokeLater(()->br.doClick());
    final JFileChooser fc=waitChooser(); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog) seen.add(w);
    SwingUtilities.invokeAndWait(()->{ fc.setCurrentDirectory(new File("/tmp/other/dat")); fc.setSelectedFile(new File("/tmp/other/dat/s_sound.afs")); }); Thread.sleep(300); SwingUtilities.invokeLater(()->fc.approveSelection());
    Dialog d3=waitAny(seen); seen.add(d3); shot(d3,"c_bring1.png"); final AbstractButton ok3=btn(d3,"OK"); SwingUtilities.invokeLater(()->ok3.doClick());
    Dialog d4=waitAny(seen); seen.add(d4); shot(d4,"c_bring2.png"); final AbstractButton ok4=btn(d4,"OK"); SwingUtilities.invokeLater(()->ok4.doClick()); Thread.sleep(1200);
    shot(ed,"c_after_bring.png");
    System.exit(0);
  }}
