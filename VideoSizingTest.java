package org.example.homeplay.cinema.legacy;
public class VideoSizingTest {
 static void eq(int[] v,int a,int b,String label){if(v[0]!=a||v[1]!=b)throw new AssertionError(label+" " +v[0]+"x"+v[1]);}
 public static void main(String[] args){
  eq(VideoSizing.size(1920,1080,640,480,0),1440,1080,"ajustar preserva 4:3");
  eq(VideoSizing.size(1920,1080,640,480,1),1920,1440,"preencher corta 4:3");
  eq(VideoSizing.size(1920,1080,640,480,2),1920,1080,"esticar preenche");
  eq(VideoSizing.size(1920,1080,0,0,0),1920,1080,"sem metadados nao divide por zero");
  System.out.println("VideoSizingTest OK");
 }
}
