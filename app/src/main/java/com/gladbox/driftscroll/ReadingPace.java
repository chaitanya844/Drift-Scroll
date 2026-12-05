package com.gladbox.driftscroll;
import java.util.Random;
/** Timing only. Never changes values, caret positions, or key sequences. */
public final class ReadingPace {
    private final Random random;
    private long characters;
    private String previousLine="",previousCellShape="";
    private int familiarLines,familiarCells,warmupLeft;
    private int boundariesUntilCheck;
    public ReadingPace(Random random){this.random=random;boundariesUntilCheck=4+random.nextInt(5);}
    public long beforeLine(String line){
        String text=line.trim();
        if(text.isEmpty())return 100+random.nextInt(201);
        int symbols=0;for(char c:text.toCharArray())if("()[]{}=+-*/<>:".indexOf(c)>=0)symbols++;
        long delay=300+Math.min(180,text.length())*12L+Math.min(20,symbols)*55L;
        if(text.startsWith("def ")||text.startsWith("class ")||text.startsWith("public ")||text.startsWith("function "))delay+=650;
        String shape=text.replaceAll("[0-9]+","#");
        familiarLines=shape.equals(previousLine)?Math.min(5,familiarLines+1):0;
        delay=Math.round(delay*(1-.07*familiarLines));
        previousLine=shape;
        return Math.round(delay*(.85+random.nextDouble()*.30));
    }
    public long beforeCell(String value,boolean numeric){
        long base=numeric?120+Math.min(30,value.length())*18L:250+Math.min(200,value.length())*15L;
        String shape=(numeric?"N:":"T:")+value.replaceAll("[0-9]+","#");
        familiarCells=shape.equals(previousCellShape)?Math.min(5,familiarCells+1):0;
        previousCellShape=shape;
        return Math.round(base*(1-.06*familiarCells)*(.85+random.nextDouble()*.3));
    }
    public long characterDelay(long base,boolean numeric,boolean breakSoon){
        double warmup=characters<80?.25*(80-characters)/80.0:0;
        double gradual=Math.min(.18,Math.max(0,characters-3000)/40000.0);
        if(warmupLeft>0){warmup=Math.max(warmup,.30*warmupLeft/60.0);warmupLeft--;}
        characters++;
        return Math.max(20,Math.round(base*(1+warmup+gradual)*(numeric?.9:1)*(breakSoon?1.12:1)));
    }
    public void afterBreak(){warmupLeft=60;}
    public long punctuationPause(char c,boolean code){
        if(code && "()[]{}".indexOf(c)>=0)return 60+random.nextInt(121);
        if(!code && ",;:".indexOf(c)>=0)return 90+random.nextInt(171);
        if(!code && ".!?".indexOf(c)>=0)return 180+random.nextInt(271);
        return 0;
    }
    public long checkingPause(){
        if(--boundariesUntilCheck>0)return 0;
        boundariesUntilCheck=4+random.nextInt(5);return 700+random.nextInt(1601);
    }
    public long beforeSwitch(){return 900+random.nextInt(1601);}
    public long afterSwitch(){return 1800+random.nextInt(2401);}
    public long reviewStep(){return 350+random.nextInt(551);}
    public long reviewPause(){return 1800+random.nextInt(2701);}
    public int reviewDistance(){return 2+random.nextInt(6);}
}
