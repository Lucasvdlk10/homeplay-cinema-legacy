package org.example.homeplay.cinema.legacy;
final class VideoSizing {
 static int[] size(int width,int height,int videoWidth,int videoHeight,int mode){
  if(mode==2||videoWidth<=0||videoHeight<=0||width<=0||height<=0)return new int[]{width,height};
  double sx=(double)width/videoWidth,sy=(double)height/videoHeight;
  double scale=mode==1?Math.max(sx,sy):Math.min(sx,sy);
  return new int[]{(int)Math.round(videoWidth*scale),(int)Math.round(videoHeight*scale)};
 }
}
