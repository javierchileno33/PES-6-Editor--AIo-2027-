import java.awt.*; import javax.swing.*;
public class G43 extends G6 {
  static JOptionPane op(Container c){ for(Component k: c.getComponents()){ if(k instanceof JOptionPane) return (JOptionPane)k; if(k instanceof Container){ JOptionPane r=op((Container)k); if(r!=null) return r; } } return null; }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(150000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); G30.collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[1])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); }
    Thread.sleep(5000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JMenuItem it=item(ed,"Check League mode sizes"); System.out.println("item="+(it!=null));
    SwingUtilities.invokeLater(()->it.doClick());
    Dialog d=waitDialog("League mode sizes"); Thread.sleep(500); shot(d,a[2]+".png");
    JOptionPane p=op(d); System.out.println("MSG:\n"+p.getMessage());
    String ok = btn(d,"OK")!=null?"OK":"Aceptar"; final AbstractButton b=btn(d,ok); SwingUtilities.invokeAndWait(()->b.doClick());
    Dialog d2=waitDialog("League mode sizes"); if(d2!=null){ Thread.sleep(400); System.out.println("MSG2: "+op(d2).getMessage()); final AbstractButton b2=btn(d2,ok); SwingUtilities.invokeAndWait(()->b2.doClick()); }
    System.exit(0);
  }}
