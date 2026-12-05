package com.gladbox.driftscroll;
import android.app.Activity;
import android.os.*;
import android.graphics.Typeface;
import android.widget.*;
import android.view.View;
import java.util.Random;

public class PracticeActivity extends Activity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final String[] samples={
        "def total(values):\n    result = 0\n    for value in values:\n        result += value\n    return result\n",
        "120\n125\n130\n135\n140\n145\n150\n",
        "Project notes: first draft.\nReview the results, then continue.\nThe next item has a longer description.\n"
    };
    private Spinner pattern;
    private TextView output,status;
    private String sample;
    private int position,prepared=-1,speed;
    private boolean running;
    private ReadingPace pace;
    private TypingRhythm rhythm;
    private LinearLayout root;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);scroll.addView(root);setContentView(scroll);DriftTheme.header(this,root);
        label("Practice typing");
        label("Local timing demonstration only. No keyboard events, remote typing, or PC sleep. Excel samples show one cell per line; navigation and typo recovery are not simulated.");
        pattern=new Spinner(this);pattern.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Code","Short numeric cells","Long text cells"}));root.addView(pattern);
        speed=PaceControls.saved(this);PaceControls.add(this,root,(oldSpeed,newSpeed)->speed=newSpeed);
        Button start=new Button(this);start.setText("Start preview");root.addView(start);start.setOnClickListener(v->start());
        Button stop=new Button(this);stop.setText("Stop preview");root.addView(stop);stop.setOnClickListener(v->stop());
        status=new TextView(this);root.addView(status);
        output=new TextView(this);output.setTypeface(Typeface.MONOSPACE);output.setTextSize(17);root.addView(output);
        pattern.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){}public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){stop();}});
    }
    private void label(String text){TextView v=new TextView(this);v.setText(text);v.setPadding(0,12,0,12);root.addView(v);}
    private void start(){
        stop();int mode=pattern.getSelectedItemPosition();sample=samples[mode];position=0;prepared=-1;pace=new ReadingPace(new Random());
        android.content.SharedPreferences settings=getSharedPreferences(mode==0?"typing":"excel",MODE_PRIVATE);
        try{
            int base=Integer.parseInt(settings.getString("charMillis",mode==0?"80":"160"));
            int line=Integer.parseInt(settings.getString("lineSeconds","2"));
            rhythm=new TypingRhythm(sample,base,line,true,new Random());
        }catch(IllegalArgumentException e){status.setText("Check typing timing settings first.");return;}
        output.setText("");running=true;status.setText("Preview running");handler.post(tick);
    }
    private final Runnable tick=new Runnable(){public void run(){
        if(!running)return;
        int mode=pattern.getSelectedItemPosition();
        if(position>=sample.length()){running=false;status.setText("Preview complete");return;}
        if(prepared!=position&&(position==0||sample.charAt(position-1)=='\n')){
            prepared=position;int end=sample.indexOf('\n',position);
            String next=sample.substring(position,end<0?sample.length():end);
            long wait=mode==0?pace.beforeLine(next):pace.beforeCell(next,mode==1);
            handler.postDelayed(this,PaceControls.scale(wait,speed));return;
        }
        char c=sample.charAt(position);output.append(String.valueOf(c));
        long wait=pace.characterDelay(rhythm.delayAfter(position),mode==1,false)+pace.punctuationPause(c,mode==0);
        if(c=='\n')wait+=pace.checkingPause();
        position++;handler.postDelayed(this,PaceControls.scale(wait,speed));
    }};
    private void stop(){running=false;handler.removeCallbacksAndMessages(null);if(status!=null)status.setText("Preview stopped");}
    @Override protected void onPause(){stop();super.onPause();}
    @Override protected void onResume(){super.onResume();DriftTheme.refresh(this);}
}
