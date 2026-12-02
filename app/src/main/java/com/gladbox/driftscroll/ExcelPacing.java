package com.gladbox.driftscroll;
import java.util.Random;
public final class ExcelPacing {
    private final Random random;
    private final int navigation, cellSeconds, rowSeconds;
    private final boolean breaks;
    private int cellsUntilBreak;
    public ExcelPacing(int navigation,int cellSeconds,int rowSeconds,boolean breaks,Random random){
        if(navigation<50 || cellSeconds<0 || rowSeconds<0)throw new IllegalArgumentException("Navigation must be at least 50 ms; pauses must be nonnegative.");
        this.navigation=navigation;this.cellSeconds=cellSeconds;this.rowSeconds=rowSeconds;this.breaks=breaks;this.random=random;
        cellsUntilBreak=5+random.nextInt(5);
    }
    public long arrowDelay(){return Math.max(50,Math.round(navigation*(5.0/9+random.nextDouble()*8.0/9)));}
    public long beforeCell(boolean newRow){
        long delay=Math.round(cellSeconds*1000L*(0.5+random.nextDouble()));
        if(newRow)delay+=Math.round(rowSeconds*1000L*(2.0/3+random.nextDouble()));
        if(breaks && --cellsUntilBreak==0){delay+=3000+random.nextInt(4001);cellsUntilBreak=5+random.nextInt(5);}
        return Math.max(20,delay);
    }
}
