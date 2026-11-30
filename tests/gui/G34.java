import java.awt.*; import javax.swing.*;
public class G34 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(150000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Thread.sleep(6000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final Object tp=f(ed,"teamPan"); final int club=Integer.parseInt(a[1]);
    SwingUtilities.invokeLater(()->{ try{ call(tp,"openSquad",club);}catch(Exception x){x.printStackTrace();} });
    Dialog sq=waitDialog("Squad and tactics"); Thread.sleep(1500);
    final Object sd=sq; final Object fp=f(sd,"formPan"); final JList sl=(JList)f(fp,"squadList");
    // --- position selector on a starter (row 2)
    SwingUtilities.invokeAndWait(()->sl.setSelectedIndex(2)); Thread.sleep(800);
    final JComboBox rb=(JComboBox)f(fp,"roleBox");
    StringBuilder items=new StringBuilder(); for(int i=0;i<rb.getItemCount();i++){ Object o=rb.getItemAt(i); items.append(o).append(i==0?"*":"").append(" | ");} System.out.println("roles: "+items);
    System.out.println("box tooltip: "+rb.getToolTipText());
    ListCellRenderer r=rb.getRenderer(); JList dummy=new JList();
    for(int i=0;i<rb.getItemCount();i++){ Component c=r.getListCellRendererComponent(dummy,rb.getItemAt(i),i,false,false); System.out.print("["+rb.getItemAt(i)+" -> "+((JComponent)c).getToolTipText()+"] "); } System.out.println();
    SwingUtilities.invokeAndWait(()->rb.showPopup()); Thread.sleep(800); shot(sq,"g34_roles.png");
    SwingUtilities.invokeAndWait(()->rb.hidePopup());
    // select a header item: must revert
    int hi=-1; for(int i=0;i<rb.getItemCount();i++) if(rb.getItemAt(i).toString().equals("Midfield")) hi=i;
    final int fhi=hi; Object before=rb.getItemAt(0);
    SwingUtilities.invokeAndWait(()->rb.setSelectedIndex(fhi)); Thread.sleep(500);
    System.out.println("after header pick: selected="+rb.getSelectedItem()+" first="+rb.getItemAt(0)+" (before "+before+")");
    // --- edit player on row 2
    Object pl=sl.getSelectedValue(); System.out.println("player="+pl);
    SwingUtilities.invokeLater(()->{ try{ call(sd,"editSelected"); }catch(Exception x){x.printStackTrace();} });
    Dialog pd=waitDialog("Edit Player"); Thread.sleep(800);
    final Object pdo=pd; final JTextField nf=(JTextField)f(pdo,"nameField"), sf=(JTextField)f(pdo,"shirtField"), num=(JTextField)f(pdo,"numField");
    System.out.println("fields: name="+nf.getText()+" shirt="+sf.getText()+" num="+num.getText()+" numEnabled="+num.isEnabled()+" others="+java.util.Arrays.toString((int[])f(pdo,"otherNums")));
    shot(pd,"g34_edit.png");
    int[] others=(int[])f(pdo,"otherNums"); final String dup=String.valueOf(others[0]);
    SwingUtilities.invokeAndWait(()->{ nf.setText("Pérez Test"); sf.setText("Pérez ñ-1"); num.setText(dup); });
    final AbstractButton acc=btn(pd,"Accept"); SwingUtilities.invokeLater(()->acc.doClick());
    Dialog w=waitDialog("Edit Player"); // warning dialog has same title; find JOptionPane
    Thread.sleep(800); for(Window ww: Window.getWindows()) if(ww.isShowing() && ww instanceof JDialog && ww!=pd){ StringBuilder s=new StringBuilder(); G33.texts((Container)ww,s); System.out.println("warning: "+s); final AbstractButton ok=btn((Container)ww,"OK"); SwingUtilities.invokeAndWait(()->ok.doClick()); }
    SwingUtilities.invokeAndWait(()->num.setText("77")); SwingUtilities.invokeLater(()->acc.doClick()); Thread.sleep(1500);
    System.out.println("edit dialog visible after accept="+pd.isShowing());
    editor.OptionFile of=(editor.OptionFile)f(ed,"of");
    Object p2=sl.getSelectedValue(); int idx=(Integer)f(p2,"index");
    editor.Player np=new editor.Player(of,idx,0);
    System.out.println("saved: name="+np.name+" shirt="+np.getShirtName()+" number="+call(sd,"number",2));
    shot(sq,"g34_after.png");
    System.exit(0);
  }}
