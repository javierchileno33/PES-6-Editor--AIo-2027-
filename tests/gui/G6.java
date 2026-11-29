import java.awt.*; import java.awt.event.*; import java.awt.image.*; import java.io.*; import java.lang.reflect.*; import javax.swing.*;
public class G6 {
  static Object f(Object o,String n) throws Exception { Class<?> c=o.getClass(); while(c!=null){ try{ Field x=c.getDeclaredField(n); x.setAccessible(true); return x.get(o);}catch(NoSuchFieldException e){c=c.getSuperclass();} } throw new Exception(n);}
  static Object call(Object o,String n,Object... args) throws Exception { for(Method m: o.getClass().getDeclaredMethods()) if(m.getName().equals(n)&&m.getParameterCount()==args.length){ m.setAccessible(true); return m.invoke(o,args);} throw new Exception(n); }
  static JFileChooser find(Container c){ for(Component k: c.getComponents()){ if(k instanceof JFileChooser) return (JFileChooser)k; if(k instanceof Container){ JFileChooser r=find((Container)k); if(r!=null) return r; } } return null; }
  static AbstractButton btn(Container c,String t){ for(Component k: c.getComponents()){ if(k instanceof AbstractButton && t.equals(((AbstractButton)k).getText())) return (AbstractButton)k; if(k instanceof Container){ AbstractButton r=btn((Container)k,t); if(r!=null) return r; } } return null; }
  static void shot(Window w,String out) throws Exception { SwingUtilities.invokeAndWait(()->{ try { BufferedImage img=new BufferedImage(w.getWidth(),w.getHeight(),BufferedImage.TYPE_INT_RGB); w.paint(img.getGraphics()); javax.imageio.ImageIO.write(img,"png",new File(out)); } catch(Exception ex){ex.printStackTrace();} }); }
  static Dialog waitDialog(String prefix) throws Exception { for(int i=0;i<80;i++){ Thread.sleep(250); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog&&((Dialog)w).getTitle()!=null&&((Dialog)w).getTitle().startsWith(prefix)) return (Dialog)w; } return null; }
  static JFileChooser waitChooser() throws Exception { for(int i=0;i<80;i++){ Thread.sleep(250); for(Window w: Window.getWindows()) if(w.isShowing()&&w instanceof Dialog){ JFileChooser c=find((Container)w); if(c!=null) return c;} } return null; }
  static JMenuItem item(JFrame fr,String prefix){ JMenuBar mb=fr.getJMenuBar(); for(int i=0;i<mb.getMenuCount();i++){ JMenu m=mb.getMenu(i); for(int k=0;k<m.getItemCount();k++){ JMenuItem it=m.getItem(k); if(it!=null&&it.getText().startsWith(prefix)) return it; } } return null; }
  public static void main(String[] a) throws Exception {
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(2500);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final Object tp=f(ed,"teamPan"); final JList L=(JList)f(tp,"list"); JTabbedPane tabs=(JTabbedPane)f(ed,"tabbedPane");
    StringBuilder tn=new StringBuilder(); for(int i=0;i<tabs.getTabCount();i++) tn.append(tabs.getTitleAt(i)).append(" | "); System.out.println("tabs: "+tn+" selected="+tabs.getSelectedIndex());
    System.out.println("rows="+L.getModel().getSize()+" row0="+L.getModel().getElementAt(0)+" row1="+L.getModel().getElementAt(1));
    shot(ed,"list_top.png");
    // select Premier header row
    final int row=(Integer)call(tp,"rowOf",0)-1;
    SwingUtilities.invokeAndWait(()->{ L.setSelectedIndex(row); L.ensureIndexIsVisible(row); }); Thread.sleep(1200);
    shot(ed,"league_premier.png");
    // rename
    Object lp=f(tp,"leaguePan"); final JTextField nf=(JTextField)f(lp,"nameField");
    SwingUtilities.invokeAndWait(()->nf.setText("Premier League Test"));
    final AbstractButton sv=(AbstractButton)f(lp,"saveName"); SwingUtilities.invokeLater(()->sv.doClick());
    Dialog msg=waitDialog("Nombre de la liga"); Thread.sleep(300); shot(msg,"rename_msg.png"); final AbstractButton okb=btn(msg,"OK"); SwingUtilities.invokeAndWait(()->okb.doClick()); Thread.sleep(800);
    shot(ed,"league_after_rename.png");
    // select a club
    SwingUtilities.invokeAndWait(()->{ try{ call(tp,"selectTeam",67);}catch(Exception e){e.printStackTrace();} }); Thread.sleep(800); shot(ed,"club.png");
    // national header
    final int nrow=0; SwingUtilities.invokeAndWait(()->L.setSelectedIndex(nrow)); Thread.sleep(800); shot(ed,"league_eur.png");
    // patch dialog with auto search
    final JMenuItem pi=item(ed,"Carpetas de este parche"); SwingUtilities.invokeLater(()->pi.doClick());
    Dialog pd=waitDialog("Carpetas del parche"); Thread.sleep(500);
    final AbstractButton au=btn(pd,"Búsqueda automática"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); shot(pd,"patch_auto.png");
    final AbstractButton cc=btn(pd,"Cancelar"); SwingUtilities.invokeAndWait(()->cc.doClick());
    System.exit(0);
  }}
