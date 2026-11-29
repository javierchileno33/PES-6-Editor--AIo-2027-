package editor;
import java.io.*;
public class HK { public static void main(String[] a) throws Exception {
 System.out.println("can clean: "+KitserverInstall.cannotHook(new File(a[0])));
 System.out.println(KitserverInstall.hook(new File(a[0]),"T"));
 System.out.println("hooked now: "+KitserverInstall.hooked(new File(a[0])));
 for(int i=1;i<a.length;i++) System.out.println("can "+a[i]+": "+KitserverInstall.cannotHook(new File(a[i])));
}}
