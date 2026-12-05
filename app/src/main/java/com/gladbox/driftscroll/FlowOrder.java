package com.gladbox.driftscroll;
public final class FlowOrder {
    public static int next(int[] modes,boolean[] done,int current,boolean completed){
        for(int offset=1;offset<=modes.length;offset++){
            int i=(current+offset)%modes.length;
            if(!done[i]&&modes[i]!=modes[current])return i;
        }
        if(!completed)return current;
        for(int offset=1;offset<=modes.length;offset++){int i=(current+offset)%modes.length;if(!done[i])return i;}
        return -1;
    }
    public static int next(boolean[] excel,boolean[] done,int current,boolean completed){
        for(int i=0;i<excel.length;i++)if(!done[i]&&excel[i]!=excel[current])return i;
        if(!completed)return current;
        for(int i=0;i<excel.length;i++)if(!done[i])return i;
        return -1;
    }
}
