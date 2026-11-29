package editor;
import java.io.*; import java.util.*;
public class K2 { public static void main(String[] a) throws Exception {
 File src=KitserverInstall.builtIn(); List<String> pr=new ArrayList<>(); System.out.println(KitserverInstall.plan(new File(a[0]),src,pr)+" problems="+pr);
 System.out.println(KitserverInstall.install(new File(a[0]),src,false)); }}
