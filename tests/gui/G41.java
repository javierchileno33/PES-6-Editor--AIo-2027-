import java.awt.*; import javax.swing.*;
public class G41 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(150000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Thread.sleep(6000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final Object tp=f(ed,"teamPan"); final JList l=(JList)f(tp,"list");
    int row=-1; for(int i=0;i<l.getModel().getSize();i++){ Object o=l.getModel().getElementAt(i); if(o instanceof Integer && ((Integer)o)==Integer.parseInt(a[1])) row=i; }
    final int r=row; SwingUtilities.invokeAndWait(()->l.setSelectedIndex(r)); Thread.sleep(800);
    final AbstractButton kb=btn(ed,"Kits..."); SwingUtilities.invokeLater(()->kb.doClick());
    Dialog kd=waitDialog("Kits - "); Thread.sleep(2000); System.out.println("kits dialog: "+kd.getTitle());
    for(int round=0; round<2; round++){
      final AbstractButton ex=btn(kd,"Export kit(s)..."); SwingUtilities.invokeLater(()->ex.doClick());
      Dialog q=waitDialog("Export kits - "); Thread.sleep(500);
      java.util.List<JRadioButton> rs=new java.util.ArrayList<>(); radios(q,rs); for(JRadioButton rb: rs) System.out.println("  radio: "+rb.getText()+" sel="+rb.isSelected()+" en="+rb.isEnabled());
      final JRadioButton pick=rs.get(round==0?1:0); final JRadioButton fmt=rs.get(round==0?2:3);
      SwingUtilities.invokeAndWait(()->{ pick.setSelected(true); fmt.setSelected(true); });
      if(round==0) shot(q,"g41_ask.png");
      final AbstractButton ok=btn(q,"OK"); SwingUtilities.invokeLater(()->ok.doClick());
      final JFileChooser fc=waitChooser(); final String target=round==0? a[2]+"/all.zip" : a[2];
      SwingUtilities.invokeAndWait(()->{ fc.setSelectedFile(new java.io.File(target)); fc.approveSelection(); });
      Thread.sleep(3000);
      for(Window w: Window.getWindows()) if(w.isShowing() && w instanceof JDialog && ((JDialog)w).getTitle().equals("Export kits")){ StringBuilder s=new StringBuilder(); G33.texts((Container)w,s); System.out.println("msg: "+s.toString().replace('\n',' ')); final AbstractButton o2=btn((Container)w,"OK"); SwingUtilities.invokeAndWait(()->o2.doClick()); }
    }
    System.exit(0);
  }
  static void radios(Container c, java.util.List<JRadioButton> l){ for(Component k: c.getComponents()){ if(k instanceof JRadioButton) l.add((JRadioButton)k); else if(k instanceof Container) radios((Container)k,l);} }
}
