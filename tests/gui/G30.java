import java.awt.*; import javax.swing.*;
public class G30 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(90000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    for(int round=0; round<2; round++){
      if(pd==null){ System.out.println("no dialog"); break; }
      java.util.List<JTextField> tfs=new java.util.ArrayList<>(); collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null);
      final JTextField g0=tfs.get(0); final String dir=a[2+round];
      SwingUtilities.invokeAndWait(()->{ g0.setText(dir); for(int k=1;k<tfs.size();k++) tfs.get(k).setText(""); });
      final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500);
      final AbstractButton te=btn(pd,"Test"); SwingUtilities.invokeAndWait(()->te.doClick()); Thread.sleep(1500);
      JLabel res=findLabel(pd); System.out.println("dir="+dir+" result="+res.getText()+" color="+res.getForeground());
      shot(pd,a[1]+"_r"+round+".png");
      if(round==0){ final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); Thread.sleep(3000);
        editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
        final JMenu tool=ed.getJMenuBar().getMenu(1); final JMenuItem it=tool.getItem(0);
        SwingUtilities.invokeLater(()->it.doClick()); pd=waitDialog("Patch folders"); }
    }
    System.exit(0);
  }
  static JLabel findLabel(Container c){ for(Component k: c.getComponents()){ if(k instanceof JLabel){ String t=((JLabel)k).getText(); if(t!=null&&(t.startsWith("Correct")||t.startsWith("Error"))) return (JLabel)k;} if(k instanceof Container){ JLabel r=findLabel((Container)k); if(r!=null) return r;} } return null; }
  static void collect(Container c, java.util.List<JTextField> l){ for(Component k: c.getComponents()){ if(k instanceof JTextField) l.add((JTextField)k); else if(k instanceof Container) collect((Container)k,l);} }
}
