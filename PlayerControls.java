package org.example.homeplay.cinema.legacy;
final class PlayerControls {
 static final int OK=1,DOWN=2,UP=3,LEFT=4,RIGHT=5,BACK=6;
 static final int TOGGLE=1,SHOW=2,SETTINGS=3,RESTART=4,HIDE=5,LEAVE=6;
 boolean visible; int selected;
 int key(int key,long heldMs){
  if(key==DOWN){visible=true;selected=0;return SHOW;}
  if(key==UP){visible=false;return HIDE;}
  if(key==BACK){if(visible){visible=false;return HIDE;}return LEAVE;}
  if(key==OK)return visible?(selected==0?SETTINGS:RESTART):TOGGLE;
  if(key==LEFT||key==RIGHT){
   if(visible){selected=key==LEFT?0:1;return SHOW;}
   int step=heldMs>=6000?60000:heldMs>=3000?40000:heldMs>=1200?20000:10000;
   return key==LEFT?-step:step;
  }
  return 0;
 }
}
