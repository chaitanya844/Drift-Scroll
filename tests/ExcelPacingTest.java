import com.gladbox.driftscroll.ExcelPacing;
import java.util.Random;
public class ExcelPacingTest {
 public static void main(String[] args){
  ExcelPacing p=new ExcelPacing(450,2,3,false,new Random(42));
  for(int i=0;i<10000;i++){
   long a=p.arrowDelay(),c=p.beforeCell(false),r=p.beforeCell(true);
   if(a<250||a>650||c<1000||c>3000||r<3000||r>8000)throw new AssertionError();
  }
  p=new ExcelPacing(450,0,0,true,new Random(42));
  int gap=0,breaks=0;
  for(int i=0;i<1000;i++){
   gap++;long t=p.beforeCell(false);
   if(t>20){if(gap<5||gap>9||t<3000||t>7000)throw new AssertionError();gap=0;breaks++;}
  }
  if(breaks<100)throw new AssertionError();
  p=new ExcelPacing(Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE,true,new Random(42));
  if(p.beforeCell(true)<0||p.arrowDelay()<0)throw new AssertionError();
  System.out.println("PASS: relaxed timing ranges, break frequency, and large timing values");
 }
}
