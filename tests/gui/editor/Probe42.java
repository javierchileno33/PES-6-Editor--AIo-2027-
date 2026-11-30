package editor;
public class Probe42 {
  /** club name -> uni folder | chant | first player | emblem id, for the clubs of every group */
  public static java.util.Map<String,String> snap(OptionFile of){
    java.util.Map<String,String> m=new java.util.TreeMap<>(); GdbAssets gdb=PatchConfig.get(of).gdb(); ChantTable ct=ChantTable.of(of);
    for(int c=0;c<Clubs.total;c++){ String n=Clubs.getName(of,c); int kid=PatchConfig.kitId(c); String uni=gdb.mapped("uni",kid); int sa=c+73; int p0=of.toInt(of.data[TeamTransfer.slotAdr(sa)])|(of.toInt(of.data[TeamTransfer.slotAdr(sa)+1])<<8);
      m.put(n+"#"+c, (uni==null?"-":uni)+"|ch"+(ct.ok()?ct.get(kid):-9)+"|p"+new Player(of,p0,0).name); }
    return m; }
  public static String groups(OptionFile of){ StringBuilder b=new StringBuilder(); for(LeagueGroups.Group g: LeagueGroups.all(of)) if(LeagueSort.sortable(g)) b.append(g.key).append(':').append(LeagueSort.plan(of,g).size()).append(' '); return b.toString(); }
  public static String order(OptionFile of, String key){ for(LeagueGroups.Group g: LeagueGroups.all(of)) if(g.key.equals(key)){ StringBuilder b=new StringBuilder(); for(int c=g.from;c<=g.to;c++) b.append(Clubs.getName(of,c)).append(", "); return b.toString(); } return null; }
  public static Object group(OptionFile of, String key){ for(LeagueGroups.Group g: LeagueGroups.all(of)) if(g.key.equals(key)) return g; return null; }
}
