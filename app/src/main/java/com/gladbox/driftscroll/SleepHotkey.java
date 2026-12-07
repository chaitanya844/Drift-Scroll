package com.gladbox.driftscroll;
import android.os.*;
import android.view.*;
import android.view.inputmethod.InputConnection;
import java.util.function.*;
/** Only the explicitly authorized final hotkey bypasses the stop deadline. */
public final class SleepHotkey {
 private final Handler handler;private final BooleanSupplier allowed;private final Consumer<Boolean> finished;
 private InputConnection connection;private int phase;private boolean ctrl,alt,f9;
 public SleepHotkey(Handler h,BooleanSupplier a,Consumer<Boolean> f){handler=h;allowed=a;finished=f;}
 public void start(InputConnection c){cancel();connection=c;handler.post(step);}
 private boolean event(int key,boolean down,int meta){long now=SystemClock.uptimeMillis();return connection.sendKeyEvent(new KeyEvent(now,now,down?KeyEvent.ACTION_DOWN:KeyEvent.ACTION_UP,key,0,meta,KeyCharacterMap.VIRTUAL_KEYBOARD,0,KeyEvent.FLAG_SOFT_KEYBOARD,InputDevice.SOURCE_KEYBOARD));}
 private final Runnable step=new Runnable(){public void run(){
  boolean ok=false;
  try{
   if(connection==null||!allowed.getAsBoolean()){cancel();finished.accept(false);return;}
   int meta=KeyEvent.META_CTRL_ON|KeyEvent.META_CTRL_LEFT_ON|KeyEvent.META_ALT_ON|KeyEvent.META_ALT_LEFT_ON;
   switch(phase++){
    case 0:ctrl=true;ok=event(KeyEvent.KEYCODE_CTRL_LEFT,true,KeyEvent.META_CTRL_ON|KeyEvent.META_CTRL_LEFT_ON);break;
    case 1:alt=true;ok=event(KeyEvent.KEYCODE_ALT_LEFT,true,meta);break;
    case 2:f9=true;ok=event(KeyEvent.KEYCODE_F9,true,meta);break;
    default:ok=release();connection=null;finished.accept(ok);return;
   }
  }catch(RuntimeException ignored){}
  if(!ok){cancel();finished.accept(false);}else handler.postDelayed(this,150);
 }};
 private boolean release(){boolean ok=true;if(connection==null)return true;
  try{if(f9)ok=event(KeyEvent.KEYCODE_F9,false,KeyEvent.META_CTRL_ON|KeyEvent.META_ALT_ON)&&ok;}catch(RuntimeException e){ok=false;}
  try{if(alt)ok=event(KeyEvent.KEYCODE_ALT_LEFT,false,KeyEvent.META_CTRL_ON)&&ok;}catch(RuntimeException e){ok=false;}
  try{if(ctrl)ok=event(KeyEvent.KEYCODE_CTRL_LEFT,false,0)&&ok;}catch(RuntimeException e){ok=false;}
  ctrl=alt=f9=false;return ok;
 }
 public void cancel(){handler.removeCallbacks(step);release();connection=null;phase=0;}
}
