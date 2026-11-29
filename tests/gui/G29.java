import java.awt.*; import javax.swing.*;
public class G29 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(90000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Thread.sleep(6000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    JTabbedPane tabs=(JTabbedPane)f(ed,"tabbedPane");
    StringBuilder t=new StringBuilder(); for(int i=0;i<tabs.getTabCount();i++) t.append("[").append(tabs.getTitleAt(i)).append("] "); System.out.println("tabs: "+t);
    JMenuBar mb=ed.getJMenuBar(); for(int i=0;i<mb.getMenuCount();i++){ JMenu m=mb.getMenu(i); StringBuilder b=new StringBuilder(m.getText()+": "); for(int k=0;k<m.getItemCount();k++){ JMenuItem it=m.getItem(k); b.append(it==null?"---":it.getText()).append(" | ");} System.out.println(b);} 
    System.out.println("window="+ed.getWidth()+"x"+ed.getHeight());
    final JTabbedPane tp=tabs; SwingUtilities.invokeAndWait(()->tp.setSelectedIndex(2)); Thread.sleep(800);
    shot(ed,a[1]+"_tabs.png"); System.exit(0);
  }}
