package org.example.homeplay.cinema.legacy;
import android.app.*;import android.os.*;import android.content.*;import android.graphics.*;import android.graphics.drawable.*;import android.view.*;import android.widget.*;import android.util.*;import android.media.*;import android.net.Uri;import org.json.*;import java.util.*;import java.io.*;import java.net.*;import java.util.concurrent.*;import java.util.regex.*;import javax.crypto.*;import javax.crypto.spec.*;
public class MainActivity extends Activity {
 final Handler handler=new Handler(Looper.getMainLooper()); final ExecutorService io=Executors.newSingleThreadExecutor(),pics=Executors.newFixedThreadPool(2);
 final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(12*1024*1024){protected int sizeOf(String k,Bitmap b){return b.getByteCount();}};
 FrameLayout root; int w,h,tab,index,focus=1,op,gen; boolean busy,ready; SharedPreferences prefs; String base="",query="";
 ArrayList<JSONObject> all=new ArrayList<>(),list=new ArrayList<>(); String[] tabs={"Início","Filmes","Séries","Continuar","Minha lista","Buscar","Atualizar"};
 static final int WHITE=CinemaTheme.WHITE, MUTED=CinemaTheme.MUTED, ACC=CinemaTheme.GOLD, BG=CinemaTheme.BG;
 static final Pattern ep=Pattern.compile("(?i)(.*?)[ ._-]*[ST](\\d{1,2})[ ._-]*EP?(\\d{1,3})(.*)");
 int x(double p){return (int)Math.round(w*p/100);} int y(double p){return (int)Math.round(h*p/100);}
 <T extends View>T add(T v,double left,double top,double width,double height){FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(x(width),y(height));p.leftMargin=x(left);p.topMargin=y(top);root.addView(v,p);return v;}
 TextView text(String s,double l,double t,double width,double ht,double size,int color,boolean bold){TextView v=add(new TextView(this),l,t,width,ht);v.setGravity(Gravity.CENTER_VERTICAL);v.setText(s);v.setTextColor(color);v.setTextSize(0,y(size));v.setTypeface(Typeface.create("sans-serif",bold?1:0));v.setSingleLine();v.setEllipsize(android.text.TextUtils.TruncateAt.END);v.setIncludeFontPadding(false);return v;}
 void pill(TextView v,boolean sel){v.setGravity(Gravity.CENTER);GradientDrawable g=new GradientDrawable();g.setCornerRadius(y(1.2));g.setColor(sel?ACC:0xd9671825);g.setStroke(Math.max(1,y(.15)),sel?0xffffe5ab:0xffa44a50);v.setBackground(g);v.setTextColor(sel?BG:WHITE);}
 void brand(){
  int resource=getResources().getIdentifier("cinema_icon","drawable",getPackageName());
  if(resource!=0){ImageView logo=add(new ImageView(this),5.7,5.3,4.1,7.4);logo.setImageResource(resource);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);}
  text("HomePlay",10.0,5.9,11.8,4.0,2.55,WHITE,true);
  TextView label=text("C I N E M A",10.1,9.55,11.0,2.3,1.24,ACC,true);label.setLetterSpacing(.06f);
 }
 public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("cinema",0);root=new FrameLayout(this);root.setBackgroundColor(BG);setContentView(root);getWindow().getDecorView().setSystemUiVisibility(5894);root.post(()->{w=root.getWidth();h=root.getHeight();refresh();});}
 byte[] request(String url,String bearer,boolean post)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(2200);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);if(bearer!=null)c.setRequestProperty("Authorization","Bearer "+bearer);if(post)c.setRequestMethod("POST");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()>8000000)throw new IOException();out.write(b,0,n);}return out.toByteArray();}finally{c.disconnect();}}
 String session(String host)throws Exception{return new JSONObject(new String(request(host+"/api/session",Key.VALUE,true),"UTF-8")).getString("token");}
 String discover()throws Exception{try(DatagramSocket s=new DatagramSocket()){s.setBroadcast(true);s.setSoTimeout(1200);String nonce=UUID.randomUUID().toString();byte[] msg=("HOMEPLAY_DISCOVER_V1 "+nonce).getBytes("US-ASCII");s.send(new DatagramPacket(msg,msg.length,InetAddress.getByName("255.255.255.255"),8098));DatagramPacket p=new DatagramPacket(new byte[1500],1500);s.receive(p);JSONObject o=new JSONObject(new String(p.getData(),0,p.getLength(),"UTF-8"));String ip=p.getAddress().getHostAddress();Mac m=Mac.getInstance("HmacSHA256");m.init(new SecretKeySpec(Key.VALUE.getBytes("US-ASCII"),"HmacSHA256"));StringBuilder sig=new StringBuilder();for(byte b:m.doFinal((nonce+"|"+ip+"|8097").getBytes("UTF-8")))sig.append(String.format(Locale.ROOT,"%02x",b&255));if(!sig.toString().equals(o.getString("signature")))throw new IOException();return "http://"+ip+":8097";}}
 void refresh(){if(busy)return;busy=true;root.removeAllViews();text("HomePlay    /    Atualizando biblioteca…",6,40,87,12,4,WHITE,true);io.execute(()->{try{String host;try{host=discover();}catch(Exception e){host=prefs.getString("host","http://192.0.2.10:8097");}String url=host;JSONArray arr=new JSONArray(new String(request(url+"/api/library",session(url),false),"UTF-8"));ArrayList<JSONObject> data=new ArrayList<>();for(int i=0;i<arr.length();i++)data.add(arr.getJSONObject(i));handler.post(()->{base=url;prefs.edit().putString("host",url).apply();all=data;busy=false;tab=index=0;focus=1;show();});}catch(Exception e){handler.post(()->{busy=false;root.removeAllViews();text("Notebook indisponível   •   OK para tentar novamente",6,42,88,10,3.4,WHITE,true);tab=6;focus=0;});}});}
 String id(JSONObject a){return a.optString("id");}int pos(JSONObject a){return prefs.getInt(id(a),0);}boolean fav(JSONObject a){return prefs.getBoolean("f"+id(a),false);}
 boolean series(JSONObject a){return ep.matcher(a.optString("name")).matches()||a.optString("relativePath").matches("(?i).*s[ée]ries/.*");}
 String title(JSONObject a){String n=a.optString("name").replace('_',' ');Matcher m=ep.matcher(n);if(m.matches())return m.group(1).replace("SHRLCK","Sherlock")+"  ·  T"+m.group(2)+" E"+m.group(3)+m.group(4);return n;}
 void picture(JSONObject a,double l,double t,double width,double height){ImageView v=add(new ImageView(this),l,t,width,height);v.setScaleType(ImageView.ScaleType.CENTER_CROP);v.setBackgroundColor(0xff151c26);String k=a.optString("thumbnailUrl");if(k.isEmpty())return;Bitmap b=cache.get(k);if(b!=null){v.setImageBitmap(b);return;}pics.execute(()->{if(isDestroyed())return;try{byte[] data=request(base+k,null,false);Bitmap bmp=BitmapFactory.decodeByteArray(data,0,data.length);if(bmp!=null){cache.put(k,bmp);handler.post(()->{if(v.isAttachedToWindow()){v.setAlpha(0f);v.setImageBitmap(bmp);v.animate().alpha(1).setDuration(180);}});}}catch(Exception ignored){}});}
 void shade(GradientDrawable.Orientation o,int... colors){add(new View(this),0,0,100,100).setBackground(new GradientDrawable(o,colors));}
 void show(){root.removeAllViews();list.clear();for(JSONObject a:all)if(tab==0||tab==1&&!series(a)||tab==2&&series(a)||tab==3&&pos(a)>0||tab==4&&fav(a)||tab==5&&title(a).toLowerCase().contains(query.toLowerCase()))list.add(a);
 if(tab==0||tab==3)Collections.sort(list,(a,b)->Long.compare(prefs.getLong("t"+id(b),b.optLong("modified")),prefs.getLong("t"+id(a),a.optLong("modified"))));
 index=Math.max(0,Math.min(index,list.size()-1));if(list.isEmpty())focus=0;
 if(!list.isEmpty()){picture(list.get(index),30,0,70,72);shade(GradientDrawable.Orientation.LEFT_RIGHT,BG,0xe6080e1b,0x11080e1b);shade(GradientDrawable.Orientation.BOTTOM_TOP,BG,BG,0x00080e1b,0x99080e1b);}
 add(new View(this),0,0,100,14).setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xee080e1b,0x99080e1b,0x00080e1b}));
 brand();double left=22;int[] widths={8,9,9,11,12,9,10};for(int i=0;i<tabs.length;i++){TextView v=text(tabs[i],left,6,widths[i],6,2.34,tab==i?WHITE:MUTED,tab==i);v.setGravity(17);if(i==tab){if(focus==0)pill(v,true);else add(new View(this),left+2,12,widths[i]-4,.28).setBackgroundColor(ACC);}left+=widths[i]+.65;}
 if(tab==6){text("OK para atualizar a biblioteca",6,39,85,12,4,WHITE,true);return;}if(list.isEmpty()){text(all.isEmpty()?"Copie seus vídeos para Vídeos / HomePlay":"Nenhum título aqui ainda",6,39,85,12,4,WHITE,true);return;}
 JSONObject a=list.get(index);String name=title(a);text((series(a)?"S É R I E":"F I L M E")+"    /    "+(pos(a)>0?"Retomar em "+clock(pos(a)):"Na sua biblioteca"),6,18,70,5,2.5,ACC,true);
 TextView title=text(name,6,23,59,18,6.6,WHITE,true);title.setSingleLine(false);title.setMaxLines(2);title.setTextSize(0,y(name.length()>46?4.5:6.4));
 pill(text(pos(a)>0?"▶   Continuar":"▶   Assistir",6,44,15,7,2.8,WHITE,true),focus==1);pill(text(fav(a)?"✓   Na lista":"+   Minha lista",22,44,16,7,2.7,WHITE,true),focus==2);
 text(tab==0?"Recentes":tab==5?"Busca: "+query:tabs[tab],6,56,69,6,3.1,WHITE,true);text((index+1)+"  /  "+list.size(),83,56,11,6,2.5,MUTED,false).setGravity(21);
 int start=index/4*4;for(int i=start;i<Math.min(start+4,list.size());i++){double l=6+22.3*(i-start);JSONObject m=list.get(i);boolean active=i==index&&focus==3;if(active)add(new View(this),l-.24,63.6,21.48,21.8).setBackgroundColor(ACC);picture(m,l,64,21,21);int duration=prefs.getInt("d"+id(m),0);if(duration>0&&pos(m)>0)add(new View(this),l,84.35,21*Math.min(1.,(double)pos(m)/duration),.65).setBackgroundColor(ACC);text(title(m),l,86,21,6,2.48,active?WHITE:MUTED,true);}}
 void search(){EditText input=new EditText(this);input.setSingleLine();input.setText(query);new AlertDialog.Builder(this).setTitle("Buscar na biblioteca").setView(input).setPositiveButton("Buscar",(d,k)->{query=input.getText().toString().trim();index=0;focus=3;show();}).setNegativeButton("Voltar",null).show();}
 ResizeVideoView video;JSONObject current;TextView caption,info,seekFeedback;LinearLayout bar;ProgressBar progress;MediaPlayer player;ArrayList<String[]> cues=new ArrayList<>();int cc=-1;final PlayerControls playerControls=new PlayerControls();final SeekAccumulator seekAccumulator=new SeekAccumulator();
 final class ResizeVideoView extends VideoView {
  int videoWidth,videoHeight,mode;
  ResizeVideoView(Context c){super(c);}
  void setVideoDimensions(int width,int height){videoWidth=width;videoHeight=height;requestLayout();}
  void setDisplayMode(int value){mode=value;requestLayout();}
  @Override protected void onMeasure(int widthSpec,int heightSpec){
   int width=View.MeasureSpec.getSize(widthSpec),height=View.MeasureSpec.getSize(heightSpec);
   int[] size=VideoSizing.size(width,height,videoWidth,videoHeight,mode);
   setMeasuredDimension(size[0],size[1]);
  }
 }
 String clock(int ms){return String.format(Locale.ROOT,"%02d:%02d:%02d",ms/3600000,ms/60000%60,ms/1000%60);}
 int ms(String s){String[] p=s.replace(',','.').split("[:.]");int j=p.length-1;return Integer.parseInt(p[j])+1000*Integer.parseInt(p[j-1])+60000*Integer.parseInt(p[j-2])+(j==3?3600000*Integer.parseInt(p[0]):0);}
 void subs(){JSONArray tracks=current.optJSONArray("subtitles");int n=tracks==null?0:tracks.length();if(n==0){notice("Sem legenda externa. Use um .srt ou .vtt com o nome do vídeo.");return;}cc=cc+1>=n?-1:cc+1;cues.clear();caption.setText("");int g=++gen;if(cc<0){notice("Legendas desligadas");return;}JSONObject track=tracks.optJSONObject(cc);String host=base;io.execute(()->{try{String s=new String(request(host+track.optString("url"),session(host),false),"UTF-8").replace("\r","");ArrayList<String[]> rows=new ArrayList<>();for(String block:s.split("\\n\\s*\\n")){String[] lines=block.split("\n");for(int i=0;i<lines.length-1;i++)if(lines[i].contains("-->")){String[] pair=lines[i].trim().split("\\s*-->\\s*");try{int from=ms(pair[0]),to=ms(pair[1].split("\\s")[0]);rows.add(new String[]{""+from,""+to,String.join("\n",Arrays.copyOfRange(lines,i+1,lines.length)).replaceAll("<[^>]*>","")});}catch(Exception ignored){}break;}}handler.post(()->{if(g==gen){cues=rows;notice(rows.isEmpty()?"Legenda inválida":"Legendas: "+track.optString("label"));}});}catch(Exception e){handler.post(()->{if(g==gen)notice("Não foi possível abrir a legenda");});}});}
 void notice(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void audioMenu(){
  if(player==null)return;MediaPlayer.TrackInfo[] tracks=player.getTrackInfo();ArrayList<Integer> ids=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
  for(int i=0;i<tracks.length;i++)if(tracks[i].getTrackType()==MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO){ids.add(i);String lang=tracks[i].getLanguage();names.add("Faixa "+ids.size()+" · "+(lang==null||lang.isEmpty()?"idioma não informado":lang));}
  if(ids.isEmpty()){notice("Nenhuma faixa de áudio disponível");return;}
  int selected=ids.indexOf(player.getSelectedTrack(MediaPlayer.TrackInfo.MEDIA_TRACK_TYPE_AUDIO));
  new AlertDialog.Builder(this).setTitle("Áudio").setSingleChoiceItems(names.toArray(new String[0]),selected,(dialog,which)->{if(player!=null){player.selectTrack(ids.get(which));notice("Áudio: "+names.get(which));}dialog.dismiss();}).setNegativeButton("Voltar",null).show();
 }
 void subtitleMenu(){
  JSONArray tracks=current.optJSONArray("subtitles");int count=tracks==null?0:tracks.length();String[] names=new String[count+1];names[0]="Desligada";
  for(int i=0;i<count;i++){JSONObject track=tracks.optJSONObject(i);names[i+1]=track==null?"Legenda "+(i+1):track.optString("label","Legenda "+(i+1));}
  new AlertDialog.Builder(this).setTitle(count==0?"Legendas · nenhuma externa disponível":"Legendas").setSingleChoiceItems(names,cc+1,(dialog,which)->{
   if(which==0){if(count>0){cc=count-1;subs();}else{cc=-1;cues.clear();caption.setText("");}}
   else{cc=which-2;subs();}dialog.dismiss();
  }).setNegativeButton("Voltar",null).show();
 }
 void formatMenu(){String[] names={"Ajustar · sem cortes","Preencher · pode cortar","Esticar · pode distorcer"};int currentMode=prefs.getInt("display_mode",0);
  new AlertDialog.Builder(this).setTitle("Formato da imagem").setSingleChoiceItems(names,currentMode,(dialog,which)->{prefs.edit().putInt("display_mode",which).apply();if(video!=null)video.setDisplayMode(which);dialog.dismiss();}).setNegativeButton("Voltar",null).show();}
 void settingsMenu(){new AlertDialog.Builder(this).setTitle("Configurações").setItems(new String[]{"Áudio","Legendas","Formato da imagem"},(dialog,which)->{if(which==0)audioMenu();else if(which==1)subtitleMenu();else formatMenu();}).setNegativeButton("Voltar",null).show();}
 void controls(){
  bar.removeAllViews();String[] opts={"⚙  Configurações","↺  Começar do início"};
  for(int i=0;i<opts.length;i++){TextView v=new TextView(this);v.setText(opts[i]);v.setTextSize(0,y(2.5));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1);p.setMargins(x(.4),0,x(.4),0);bar.addView(v,p);pill(v,i==playerControls.selected);}
  int visibility=playerControls.visible?View.VISIBLE:View.INVISIBLE;bar.setVisibility(visibility);info.setVisibility(visibility);progress.setVisibility(visibility);
 }
 int ticks;Runnable tick=new Runnable(){public void run(){if(video==null||!ready)return;int now=video.getCurrentPosition();if(++ticks%40==0)save();boolean visible=playerControls.visible;
  int visibility=visible?View.VISIBLE:View.INVISIBLE;bar.setVisibility(visibility);info.setVisibility(visibility);progress.setVisibility(visibility);
  if(visible){int duration=Math.max(0,video.getDuration());info.setText(clock(now)+"  /  "+clock(duration));progress.setMax(Math.max(1,duration));progress.setProgress(Math.max(0,now));}
  String line="";for(String[] r:cues){if(Integer.parseInt(r[0])>now)break;if(Integer.parseInt(r[1])>now){line=r[2];break;}}if(!line.contentEquals(caption.getText()))caption.setText(line);caption.setTranslationY(visible?-y(17):0);handler.postDelayed(this,240);}};
 void save(){if(!ready||video==null)return;int p=video.getCurrentPosition();if(p>0)prefs.edit().putInt(id(current),p).putInt("d"+id(current),video.getDuration()).putLong("t"+id(current),System.currentTimeMillis()/1000).apply();}
 void leave(boolean done){if(video==null)return;if(done)prefs.edit().remove(id(current)).remove("t"+id(current)).apply();else save();ready=false;handler.removeCallbacks(tick);gen++;video.stopPlayback();video=null;player=null;getWindow().clearFlags(128);show();}
 void play(){
  if(list.isEmpty())return;current=list.get(index);cc=-1;cues.clear();seekAccumulator.reset();playerControls.visible=false;playerControls.selected=0;ready=false;root.removeAllViews();getWindow().addFlags(128);
  video=new ResizeVideoView(this);video.setDisplayMode(prefs.getInt("display_mode",0));root.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
  caption=text("",7,75,86,17,3.85,WHITE,true);caption.setSingleLine(false);caption.setMaxLines(3);caption.setGravity(17);caption.setShadowLayer(8,2,3,Color.BLACK);
  seekFeedback=text("",35,42,30,8,3.0,WHITE,true);seekFeedback.setGravity(Gravity.CENTER);seekFeedback.setVisibility(View.INVISIBLE);
  info=text("",7,76,86,5,2.5,WHITE,true);info.setBackgroundColor(0xdd090c13);
  progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);add(progress,7,82,86,1.4);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(ACC));
  bar=add(new LinearLayout(this),26,85,48,8);controls();ResizeVideoView target=video;
  video.setOnPreparedListener(m->{if(target!=video)return;player=m;ready=true;video.setVideoDimensions(m.getVideoWidth(),m.getVideoHeight());m.setOnVideoSizeChangedListener((mp,vw,vh)->{if(target==video)target.setVideoDimensions(vw,vh);});if(pos(current)>0)m.seekTo(pos(current),MediaPlayer.SEEK_CLOSEST);video.start();controls();tick.run();});
  video.setOnErrorListener((m,a,b)->{if(target==video){leave(false);notice("Falha na reprodução. Confira a conexão ou use MP4 H.264/AAC.");}return true;});video.setOnCompletionListener(m->{if(target==video)leave(true);});video.setVideoURI(Uri.parse(base+current.optString("url")));
 }
 void toggle(){if(video.isPlaying())video.pause();else video.start();}
 void seekBy(int delta){
  int target=seekAccumulator.next(video.getCurrentPosition(),delta,video.getDuration(),SystemClock.uptimeMillis());player.seekTo(target,MediaPlayer.SEEK_CLOSEST);
  seekFeedback.setText((delta>0?"Avançar ":"Voltar ")+(Math.abs(delta)/1000)+" s   ·   "+clock(target));seekFeedback.setVisibility(View.VISIBLE);seekFeedback.removeCallbacks(hideSeek);seekFeedback.postDelayed(hideSeek,1200);
 }
 final Runnable hideSeek=()->{if(seekFeedback!=null)seekFeedback.setVisibility(View.INVISIBLE);};
 public boolean onKeyDown(int k,KeyEvent e){
 if(video!=null){
  if(!ready){if(k==KeyEvent.KEYCODE_BACK){leave(false);return true;}return true;}
  if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE||k==KeyEvent.KEYCODE_MEDIA_PLAY||k==KeyEvent.KEYCODE_MEDIA_PAUSE){if(e.getRepeatCount()==0){if(k==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)toggle();else if(k==KeyEvent.KEYCODE_MEDIA_PLAY)video.start();else video.pause();}return true;}
  boolean ok=k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER;
  if(e.getRepeatCount()>0&&(ok||k==KeyEvent.KEYCODE_DPAD_DOWN||k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_BACK))return true;
  int key=ok?PlayerControls.OK:k==KeyEvent.KEYCODE_DPAD_DOWN?PlayerControls.DOWN:k==KeyEvent.KEYCODE_DPAD_UP?PlayerControls.UP:k==KeyEvent.KEYCODE_DPAD_LEFT?PlayerControls.LEFT:k==KeyEvent.KEYCODE_DPAD_RIGHT?PlayerControls.RIGHT:k==KeyEvent.KEYCODE_BACK?PlayerControls.BACK:0;
  if(key==0)return super.onKeyDown(k,e);int action=playerControls.key(key,e.getEventTime()-e.getDownTime());
  if(action==PlayerControls.TOGGLE)toggle();else if(action==PlayerControls.SETTINGS)settingsMenu();else if(action==PlayerControls.RESTART){seekAccumulator.reset();video.seekTo(0);video.start();}else if(action==PlayerControls.LEAVE){leave(false);return true;}else if(Math.abs(action)>=10000)seekBy(action);
  controls();return true;
 }
 if(k==4){if(tab!=0&&!busy){tab=index=0;focus=1;show();}else finish();return true;}if(busy)return true;if(base.isEmpty()){if(k==23||k==66)refresh();return true;}boolean ok=k==23||k==66;int d=k==21?-1:k==22?1:0;if(ok&&e.getRepeatCount()>0)return true;
 if(focus==0){if(d!=0){tab=(tab+7+d)%7;index=0;}else if(ok&&tab==6){refresh();return true;}else if(ok&&tab==5){search();return true;}else if((ok||k==20)&&!list.isEmpty())focus=1;}
 else if(k==19)focus=focus==3?1:0;else if(k==20)focus=3;else if(d!=0){if(focus==3)index=Math.max(0,Math.min(index+d,list.size()-1));else focus=d>0?2:1;}else if(ok){if(focus==2){JSONObject a=list.get(index);prefs.edit().putBoolean("f"+id(a),!fav(a)).apply();}else{play();return true;}}else return super.onKeyDown(k,e);show();return true;}
 protected void onResume(){super.onResume();if(w>0&&!busy&&video==null)refresh();}
 protected void onPause(){if(video!=null)leave(false);super.onPause();}
 protected void onDestroy(){handler.removeCallbacksAndMessages(null);io.shutdownNow();pics.shutdownNow();super.onDestroy();}
}
