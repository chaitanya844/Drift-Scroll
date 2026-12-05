import com.gladbox.driftscroll.FlowStyle;
import java.util.Random;
public class FlowStyleTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  String code="def f():\n    x = 1\n    y = 2\n\nprint(f())\n";
  check(!FlowStyle.codeBoundary(code,code.indexOf("    y")));
  check(FlowStyle.codeBoundary(code,code.indexOf("\n\n")+1));
  check(FlowStyle.codeBoundary("    x = 1\nnext()\n",10));
  check(!FlowStyle.codeBoundary("hello\n",2));
  check(FlowStyle.codeBoundary(code,code.length()));
  check(!FlowStyle.switchAllowed(false,89999,90000));
  check(FlowStyle.switchAllowed(false,90000,90000));
  check(FlowStyle.switchAllowed(true,0,90000));
  FlowStyle focused=new FlowStyle(0,new Random(1)),relaxed=new FlowStyle(1,new Random(1)),careful=new FlowStyle(2,new Random(1));
  check(focused.pace(1000)<relaxed.pace(1000));
  check(careful.pace(1000)>relaxed.pace(1000));
  FlowStyle style=new FlowStyle(1,new Random(42));int last=-1,pauses=0;
  for(int i=0;i<10000;i++){
   int distance=style.reviewDistance();check(distance>=2&&distance<=7&&distance!=last);last=distance;
   long pause=style.boundary(i%5==0);if(pause>0){check(pause>=900&&pause<=2900);pauses++;}
   check(style.pace(1000)>=920&&style.pace(1000)<=1080);
   long interval=style.reviewInterval();check(interval>=180000&&interval<=480000);
  }
  check(pauses>500);
  check(new FlowStyle(1,new Random(2)).reorient("long_call(a + b, c * d)")>new FlowStyle(1,new Random(2)).reorient("42"));
  System.out.println("PASS: section heuristics, grace limits, mood ordering, smooth bounded pacing, review diversity, reorientation");
 }
}
