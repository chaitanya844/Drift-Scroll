import com.gladbox.driftscroll.TypingSchedule;
import java.time.*;
import java.util.*;
public class TypingScheduleTest {
 public static void main(String[] args){
  TimeZone zone=TimeZone.getTimeZone("Asia/Kolkata");
  long now=ZonedDateTime.of(2026,12,2,10,30,15,0,zone.toZoneId()).toInstant().toEpochMilli();
  long future=TypingSchedule.next(now,11,0,zone);
  if(future-now!=1785000)throw new AssertionError();
  long tomorrow=TypingSchedule.next(now,10,30,zone);
  if(tomorrow-now!=86385000)throw new AssertionError();
  long boundary=ZonedDateTime.of(2026,12,31,23,59,50,0,zone.toZoneId()).toInstant().toEpochMilli();
  if(TypingSchedule.next(boundary,0,0,zone)-boundary!=10000)throw new AssertionError();
  System.out.println("PASS: local start times, past-time rollover, year boundary");
 }
}
