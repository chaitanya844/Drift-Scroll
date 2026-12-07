import com.gladbox.driftscroll.StopTime;
import java.time.*;import java.util.*;
public class StopTimeTest {
 public static void main(String[] args){TimeZone zone=TimeZone.getTimeZone("Asia/Kolkata");long now=ZonedDateTime.of(2026,12,6,23,0,0,0,zone.toZoneId()).toInstant().toEpochMilli();long at=StopTime.next(now,4,0,zone);
 if(at-now!=5*3600000L)throw new AssertionError("next morning");
 if(StopTime.expired(at,at-1)||!StopTime.expired(at,at)||!StopTime.expired(at,at+1)||StopTime.expired(0,at))throw new AssertionError("boundary");
 if(StopTime.next(at,4,0,zone)!=at+86400000L)throw new AssertionError("rollover");
 System.out.println("PASS: next-day 4 AM, exact expiry boundary, disabled state and rollover");}
}
