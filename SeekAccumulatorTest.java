package org.example.homeplay.cinema.legacy;
public class SeekAccumulatorTest {
 static void eq(int a,int b,String m){if(a!=b)throw new AssertionError(m+" expected="+b+" got="+a);}
 public static void main(String[]args){
  SeekAccumulator a=new SeekAccumulator();
  eq(a.next(20000,10000,100000,1000),30000,"primeiro avanco");
  eq(a.next(20000,10000,100000,1200),40000,"segundo avanco acumula mesmo com posicao atrasada");
  eq(a.next(20000,-10000,100000,1400),30000,"direcao inversa usa destino pendente");
  eq(a.next(90000,10000,100000,4000),99500,"limite superior");
  eq(a.next(5000,-10000,100000,7000),0,"limite inferior");
  eq(a.next(20000,10000,0,10000),30000,"duracao ainda desconhecida");
  System.out.println("SeekAccumulatorTest OK");
 }
}
