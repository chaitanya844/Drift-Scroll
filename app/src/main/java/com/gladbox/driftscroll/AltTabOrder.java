package com.gladbox.driftscroll;
/** Windows most-recently-used order: code, Excel, Word, spacedesk. */
public final class AltTabOrder {
 private final int[] order={0,1,2,3};
 public AltTabOrder(int initial){selected(initial);}
 public int tabs(int target){if(target<0||target>2)throw new IllegalArgumentException("Invalid destination");for(int i=0;i<order.length;i++)if(order[i]==target)return i;throw new IllegalStateException();}
 public void selected(int target){int index=tabs(target);for(int i=index;i>0;i--)order[i]=order[i-1];order[0]=target;}
}
