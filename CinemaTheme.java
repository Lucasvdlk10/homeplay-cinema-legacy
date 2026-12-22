package org.example.homeplay.cinema.legacy;
final class CinemaTheme {
 static final int WHITE=0xfffaf7ef,BG=0xff080e1b,GOLD=0xfff1c269,BURGUNDY=0xff641422,MUTED=0xffb9c3d1,SURFACE=0xff172236;
 static double channel(int v){double x=v/255.0;return x<=0.04045?x/12.92:Math.pow((x+0.055)/1.055,2.4);}
 static double luminance(int c){return 0.2126*channel((c>>16)&255)+0.7152*channel((c>>8)&255)+0.0722*channel(c&255);}
 static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+0.05)/(Math.min(x,y)+0.05);}
}
