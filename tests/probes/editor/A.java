package editor;
import java.io.*;
public class A { public static void main(String[] a) throws Exception { AfsArchive x=AfsArchive.open(new File(a[0]),null); System.out.println(x.ok()+" "+x.count()+" "+x.name(5284));
 int e=Integer.parseInt(a[1]); byte[] b=x.read(e); Adx h=Adx.header(b); System.out.println(h.describe()+" enc="+h.encoding+" encr="+h.encrypted+" cutoff="+h.cutoff+" start="+h.dataStart);
 try(FileOutputStream o=new FileOutputStream("/tmp/ex/e.adx")){o.write(b);} byte[] p=h.decode(b); try(FileOutputStream o=new FileOutputStream("/tmp/ex/ours.raw")){o.write(p);} System.out.println("pcm "+p.length); }}
