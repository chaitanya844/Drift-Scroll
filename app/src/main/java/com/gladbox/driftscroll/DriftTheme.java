package com.gladbox.driftscroll;
import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;

public final class DriftTheme {
    public static boolean dark(Context c){return c.getSharedPreferences("appearance",0).getBoolean("dark",false);}
    public static int background(Context c){return Color.parseColor(dark(c)?"#14221D":"#F5F6F0");}
    public static int ink(Context c){return Color.parseColor(dark(c)?"#E7EFE9":"#1E312A");}
    public static int surface(Context c){return Color.parseColor(dark(c)?"#23392F":"#E6EEE5");}
    public static void header(Activity a,LinearLayout root){
        LinearLayout bar=new LinearLayout(a);bar.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        TextView brand=new TextView(a);brand.setText("DRIFT");brand.setTextSize(12);brand.setLetterSpacing(.15f);
        bar.addView(brand,new LinearLayout.LayoutParams(0,-2,1));
        Button toggle=new Button(a);toggle.setAllCaps(false);toggle.setText(dark(a)?"Light mode":"Dark mode");
        toggle.setContentDescription("Switch light or dark theme");toggle.setTag("theme-toggle");
        bar.addView(toggle);root.addView(bar,0);
        toggle.setOnClickListener(v->{a.getSharedPreferences("appearance",0).edit().putBoolean("dark",!dark(a)).apply();toggle.setText(dark(a)?"Light mode":"Dark mode");apply(a,root);});
        ScheduledStop.controls(a,root);
        root.post(()->apply(a,root));
    }
    public static void refresh(Activity a){
        View content=a.findViewById(android.R.id.content);
        if(content instanceof ViewGroup g && g.getChildCount()>0){
            View root=g.getChildAt(0);
            if(root instanceof ScrollView scroll && scroll.getChildCount()>0)root=scroll.getChildAt(0);
            apply(a,root);
        }
    }
    public static void apply(Context c,View view){
        paint(c,view);view.setBackgroundColor(background(c));
        if(c instanceof Activity a){
            a.getWindow().setStatusBarColor(background(c));a.getWindow().setNavigationBarColor(background(c));
            a.getWindow().getDecorView().setSystemUiVisibility(dark(c)?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }
    private static void paint(Context c,View view){
        if(view instanceof TextView t){
            t.setTextColor(ink(c));t.setHintTextColor(dark(c)?0xffa4b6a9:0xff627369);
            if(!Typeface.MONOSPACE.equals(t.getTypeface()))t.setTypeface(Typeface.create(view instanceof Button?"sans-serif-medium":"sans-serif-light",Typeface.NORMAL));
            if(view instanceof Button b){
                if("scheduled-stop".equals(b.getTag()))b.setText(ScheduledStop.label(c));
                if("theme-toggle".equals(b.getTag()))b.setText(dark(c)?"Light mode":"Dark mode");
                b.setAllCaps(false);
                GradientDrawable bg=new GradientDrawable();bg.setColor("primary".equals(b.getTag())?0xff256b57:surface(c));if("primary".equals(b.getTag()))b.setTextColor(Color.WHITE);bg.setCornerRadius(12*c.getResources().getDisplayMetrics().density);
                b.setBackground(bg);b.setBackgroundTintList(null);
                b.setMinHeight((int)(48*c.getResources().getDisplayMetrics().density));
                if(b.getLayoutParams() instanceof android.view.ViewGroup.MarginLayoutParams p){p.topMargin=6;p.bottomMargin=6;}
            }
            if(view instanceof EditText)t.setBackgroundTintList(ColorStateList.valueOf(dark(c)?0xff8cbca0:0xff256b57));
            if(view instanceof CompoundButton b)b.setButtonTintList(ColorStateList.valueOf(dark(c)?0xff8cbca0:0xff256b57));
        } else if(view.getBackground() instanceof GradientDrawable bg){bg.setColor(surface(c));bg.setStroke(1,dark(c)?0xff395245:0xffdce6db);}
        if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)paint(c,g.getChildAt(i));
    }
}
