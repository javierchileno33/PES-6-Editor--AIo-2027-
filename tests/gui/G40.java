import java.awt.*; import javax.swing.*;
public class G40 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(150000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); G30.collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[1])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); }
    Thread.sleep(5000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final editor.OptionFile of=(editor.OptionFile)f(ed,"of");
    final Object tp=f(ed,"teamPan"); final int team=Integer.parseInt(a[2]);
    SwingUtilities.invokeLater(()->{ try{ call(tp,"openSquad",team);}catch(Exception x){x.printStackTrace();} });
    Dialog sq=waitDialog("Squad and tactics"); Thread.sleep(1500);
    final JList sl=(JList)f(f(sq,"formPan"),"squadList");
    java.util.List<Integer> ids=new java.util.ArrayList<>(); for(int i=0;i<sl.getModel().getSize();i++){ Object o=sl.getModel().getElementAt(i); int id=(Integer)f(o,"index"); if(id>0) ids.add(id);} 
    String before=editor.Probe40.look(of,ids);
    System.out.println("before: "+before);
    final AbstractButton cb=btn(sq,"Clean look..."); SwingUtilities.invokeLater(()->cb.doClick());
    Dialog cl=waitDialog("Clean look - "); Thread.sleep(800);
    java.util.List<JList> ls=new java.util.ArrayList<>(); lists(cl,ls); final JList L=ls.get(0);
    System.out.println("preselected="+java.util.Arrays.toString(L.getSelectedIndices())+" rows="+L.getModel().getSize());
    Object key=L.getInputMap(JComponent.WHEN_FOCUSED).get(KeyStroke.getKeyStroke("ctrl A")); System.out.println("ctrl A -> "+key);
    SwingUtilities.invokeAndWait(()->{ Action act=L.getActionMap().get(key); act.actionPerformed(new java.awt.event.ActionEvent(L,0,"selectAll")); });
    System.out.println("after ctrl A selected="+L.getSelectedIndices().length);
    shot(cl,"g40_clean.png");
    final AbstractButton go=btn(cl,"Clean look"); SwingUtilities.invokeLater(()->go.doClick());
    Thread.sleep(1200); clickOk("Clean look"); Thread.sleep(1500);
    for(Window w: Window.getWindows()) if(w.isShowing() && w instanceof JDialog && ((JDialog)w).getTitle().equals("Clean look")){ StringBuilder s=new StringBuilder(); G33.texts((Container)w,s); System.out.println("report: "+s.toString().replace('\n',' ')); final AbstractButton ok=btn((Container)w,"OK"); SwingUtilities.invokeAndWait(()->ok.doClick()); }
    Thread.sleep(500); shot(cl,"g40_after.png");
    String after=editor.Probe40.look(of,ids);
    System.out.println("after:  "+after);
    System.exit(0);
  }
  static void clickOk(String title) throws Exception { for(Window w: Window.getWindows()) if(w.isShowing() && w instanceof JDialog && ((JDialog)w).getTitle().equals(title)){ final AbstractButton ok=btn((Container)w,"OK"); if(ok!=null){ SwingUtilities.invokeAndWait(()->ok.doClick()); return; } } System.out.println("no OK in "+title); }
  static void lists(Container c, java.util.List<JList> l){ for(Component k: c.getComponents()){ if(k instanceof JList) l.add((JList)k); else if(k instanceof Container) lists((Container)k,l);} }
}
