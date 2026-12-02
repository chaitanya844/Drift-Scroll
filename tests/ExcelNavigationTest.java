import com.gladbox.driftscroll.ExcelNavigation;
public class ExcelNavigationTest {
 public static void main(String[] args) {
  ExcelNavigation n=new ExcelNavigation();
  if(n.toward("A1")!=ExcelNavigation.Move.NONE)throw new AssertionError();
  int[] counts={0,4,25,20,26};
  String[] targets={"A1","C3","AA4","Q14","A4"};
  for(int i=0;i<targets.length;i++){
   int steps=0;
   while(n.toward(targets[i])!=ExcelNavigation.Move.NONE){
    var move=n.toward(targets[i]);
    if(n.toward(targets[i])!=move)throw new AssertionError("Unaccepted movement advanced");
    n.accepted(move);if(++steps>100)throw new AssertionError();
   }
   if(steps!=counts[i])throw new AssertionError(targets[i]+": "+steps);
  }
  n=new ExcelNavigation();
  for(String target:new String[]{"A1","B1","Q14","A15","XFD15","XFC15"}) {
   while(n.toward(target)!=ExcelNavigation.Move.NONE)n.accepted(n.toward(target));
   var commit=n.commitMove();
   if(commit!=(target.startsWith("XFD")?ExcelNavigation.Move.LEFT:ExcelNavigation.Move.RIGHT))throw new AssertionError("Commit direction");
   n.accepted(commit);
   if(n.toward(target)!=(commit==ExcelNavigation.Move.RIGHT?ExcelNavigation.Move.LEFT:ExcelNavigation.Move.RIGHT))throw new AssertionError("Commit caused row drift");
  }
  for(String bad:new String[]{"A0","XFE1","A1048577","bad"}) {
   boolean rejected=false;try{n.toward(bad);}catch(IllegalArgumentException e){rejected=true;}
   if(!rejected)throw new AssertionError();
  }
  System.out.println("PASS: sparse cells, row transitions, multi-letter columns, position retained between steps, invalid bounds");
 }
}
