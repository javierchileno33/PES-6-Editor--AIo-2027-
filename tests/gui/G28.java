import java.awt.*; import javax.swing.*;
public class G28 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(90000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders"); if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); System.out.println("tfs="+tfs.size()); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[2])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(2500); shot(pd,a[1]+"_patch.png"); final AbstractButton sv0=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv0.doClick()); } Thread.sleep(4000); for(Window w: Window.getWindows()) if(w.isShowing()) System.out.println("WIN "+w.getClass().getName()+" "+(w instanceof Dialog?((Dialog)w).getTitle():"")); System.out.println("approved file="+ch.getSelectedFile());
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final JTabbedPane tabs=(JTabbedPane)f(ed,"tabbedPane"); final Object lp=f(ed,"leaguePan");
    SwingUtilities.invokeAndWait(()->tabs.setSelectedComponent((Component)lp)); Thread.sleep(800);
    { Object pc=editor.PatchConfig.class.getDeclaredMethod("get",editor.OptionFile.class); java.lang.reflect.Method gm=(java.lang.reflect.Method)pc; gm.setAccessible(true); Object cfg=gm.invoke(null,(editor.OptionFile)f(lp,"of")); Object t=call(cfg,"texts"); System.out.println("texts file="+call(t,"file")+" ok="+call(t,"ok")+" gameDir="+f(cfg,"gameDir")+" txt="+f(cfg,"textOverride")); }
    System.out.println("window="+ed.getWidth()+"x"+ed.getHeight());
    shot(ed,a[1]+"_none.png");
    final JList L=(JList)f(lp,"leagues"), LC=(JList)f(lp,"leagueCups"), C=(JList)f(lp,"cups"); SwingUtilities.invokeAndWait(()->{ try{ ((editor.LeaguePanel)lp).refresh(); }catch(Throwable t){ t.printStackTrace(); } }); System.out.println("ofdata="+(((editor.OptionFile)f(lp,"of")).data!=null)+" pre="+L.getModel().getSize());
    System.out.println("leagues="+L.getModel().getSize()+" leagueCups="+LC.getModel().getSize()+" cups="+C.getModel().getSize());
    for(int i=0;i<L.getModel().getSize();i++){ int n=(Integer)L.getModel().getElementAt(i); System.out.println(" L"+n+" custom="+call(lp,"custom",n)); }
    for(JList X: new JList[]{LC,C}) for(int i=0;i<X.getModel().getSize();i++){ int n=(Integer)X.getModel().getElementAt(i); System.out.println(" C"+n+" custom="+call(lp,"custom",n)); }
    SwingUtilities.invokeAndWait(()->L.setSelectedIndex(4)); Thread.sleep(800); shot(ed,a[1]+"_serieA.png");
    SwingUtilities.invokeAndWait(()->LC.setSelectedIndex(0)); Thread.sleep(800); shot(ed,a[1]+"_cup11.png");
    System.out.println("leagueSel after cup click="+L.getSelectedIndex());
    // rename cup 11, then reset
    final JTextField nf=(JTextField)f(lp,"nameField"); final AbstractButton sv=(AbstractButton)f(lp,"saveName"), rs=(AbstractButton)f(lp,"resetName");
    SwingUtilities.invokeAndWait(()->{ nf.setText("Copa Chile Test"); sv.doClick(); }); Thread.sleep(500);
    System.out.println("after save C11="+call(lp,"custom",11)+" status="+((JLabel)f(lp,"status")).getText());
    shot(ed,a[1]+"_renamed.png");
    SwingUtilities.invokeAndWait(()->rs.doClick()); Thread.sleep(400);
    System.out.println("after reset C11="+call(lp,"custom",11));
    SwingUtilities.invokeAndWait(()->C.setSelectedIndex(10)); Thread.sleep(800); shot(ed,a[1]+"_euro.png");
    // league rename + reset to default
    SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(5); nf.setText("Eredivisie X"); sv.doClick(); }); Thread.sleep(300);
    System.out.println("L5="+call(lp,"custom",5));
    SwingUtilities.invokeAndWait(()->rs.doClick()); Thread.sleep(300);
    System.out.println("L5 reset="+call(lp,"custom",5));
    // too long
    SwingUtilities.invokeAndWait(()->{ LC.setSelectedIndex(2); nf.setText("ñññññññññññññññññññññññññññññññññññññ"); }); 
    SwingUtilities.invokeLater(()->sv.doClick()); Dialog d=waitDialog("League name"); System.out.println("too long dialog="+(d!=null)); if(d!=null){ final AbstractButton ok=btn(d,"OK"); SwingUtilities.invokeAndWait(()->ok.doClick()); }
    System.exit(0);
  }  static void collect(Container c, java.util.List<JTextField> l){ for(Component k: c.getComponents()){ if(k instanceof JTextField) l.add((JTextField)k); else if(k instanceof Container) collect((Container)k,l);} }
}
