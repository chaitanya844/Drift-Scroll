package com.gladbox.driftscroll;
import android.content.Context;
import android.widget.*;
public final class PaceControls {
    public interface Listener {void changed(int oldSpeed,int speed);}
    public static int saved(Context c){return Math.max(50,Math.min(150,c.getSharedPreferences("pace",0).getInt("speed",100)));}
    public static long scale(long delay,int speed){return Math.max(20,Math.round(delay*100.0/Math.max(50,Math.min(150,speed))));}
    public static void add(Context c,LinearLayout root,Listener listener){
        TextView label=new TextView(c);root.addView(label);
        SeekBar slider=new SeekBar(c);slider.setMax(100);int initial=saved(c);slider.setProgress(initial-50);root.addView(slider);
        label.setText("Typing pace: "+initial+"% · Slower ↔ Faster");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            int previous=initial;
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int progress,boolean user){
                int speed=progress+50;label.setText("Typing pace: "+speed+"% · Slower ↔ Faster");
                if(user){c.getSharedPreferences("pace",0).edit().putInt("speed",speed).apply();listener.changed(previous,speed);}
                previous=speed;
            }
        });
    }
}
