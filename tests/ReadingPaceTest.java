import com.gladbox.driftscroll.ReadingPace;
import java.util.Random;
public class ReadingPaceTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  ReadingPace a=new ReadingPace(new Random(1)),b=new ReadingPace(new Random(1));
  check(b.beforeLine("def calculate_total(values, weights):")>a.beforeLine("x = 1"));
  a=new ReadingPace(new Random(2));b=new ReadingPace(new Random(2));
  check(b.beforeCell("A descriptive value with several words",false)>a.beforeCell("42",true));
  a=new ReadingPace(new Random(3));
  long warm=a.characterDelay(100,false,false),settled=0;
  for(int i=0;i<100;i++)settled=a.characterDelay(100,false,false);
  check(warm>settled);
  for(int i=0;i<45000;i++)settled=a.characterDelay(100,false,false);
  check(settled>warm*.85);
  check(a.characterDelay(100,false,true)>settled);
  a=new ReadingPace(new Random(4));
  int gap=0,checks=0;
  for(int i=0;i<1000;i++){
   gap++;long delay=a.checkingPause();
   if(delay>0){check(gap>=4&&gap<=8&&delay>=700&&delay<=2300);gap=0;checks++;}
   int distance=a.reviewDistance();check(distance>=2&&distance<=7);
   long before=a.beforeSwitch(),after=a.afterSwitch(),step=a.reviewStep(),pause=a.reviewPause();
   check(before>=900&&before<=2500&&after>=1800&&after<=4200);
   check(step>=350&&step<=900&&pause>=1800&&pause<=4500);
  }
  check(checks>100);
  check(a.characterDelay(Integer.MAX_VALUE*1000L,false,true)>0);
  ReadingPace rested=new ReadingPace(new Random(7)),baseline=new ReadingPace(new Random(7));
  for(int i=0;i<100;i++){rested.characterDelay(100,false,false);baseline.characterDelay(100,false,false);}
  rested.afterBreak();
  check(rested.characterDelay(100,false,false)>baseline.characterDelay(100,false,false));
  for(int i=0;i<60;i++){rested.characterDelay(100,false,false);baseline.characterDelay(100,false,false);}
  check(rested.characterDelay(100,false,false)==baseline.characterDelay(100,false,false));
  ReadingPace familiar=new ReadingPace(new Random(9));
  long first=familiar.beforeCell("120",true),last=first;
  for(int i=0;i<10;i++)last=familiar.beforeCell("125",true);
  check(last<first);
  check(familiar.punctuationPause('(',true)>0);
  check(familiar.punctuationPause('.',false)>0);
  check(familiar.punctuationPause('x',true)==0);
  System.out.println("PASS: complexity/length-aware pauses, numeric pacing, warmup and gradual pace, bounded checks and transitions");
 }
}
