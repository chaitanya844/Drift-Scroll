package com.gladbox.driftscroll;
import java.util.*;
public final class StopTime {
 public static long next(long now,int hour,int minute,TimeZone zone){
  if(hour<0||hour>23||minute<0||minute>59)throw new IllegalArgumentException();
  Calendar c=Calendar.getInstance(zone);c.setTimeInMillis(now);c.set(Calendar.HOUR_OF_DAY,hour);c.set(Calendar.MINUTE,minute);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
  if(c.getTimeInMillis()<=now)c.add(Calendar.DAY_OF_MONTH,1);return c.getTimeInMillis();
 }
 public static boolean expired(long deadline,long now){return deadline>0&&now>=deadline;}
}
