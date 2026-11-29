import java.awt.*; import java.awt.event.*; import java.io.*; import javax.swing.*;
public class G20 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(80000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new File(a[0])); ch.approveSelection(); });
    Thread.sleep(3000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    System.out.println("title: "+ed.getTitle()); for(Window w: Window.getWindows()) if(w.isShowing()) System.out.println("win: "+w.getClass().getName()+" "+(w instanceof Dialog?((Dialog)w).getTitle():""));
    shot(ed,"main.png");
    final Object tp=f(ed,"teamPan"); final JList L=(JList)f(tp,"list");
    final int row=(Integer)call(tp,"rowOf",67);
    SwingUtilities.invokeAndWait(()->{ L.ensureIndexIsVisible(row); L.setSelectedIndex(row); }); Thread.sleep(800); shot(ed,"team.png");
    SwingUtilities.invokeAndWait(()->{ Rectangle r=L.getCellBounds(row,row); Point p=new Point(r.x+20,r.y+r.height/2);
      L.dispatchEvent(new MouseEvent(L,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),InputEvent.BUTTON3_DOWN_MASK,p.x,p.y,1,false,MouseEvent.BUTTON3));
      L.dispatchEvent(new MouseEvent(L,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,p.x,p.y,1,true,MouseEvent.BUTTON3)); });
    Thread.sleep(600);
    JPopupMenu pm=null; for(MenuElement m: MenuSelectionManager.defaultManager().getSelectedPath()) if(m instanceof JPopupMenu) pm=(JPopupMenu)m;
    JMenuItem sq=null; for(Component c: pm.getComponents()) if(c instanceof JMenuItem){ System.out.println("menu: "+((JMenuItem)c).getText()); if(((JMenuItem)c).getText().startsWith("Squad")) sq=(JMenuItem)c; }
    final JMenuItem it=sq; SwingUtilities.invokeLater(()->{ MenuSelectionManager.defaultManager().clearSelectedPath(); it.doClick(); });
    final Dialog d=waitDialog("Squad"); Thread.sleep(1500); shot(d,"squad.png");
    SwingUtilities.invokeLater(()->d.dispose()); Thread.sleep(500);
    final JButton kb=(JButton)f(tp,"kitsBut"); SwingUtilities.invokeLater(()->kb.doClick());
    final Dialog k=waitDialog("Kits"); Thread.sleep(2500); if(k!=null) shot(k,"kits.png"); else System.out.println("no kits dialog");
    System.exit(0);
  }}
