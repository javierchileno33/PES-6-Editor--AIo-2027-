import java.awt.*; import javax.swing.*;
/** Fixes > Check everything: report, fix all, result. Args: option file, game folder, screenshot prefix. */
public class G44 extends G6 {
  static JOptionPane op(Container c){ for(Component k: c.getComponents()){ if(k instanceof JOptionPane) return (JOptionPane)k; if(k instanceof Container){ JOptionPane r=op((Container)k); if(r!=null) return r; } } return null; }
  static String text(Object m){ if(m instanceof JScrollPane) m=((JScrollPane)m).getViewport().getView(); return m instanceof JTextArea?((JTextArea)m).getText():String.valueOf(m); }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(150000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); G30.collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[1])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); }
    Thread.sleep(5000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    JMenuBar mb=ed.getJMenuBar(); for(int i=0;i<mb.getMenuCount();i++) if(mb.getMenu(i)!=null) System.out.println("menu: "+mb.getMenu(i).getText());
    final JMenuItem it=item(ed,"Check everything"); System.out.println("item="+(it!=null));
    SwingUtilities.invokeLater(()->it.doClick());
    Dialog d=waitDialog("Fixes"); Thread.sleep(500); shot(d,a[2]+"-1.png");
    System.out.println("MSG:\n"+text(op(d).getMessage()));
    String ok = btn(d,"OK")!=null?"OK":"Aceptar"; final AbstractButton b=btn(d,ok); SwingUtilities.invokeAndWait(()->b.doClick());
    Dialog d2=waitDialog("Fixes"); Thread.sleep(500); shot(d2,a[2]+"-2.png"); System.out.println("MSG2:\n"+text(op(d2).getMessage()));
    final AbstractButton b2=btn(d2,ok); SwingUtilities.invokeAndWait(()->b2.doClick());
    SwingUtilities.invokeLater(()->it.doClick());
    Dialog d3=waitDialog("Fixes"); Thread.sleep(500); System.out.println("MSG3:\n"+text(op(d3).getMessage()));
    System.exit(0);
  }}
