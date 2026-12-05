import com.gladbox.driftscroll.AltTabOrder;
public class AltTabOrderTest {
 public static void main(String[] args){
  AltTabOrder o=new AltTabOrder(0);
  for(int i=0;i<300;i++){int target=(i+1)%3;int expected=i==0?1:2;if(o.tabs(target)!=expected)throw new AssertionError("cycle "+i);o.selected(target);}
  o=new AltTabOrder(0);o.selected(1);if(o.tabs(0)!=1||o.tabs(2)!=2)throw new AssertionError("skipped task");o.selected(0);if(o.tabs(0)!=0)throw new AssertionError("same app");
  o=new AltTabOrder(2);if(o.tabs(0)!=1||o.tabs(1)!=2)throw new AssertionError("partial queue");
  System.out.println("PASS: initial one-Tab switch, 300 cyclic transitions, skipped tasks, same-app and partial-queue ordering");
 }
}
