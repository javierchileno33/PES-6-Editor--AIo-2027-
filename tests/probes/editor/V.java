package editor;
import java.io.*;
public class V { public static void main(String[] a) throws Exception {
 for(String f: a){ byte[] b=GdbAssets.readAll(new File(f)); HeadRender.Mesh m=HeadRender.parse(b);
  int nv=m.p.length/3, bad=0; float mn[]={1e9f,1e9f,1e9f}, mx[]={-1e9f,-1e9f,-1e9f};
  for(int i=0;i<nv;i++){ boolean ok=true; for(int k=0;k<3;k++){ float v=m.p[i*3+k]; if(Float.isNaN(v)||Math.abs(v)>120){ok=false;} else {mn[k]=Math.min(mn[k],v); mx[k]=Math.max(mx[k],v);} } if(!ok) bad++; }
  int nt=m.tri.length; int badTri=0; for(int t: m.tri) if(t<0||t>=nv) badTri++;
  // uv range
  float umin=9,umax=-9,vmin=9,vmax=-9; for(int i=0;i<nv;i++){ umin=Math.min(umin,m.uv[2*i]); umax=Math.max(umax,m.uv[2*i]); vmin=Math.min(vmin,m.uv[2*i+1]); vmax=Math.max(vmax,m.uv[2*i+1]); }
  System.out.printf("%s: verts=%d bad=%d tri-idx=%d badIdx=%d x[%.1f,%.1f] y[%.1f,%.1f] z[%.1f,%.1f] u[%.2f,%.2f] v[%.2f,%.2f]%n", new File(f).getName()+" "+new File(f).getParentFile().getParentFile().getParentFile().getParentFile().getName(), nv,bad,nt,badTri,mn[0],mx[0],mn[1],mx[1],mn[2],mx[2],umin,umax,vmin,vmax);
 }}}
