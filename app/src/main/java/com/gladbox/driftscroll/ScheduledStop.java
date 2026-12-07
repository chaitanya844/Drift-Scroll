package com.gladbox.driftscroll;
import android.app.*;
import android.content.*;
import android.widget.*;
import java.util.*;
public final class ScheduledStop {
 public static long deadline(Context c){return c.getSharedPreferences("scheduledStop",0).getLong("at",0);}
 public static boolean expired(Context c){long at=deadline(c);return StopTime.expired(at,System.currentTimeMillis());}
 public static String label(Context c){long at=deadline(c);return at==0?"Schedule stop: off":(expired(c)?"Stop time reached: ":"Stop all input: ")+android.text.format.DateFormat.format("EEE, MMM d h:mm a",at);}
 public static void controls(Activity a,LinearLayout root){
  Button set=new Button(a);set.setTag("scheduled-stop");set.setText(label(a));root.addView(set);
  set.setOnClickListener(v->{Calendar now=Calendar.getInstance();new TimePickerDialog(a,(picker,h,m)->{
   long chosen=StopTime.next(System.currentTimeMillis(),h,m,TimeZone.getDefault());
   a.getSharedPreferences("scheduledStop",0).edit().putLong("at",chosen).apply();set.setText(label(a));
   new AlertDialog.Builder(a).setMessage(label(a)+". This one-time deadline applies to scrolling, code, Excel and Flow, including pauses and breaks. Clear or change it before starting another session after it expires.").setPositiveButton("OK",null).show();
  },now.get(Calendar.HOUR_OF_DAY),now.get(Calendar.MINUTE),android.text.format.DateFormat.is24HourFormat(a)).show();});
  Button clear=new Button(a);clear.setText("Clear scheduled stop");root.addView(clear);clear.setOnClickListener(v->{a.getSharedPreferences("scheduledStop",0).edit().remove("at").apply();set.setText(label(a));});
 }
}
