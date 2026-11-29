import java.awt.*; import javax.swing.*;
public class G33 extends G6 {
  static void clickDialogButton(String title, String text) throws Exception { Dialog d=waitDialog(title); if(d==null){System.out.println("no dialog "+title); return;} final AbstractButton b=btn(d,text); SwingUtilities.invokeAndWait(()->b.doClick()); Thread.sleep(500); }
  static String dialogText(String title) throws Exception { Dialog d=waitDialog(title); if(d==null) return null; StringBuilder s=new StringBuilder(); texts(d,s); return s.toString(); }
  static void texts(Container c, StringBuilder s){ for(Component k: c.getComponents()){ if(k instanceof JLabel) s.append(((JLabel)k).getText()).append(" | "); if(k instanceof Container) texts((Container)k,s);} }
  static void choose(String title, String option) throws Exception { Dialog d=waitDialog(title); java.util.List<JComboBox> l=new java.util.ArrayList<>(); combos(d,l); final JComboBox cb=l.get(0); SwingUtilities.invokeAndWait(()->cb.setSelectedItem(option)); final AbstractButton ok=btn(d,"OK"); SwingUtilities.invokeAndWait(()->ok.doClick()); Thread.sleep(500);}
  static void combos(Container c, java.util.List<JComboBox> l){ for(Component k: c.getComponents()){ if(k instanceof JComboBox) l.add((JComboBox)k); else if(k instanceof Container) combos((Container)k,l);} }
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(120000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); G30.collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[1])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); }
    Thread.sleep(5000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final Object tp=f(ed,"teamPan"); String[] lt=(String[])f(tp,"listText");
    for(int n=57;n<64;n++) System.out.println(" "+lt[140+n]);
    System.out.println("before: "+probe(a[1]));
    // 1. Gales (31) Europe p2 -> Africa
    SwingUtilities.invokeLater(()->{ try{ call(tp,"chooseRegion",31); }catch(Exception x){ x.printStackTrace(); } }); String t=dialogText("Move to another region"); System.out.println("confirm: "+t.replaceAll("<[^>]+>"," ").replaceAll("\\s+"," ").substring(0,200));
    clickDialogButton("Move to another region","OK"); clickDialogButton("Move to another region","OK");
    System.out.println("after Gales->Africa: "+probe(a[1]));
    shot(ed,"g33_moved.png");
    // 2. back
    SwingUtilities.invokeLater(()->{ try{ call(tp,"chooseRegion",31); }catch(Exception x){ x.printStackTrace(); } }); clickDialogButton("Move to another region","OK"); clickDialogButton("Move to another region","OK");
    System.out.println("after back: "+probe(a[1]));
    // 3. middle team -> refused
    SwingUtilities.invokeLater(()->{ try{ call(tp,"chooseRegion",35); }catch(Exception x){ x.printStackTrace(); } }); System.out.println("middle: "+dialogText("Move to another region").replaceAll("\\s+"," ")); clickDialogButton("Move to another region","OK");
    // 4. Marruecos 58 -> European Cup, then back
    SwingUtilities.invokeLater(()->{ try{ call(tp,"chooseExtraCup",58); }catch(Exception x){ x.printStackTrace(); } }); choose("Regional cup of an extra slot","European Cup (with Europe page 2)"); System.out.println("extra confirm: "+dialogText("Regional cup of an extra slot").replaceAll("<[^>]+>"," ").replaceAll("\\s+"," ")); clickDialogButton("Regional cup of an extra slot","OK");
    System.out.println("after Marruecos->Euro: "+probe(a[1]));
    lt=(String[])f(tp,"listText"); System.out.println(" "+lt[140+58]);
    SwingUtilities.invokeLater(()->{ try{ call(tp,"chooseExtraCup",58); }catch(Exception x){ x.printStackTrace(); } }); choose("Regional cup of an extra slot","No regional cup"); clickDialogButton("Regional cup of an extra slot","OK");
    System.out.println("after back: "+probe(a[1]));
    // 5. Bolivia 62 (middle of 60-63 America) -> none refused
    SwingUtilities.invokeLater(()->{ try{ call(tp,"chooseExtraCup",62); }catch(Exception x){ x.printStackTrace(); } }); choose("Regional cup of an extra slot","No regional cup"); System.out.println("bolivia: "+dialogText("Regional cup of an extra slot").replaceAll("\\s+"," ")); clickDialogButton("Regional cup of an extra slot","OK");
    System.exit(0);
  }
  static String probe(String dir){ try{ Class<?> c=Class.forName("editor.ExeLeagues"); java.lang.reflect.Method m=c.getDeclaredMethod("read",java.io.File.class); m.setAccessible(true); Object e=m.invoke(null,new java.io.File(dir,"PES6.exe")); int[] nat=(int[])f(e,"nat"); int[] ex=(int[])f(e,"extra"); return java.util.Arrays.toString(nat)+" extra="+java.util.Arrays.toString(ex)+" natProblem="+f(e,"natProblem"); }catch(Exception x){ return x.toString(); } }
}
