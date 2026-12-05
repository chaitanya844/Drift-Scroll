import com.gladbox.driftscroll.*;
import java.util.*;
public class FlowTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  for(int seed=0;seed<1000;seed++){
   FlowClock c=new FlowClock(10,40,40,60,5,8,new Random(seed));
   check(c.switchLeft>=600000&&c.switchLeft<=2400000);
   check(c.breakLeft>=2400000&&c.breakLeft<=3600000);
   long duration=c.restLength();check(duration>=300000&&duration<=480000);
   long remaining=c.switchLeft;c.advance(2000);check(c.switchLeft==remaining-2000);
   // No advancement is made during pauses, destination prompts, or automatic breaks.
   remaining=c.switchLeft;c.restLength();check(c.switchLeft==remaining);
   c.advance(Long.MAX_VALUE);check(c.switchLeft==0&&c.breakLeft==0&&c.reviewLeft==0);
   c.rested();check(c.breakLeft>=2400000);
  }
  check(!FlowClock.reviewAllowed(true,99,500));
  check(FlowClock.reviewAllowed(true,100,0));
  check(!FlowClock.reviewAllowed(false,100,11));
  check(FlowClock.reviewAllowed(false,0,12));
  boolean[] excel={false,false,true,true},done={false,false,false,false};
  check(FlowOrder.next(excel,done,0,false)==2);
  check(FlowOrder.next(excel,done,2,false)==0);
  done[0]=true;check(FlowOrder.next(excel,done,2,false)==1);
  done[1]=true;check(FlowOrder.next(excel,done,2,false)==2);
  done[2]=true;check(FlowOrder.next(excel,done,2,true)==3);
  done[3]=true;check(FlowOrder.next(excel,done,3,true)==-1);
  System.out.println("PASS: Flow switch/break ranges, active clocks, row-100 review gate, queue alternation, completion");
 }
}
