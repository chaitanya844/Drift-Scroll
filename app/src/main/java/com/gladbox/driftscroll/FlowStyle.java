package com.gladbox.driftscroll;
import java.util.Random;
/** Heuristic work-section pacing; never claims to parse or understand code. */
public final class FlowStyle {
    public static final String[] MOODS={"Focused","Relaxed","Careful"};
    private final Random random;
    private final int mood;
    private double section=1;
    private int untilThink,lastDistance=-1;
    public FlowStyle(int mood,Random random){this.mood=Math.max(0,Math.min(2,mood));this.random=random;untilThink=5+random.nextInt(7);}
    public long pace(long delay){double factor=mood==0?.9:mood==2?1.25:1;return Math.max(20,Math.round(delay*factor*section));}
    public long boundary(boolean sectionEnd){
        if(sectionEnd)section=section*.75+(.92+random.nextDouble()*.16)*.25;
        if(--untilThink>0)return 0;
        untilThink=(mood==0?8:5)+random.nextInt(8);
        return (mood==2?1800:900)+random.nextInt(2001);
    }
    public long reorient(String upcoming){
        int symbols=0;for(char c:upcoming.toCharArray())if("(){}[]=+-*/".indexOf(c)>=0)symbols++;
        return pace(700+Math.min(150,upcoming.length())*15L+Math.min(15,symbols)*60L);
    }
    public int reviewDistance(){
        int n;do{n=2+random.nextInt(6);}while(n==lastDistance);lastDistance=n;return n;
    }
    public long reviewInterval(){return (mood==2?150000:180000)+random.nextInt(300001);}
    public static boolean switchAllowed(boolean sectionEnd,long graceUsed,long graceLimit){return sectionEnd||graceUsed>=graceLimit;}
    public static boolean codeBoundary(String code,int position){
        if(position<=0||position>=code.length())return true;
        int previousEnd=position-1;
        if(code.charAt(previousEnd)!='\n')return false;
        int previousStart=code.lastIndexOf('\n',previousEnd-1)+1;
        int nextEnd=code.indexOf('\n',position);if(nextEnd<0)nextEnd=code.length();
        String previous=code.substring(previousStart,previousEnd),next=code.substring(position,nextEnd);
        return previous.trim().isEmpty()||next.trim().isEmpty()||previous.trim().startsWith("}")||indent(next)<indent(previous);
    }
    private static int indent(String text){int n=0;while(n<text.length()&&(text.charAt(n)==' '||text.charAt(n)=='\t'))n++;return n;}
}
