package com.gladbox.driftscroll;
public final class SessionCountdown {
    private final boolean limited;
    private long left;
    public SessionCountdown(int minutes){
        if(minutes<0)throw new IllegalArgumentException("Session minutes must be 0 or greater.");
        limited=minutes>0;left=minutes*60000L;
    }
    public void advance(long ms){if(ms<0)throw new IllegalArgumentException();if(limited)left=Math.max(0,left-ms);}
    public boolean expired(){return limited&&left==0;}
    public boolean limited(){return limited;}
    public long remaining(){return left;}
    public static String display(long millis){
        long seconds=Math.max(0,(millis+999)/1000);
        return String.format(java.util.Locale.ROOT,"%02d:%02d:%02d",seconds/3600,(seconds/60)%60,seconds%60);
    }
}
