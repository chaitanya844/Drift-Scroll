package com.gladbox.driftscroll;

/** One arrow per step; coordinates advance only after accepted delivery. */
public final class ExcelNavigation {
    private int row=1, column=1;
    public enum Move { NONE, UP, DOWN, LEFT, RIGHT }
    public Move commitMove() { return column == 16384 ? Move.LEFT : Move.RIGHT; }
    public Move toward(String address) {
        if(address==null || !address.matches("[A-Z]{1,3}[1-9][0-9]{0,6}"))
            throw new IllegalArgumentException("Invalid Excel cell address");
        int i=0, targetColumn=0;
        while(i<address.length() && Character.isLetter(address.charAt(i)))
            targetColumn=targetColumn*26+address.charAt(i++)-'A'+1;
        int targetRow=Integer.parseInt(address.substring(i));
        if(targetColumn>16384 || targetRow>1048576) throw new IllegalArgumentException("Cell outside Excel worksheet");
        if(row<targetRow)return Move.DOWN;
        if(row>targetRow)return Move.UP;
        if(column<targetColumn)return Move.RIGHT;
        if(column>targetColumn)return Move.LEFT;
        return Move.NONE;
    }
    public void accepted(Move move) {
        switch(move) {
            case UP -> row--;
            case DOWN -> row++;
            case LEFT -> column--;
            case RIGHT -> column++;
            default -> { }
        }
    }
}
