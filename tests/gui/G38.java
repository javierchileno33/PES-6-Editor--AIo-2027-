import java.awt.*; import javax.swing.*;
public class G38 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(120000);}catch(Exception e){} System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); G30.collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[1])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); }
    Thread.sleep(5000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JTabbedPane tabs=(JTabbedPane)f(ed,"tabbedPane"); final Object lp=f(ed,"leaguePan");
    SwingUtilities.invokeAndWait(()->tabs.setSelectedComponent((Component)lp)); Thread.sleep(500);
    for(int n=0;n<29;n++) System.out.println("#"+n+": "+((String)call(lp,"teams",n)).replaceAll("<br>","\n      ").replaceAll("<[^>]+>","").replace("&bull;","*"));
    final JList L=(JList)f(lp,"leagues"), C=(JList)f(lp,"cups");
    SwingUtilities.invokeAndWait(()->L.setSelectedIndex(5)); Thread.sleep(800); shot(ed,"g38_l0.png");
    final JList LCx=(JList)f(lp,"leagueCups"); SwingUtilities.invokeAndWait(()->LCx.setSelectedIndex(1)); Thread.sleep(800); shot(ed,"g38_c21.png");
    System.out.println("window="+ed.getWidth()+"x"+ed.getHeight());
    System.exit(0);
  }}
