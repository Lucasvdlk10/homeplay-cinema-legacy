package org.example.homeplay.cinema.legacy;
final class SeekAccumulator {
 private int pending;private long last=-1;
 int next(int current,int delta,int duration,long now){
  long base=last>=0&&now>=last&&now-last<1500?pending:current;
  long end=duration>0?Math.max(0,duration-500):Integer.MAX_VALUE;
  pending=(int)Math.max(0,Math.min(base+delta,end));last=now;return pending;
 }
 void reset(){last=-1;}
}
