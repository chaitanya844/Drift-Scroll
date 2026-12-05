package com.gladbox.driftscroll;
import java.util.Random;
/** Active-work clocks: callers exclude manual pause, breaks, and destination prompts. */
public final class FlowClock {
    private final Random random;
    public long switchLeft,breakLeft,reviewLeft;
    private final int switchMin,switchMax,workMin,workMax,restMin,restMax;
    public FlowClock(int sm,int sx,int wm,int wx,int rm,int rx,Random random){
        if(sm<1||sx<sm||wm<1||wx<wm||rm<1||rx<rm||Math.max(sx,Math.max(wx,rx))>1440)throw new IllegalArgumentException("Use ordered minute ranges between 1 and 1440.");
        switchMin=sm;switchMax=sx;workMin=wm;workMax=wx;restMin=rm;restMax=rx;this.random=random;
        switched();rested();reviewed();
    }
    private long range(int min,int max){return min*60000L+(long)(random.nextDouble()*((max-min)*60000L+1));}
    public void advance(long ms){if(ms<0)throw new IllegalArgumentException();switchLeft=Math.max(0,switchLeft-ms);breakLeft=Math.max(0,breakLeft-ms);reviewLeft=Math.max(0,reviewLeft-ms);}
    public void switched(){switchLeft=range(switchMin,switchMax);}
    public void rested(){breakLeft=range(workMin,workMax);}
    public void reviewed(){reviewLeft=180000+random.nextInt(240001);}
    public long restLength(){return range(restMin,restMax);}
    public static boolean reviewAllowed(boolean excel,int row,int lines){return excel?row>=100:lines>=12;}
}
