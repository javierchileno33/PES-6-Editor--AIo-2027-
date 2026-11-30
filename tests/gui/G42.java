import java.awt.*; import javax.swing.*;
public class G42 extends G6 {
  public static void main(String[] a) throws Exception {
    new Thread(()->{ try{Thread.sleep(200000);}catch(Exception e){} System.out.println("TIMEOUT"); System.exit(5); }).start();
    SwingUtilities.invokeLater(()->{ editor.PESUtils.systemUI(); new editor.Editor(); });
    final JFileChooser ch=waitChooser(); SwingUtilities.invokeAndWait(()->{ ch.setSelectedFile(new java.io.File(a[0])); ch.approveSelection(); });
    Dialog pd=waitDialog("Patch folders");
    if(pd!=null){ java.util.List<JTextField> tfs=new java.util.ArrayList<>(); G30.collect(pd,tfs); tfs.removeIf(t->SwingUtilities.getAncestorOfClass(JComboBox.class,t)!=null); final JTextField g0=tfs.get(0); SwingUtilities.invokeAndWait(()->g0.setText(a[1])); final AbstractButton au=btn(pd,"Auto search"); SwingUtilities.invokeAndWait(()->au.doClick()); Thread.sleep(1500); final AbstractButton sv=btn(pd,"Save"); SwingUtilities.invokeAndWait(()->sv.doClick()); }
    Thread.sleep(5000);
    editor.Editor ed=null; for(Frame fr: Frame.getFrames()) if(fr instanceof editor.Editor && fr.isShowing()) ed=(editor.Editor)fr;
    final editor.OptionFile of=(editor.OptionFile)f(ed,"of"); final Object tp=f(ed,"teamPan");
    System.out.println("plans: "+editor.Probe42.groups(of));
    java.util.Map<String,String> before=editor.Probe42.snap(of);
    String key=a[2]; System.out.println("before "+key+": "+editor.Probe42.order(of,key));
    final Object g=editor.Probe42.group(of,key);
    SwingUtilities.invokeLater(()->{ try{ java.lang.reflect.Method m=tp.getClass().getDeclaredMethod("sortLeague",Class.forName("editor.LeagueGroups$Group")); m.setAccessible(true); m.invoke(tp,g);}catch(Exception x){x.printStackTrace();} });
    Dialog q=waitDialog("Sort A-Z"); Thread.sleep(500); shot(q,"g42_ask.png"); { StringBuilder s0=new StringBuilder(); G33.texts(q,s0); System.out.println("first dialog: "+s0.toString().replace((char)10,(char)32)); }
    final AbstractButton ok=btn(q,"OK"); SwingUtilities.invokeLater(()->ok.doClick());
    Thread.sleep(6000);
    for(Window w: Window.getWindows()) if(w.isShowing() && w instanceof JDialog && ((JDialog)w).getTitle().equals("Sort A-Z")){ StringBuilder s=new StringBuilder(); G33.texts((Container)w,s); System.out.println("msg: "+s.toString().replace('\n',' ')); final AbstractButton o2=btn((Container)w,"OK"); SwingUtilities.invokeAndWait(()->o2.doClick()); }
    System.out.println("after  "+key+": "+editor.Probe42.order(of,key));
    java.util.Map<String,String> after=editor.Probe42.snap(of);
    // compare per club name (ignore slot)
    java.util.Map<String,String> bn=new java.util.TreeMap<>(), an=new java.util.TreeMap<>();
    for(java.util.Map.Entry<String,String> e: before.entrySet()) bn.merge(e.getKey().replaceAll("#\\d+$",""), e.getValue(), (x,y)->x+";"+y);
    for(java.util.Map.Entry<String,String> e: after.entrySet()) an.merge(e.getKey().replaceAll("#\\d+$",""), e.getValue(), (x,y)->x+";"+y);
    int diff=0; for(String k: bn.keySet()) if(!bn.get(k).equals(an.get(k))){ diff++; if(diff<6) System.out.println("  DIFF "+k+": "+bn.get(k)+" -> "+an.get(k)); }
    System.out.println("clubs whose kits/chant/first player changed: "+diff+" of "+bn.size());
    System.out.println("plans after: "+editor.Probe42.groups(of));
    Thread.sleep(500); shot(ed,"g42_team.png");
    System.exit(0);
  }}
