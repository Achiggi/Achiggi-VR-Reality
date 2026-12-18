package com.achiggi.vrshell;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.hardware.*;
import android.net.Uri;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity implements SensorEventListener {
  SensorManager sensors;
  Sensor rotation;
  Shell shell;
  WebView web;
  FrameLayout root;
  float yaw=0,pitch=0,baseYaw=0,basePitch=0;
  boolean calibrated=false, tracking=false;
  static final int PICK=43;
  @Override public void onCreate(Bundle b){
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    immersive();
    root=new FrameLayout(this);
    web=new WebView(this);
    web.setBackgroundColor(Color.WHITE);
    web.setLayerType(View.LAYER_TYPE_SOFTWARE,null);
    web.getSettings().setJavaScriptEnabled(true);
    web.getSettings().setDomStorageEnabled(true);
    web.getSettings().setAllowFileAccess(false);
    web.getSettings().setAllowContentAccess(false);
    web.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    web.getSettings().setBuiltInZoomControls(false);
    web.setWebViewClient(new WebViewClient(){
      @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req){return !"https".equalsIgnoreCase(req.getUrl().getScheme());}
      @Override public void onPageFinished(WebView v,String url){if(shell!=null){shell.address=url;shell.invalidate();}}
    });
    FrameLayout.LayoutParams wp=new FrameLayout.LayoutParams(720,350);
    root.addView(web,wp);
    shell=new Shell(); root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
    setContentView(root);
    web.loadDataWithBaseURL(null,"<html><body style='font:24px sans-serif;padding:32px;color:#182534'><h2>Achiggi Browser</h2>Adresse oder Suche über die Leiste öffnen.</body></html>","text/html","UTF-8",null);
    sensors=(SensorManager)getSystemService(SENSOR_SERVICE);
    rotation=sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
    if(rotation==null) rotation=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
    if(rotation==null) shell.status="Kein Drehungssensor – Touch nutzen";
  }
  void immersive(){
    getWindow().getDecorView().setSystemUiVisibility(5894|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
  }
  @Override protected void onResume(){super.onResume();immersive();if(rotation!=null)sensors.registerListener(this,rotation,SensorManager.SENSOR_DELAY_GAME);if(web!=null)web.onResume();}
  @Override protected void onPause(){super.onPause();if(sensors!=null)sensors.unregisterListener(this);if(web!=null)web.onPause();}
  @Override public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}
  float wrap(float f){while(f>180)f-=360;while(f<-180)f+=360;return f;}
  @Override public void onSensorChanged(SensorEvent event){
    float[] m=new float[9],r=new float[9],o=new float[3];
    SensorManager.getRotationMatrixFromVector(m,event.values);
    // Landscape coordinates: camera normal is device Z; screen-up is remapped Y.
    boolean reverse=getWindowManager().getDefaultDisplay().getRotation()==Surface.ROTATION_270;
    SensorManager.remapCoordinateSystem(m,reverse?SensorManager.AXIS_MINUS_Y:SensorManager.AXIS_Y,reverse?SensorManager.AXIS_X:SensorManager.AXIS_MINUS_X,r);
    // Forward direction is negative display normal; use its horizontal heading and elevation.
    float yy=(float)Math.toDegrees(Math.atan2(-r[2],-r[5]));
    float pp=(float)Math.toDegrees(Math.asin(Math.max(-1,Math.min(1,-r[8]))));
    if(!calibrated){baseYaw=yy;basePitch=pp;calibrated=true;}
    yaw+=wrap(wrap(yy-baseYaw)-yaw)*.24f;
    pitch+=(pp-basePitch-pitch)*.24f;
    tracking=true;
  }
  @Override public void onAccuracyChanged(Sensor s,int a){}
  void recenter(){calibrated=false;yaw=0;pitch=0;shell.clearGaze();shell.status="Neu zentriert";}
  @Override public boolean onKeyDown(int key,KeyEvent e){
    if(key==KeyEvent.KEYCODE_VOLUME_UP){if(e.getRepeatCount()==0)recenter();return true;}
    if(key==KeyEvent.KEYCODE_VOLUME_DOWN){if(e.getRepeatCount()==0)shell.select();return true;}
    return super.onKeyDown(key,e);
  }
  @Override public void onBackPressed(){if(shell.page!=0){shell.page=0;shell.clearGaze();}else recenter();}
  void urlDialog(){
    EditText input=new EditText(this);input.setSingleLine(true);input.setHint("https://… oder Suchbegriff");
    new AlertDialog.Builder(this).setTitle("Website öffnen").setView(input).setNegativeButton("Abbrechen",null).setPositiveButton("Öffnen",(d,w)->{
      String s=input.getText().toString().trim();if(s.isEmpty())return;
      if(s.startsWith("https://")){}
      else if(s.matches("[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}(/.*)?"))s="https://"+s;
      else s="https://duckduckgo.com/?q="+Uri.encode(s);
      shell.address=s;web.loadUrl(s);shell.page=1;shell.clearGaze();
    }).show();
  }
  void pick(){
    Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);
    try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){shell.status="Keine Dateiauswahl verfügbar";}
  }
  @Override protected void onActivityResult(int request,int result,Intent data){
    super.onActivityResult(request,result,data);
    if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){
      try{
        BitmapFactory.Options op=new BitmapFactory.Options();op.inJustDecodeBounds=true;
        try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){BitmapFactory.decodeStream(in,null,op);}
        op.inSampleSize=Math.max(1,(int)Math.ceil(Math.max(op.outWidth,op.outHeight)/1800.0));op.inJustDecodeBounds=false;
        Bitmap next;try(java.io.InputStream in=getContentResolver().openInputStream(data.getData())){next=BitmapFactory.decodeStream(in,null,op);}
        if(next==null)throw new IllegalArgumentException("Invalid image");
        if(shell.photo!=null)shell.photo.recycle();shell.photo=next;shell.page=2;shell.status="Bild geladen";
      }catch(Exception e){shell.status="Bild konnte nicht geöffnet werden";}
    }
  }
  class Hit {
    RectF r;String id;Runnable action;
    Hit(RectF r,String id,Runnable action){this.r=r;this.id=id;this.action=action;}
  }
  class Shell extends View {
    final Paint p=new Paint(3);
    final ArrayList<Hit> hits=new ArrayList<>();
    final Bitmap browserTexture=Bitmap.createBitmap(720,350,Bitmap.Config.ARGB_8888);
    final Canvas browserCanvas=new Canvas(browserTexture);
    int page=0, dwell=1000;
    float sensitivity=10, separation=5;
    float shiftX=0,shiftY=0;
    long start=0,lastWeb=0;
    String active="",blocked="",address="Adresse oder Suche",status="Kopf bewegen · auf ein Symbol schauen";
    Hit current;
    Bitmap photo;
    boolean gaze=true;
    Shell(){super(MainActivity.this);setFocusable(true);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
    int color(String s){return Color.parseColor(s);}
    void fill(Canvas c,RectF r,float rad,String col){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(color(col));c.drawRoundRect(r,rad,rad,p);}
    void outline(Canvas c,RectF r,float rad,String col,float width){p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(width);p.setColor(color(col));c.drawRoundRect(r,rad,rad,p);p.setStyle(Paint.Style.FILL);}
    void txt(Canvas c,String s,float x,float y,float size,String col,boolean bold){
      p.setShader(null);p.setColor(color(col));p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);c.drawText(s,x,y,p);
    }
    void center(Canvas c,String s,float x,float y,float size,String col,boolean bold){
      p.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));p.setTextSize(size);txt(c,s,x-p.measureText(s)/2,y,size,col,bold);
    }
    void clearGaze(){active="";blocked="";current=null;start=0;}
    void go(int pg){page=pg;clearGaze();}
    void button(Canvas c,boolean register,String id,float x,float y,float w,float h,String label,Runnable action){
      RectF r=new RectF(x,y,x+w,y+h);
      boolean selected=id.equals(active);
      fill(c,r,16,selected?"#37675F":"#253345");
      outline(c,r,16,selected?"#A5F5D6":"#405065",selected?3:1.2f);
      center(c,label,x+w/2,y+h/2+8,23,"#F1F6FA",true);
      if(register)hits.add(new Hit(r,id,action));
    }
    void tile(Canvas c,boolean register,String id,float x,float y,String glyph,String label,String sub,Runnable a){
      RectF r=new RectF(x,y,x+220,y+142);
      boolean selected=id.equals(active);
      fill(c,r,20,selected?"#325E59":"#263448");
      outline(c,r,20,selected?"#A5F5D6":"#42526A",selected?3:1.3f);
      fill(c,new RectF(x+18,y+16,x+73,y+71),15,"#3B5263");
      center(c,glyph,x+45,y+53,30,"#BAF8E1",true);
      txt(c,label,x+18,y+101,26,"#F0F6FA",true);
      txt(c,sub,x+18,y+125,15,"#B9C9D8",false);
      if(register)hits.add(new Hit(r,id,a));
    }
    void line(Canvas c,float x,float y,float xx,float yy,String col,float width){p.setColor(color(col));p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);}
    void environment(Canvas c,float offset){
      p.setShader(new LinearGradient(0,0,0,620,new int[]{color("#080E1D"),color("#192C43"),color("#4A626A")},null,Shader.TileMode.CLAMP));c.drawRect(0,0,1000,620,p);p.setShader(null);
      p.setColor(color("#B6E9DA"));c.drawCircle(800+offset*.12f,100,35,p);
      Path a=new Path();a.moveTo(-100,430);a.lineTo(140+offset*.2f,220);a.lineTo(340+offset*.2f,390);a.lineTo(575+offset*.2f,190);a.lineTo(855+offset*.2f,420);a.lineTo(1100,300);a.lineTo(1100,620);a.lineTo(-100,620);a.close();p.setColor(color("#1B3546"));c.drawPath(a,p);
      Path q=new Path();q.moveTo(-100,475);q.lineTo(250+offset*.35f,365);q.lineTo(445+offset*.35f,490);q.lineTo(715+offset*.35f,340);q.lineTo(1100,470);q.lineTo(1100,620);q.lineTo(-100,620);q.close();p.setColor(color("#102532"));c.drawPath(q,p);
    }
    @Override protected void onDraw(Canvas c){
      super.onDraw(c);long now=SystemClock.uptimeMillis();
      shiftX=Math.max(-410,Math.min(410,-yaw*sensitivity));
      shiftY=Math.max(-260,Math.min(260,pitch*sensitivity));
      if(page==1&&now-lastWeb>120){
        lastWeb=now;browserCanvas.drawColor(Color.WHITE);web.draw(browserCanvas);
      }
      hits.clear();c.drawColor(Color.BLACK);
      float ew=getWidth()/2f,eh=getHeight();
      for(int eye=0;eye<2;eye++){
        c.save();c.clipRect(eye*ew,0,(eye+1)*ew,eh);
        float scale=Math.min(ew/1000f,eh/620f);
        c.translate(eye*ew+(ew-1000*scale)/2,(eh-620*scale)/2);
        c.scale(scale,scale);
        environment(c,shiftX);
        c.save();c.translate(shiftX+(eye==0?separation:-separation),shiftY);
        drawUI(c,eye==0);
        c.restore();
        p.setColor(Color.WHITE);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.6f);c.drawCircle(500,310,9,p);
        if(!active.isEmpty()&&!active.equals(blocked)&&gaze){p.setColor(color("#A5F5D6"));p.setStrokeWidth(4);c.drawArc(484,294,516,326,-90,360*Math.min(1f,(now-start)/(float)dwell),false,p);}
        p.setStyle(Paint.Style.FILL);c.restore();
      }
      updateGaze(now);postInvalidateOnAnimation();
    }
    void drawUI(Canvas c,boolean reg){
      fill(c,new RectF(110,55,890,483),28,"#EC142132");
      outline(c,new RectF(110,55,890,483),28,"#557183",1.5f);
      txt(c,"A",142,99,33,"#B8F4DB",true);
      txt(c,"ACHIGGI  /  VR",180,95,20,"#D5E6EE",true);
      String time=new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date());
      txt(c,time,790,95,22,"#D9E7EF",true);
      line(c,143,113,857,113,"#405367",1);
      if(page==0){
        txt(c,"Dein Raum.",145,162,42,"#F5F9FC",true);
        txt(c,"Wähle eine App mit deinem Blick.",146,190,20,"#B6C7D6",false);
        tile(c,reg,"tile_browser",145,220,"◎","Browser","Web & Suche",()->go(1));
        tile(c,reg,"tile_gallery",390,220,"▧","Galerie","Lokale Bilder",()->go(2));
        tile(c,reg,"tile_settings",635,220,"⚙","Einstellungen","VR anpassen",()->go(3));
        txt(c,tracking?"●  Kopftracking aktiv":"○  Touch-Steuerung",147,421,18,"#B8F4DB",true);
        txt(c,"v0.1  /  Smartphone Edition",147,448,16,"#B6C7D6",false);
      }else if(page==1){
        String shortAddress=address.length()>42?address.substring(0,42)+"…":address;
        button(c,reg,"url",142,124,472,47,shortAddress,()->urlDialog());
        button(c,reg,"backweb",625,124,68,47,"‹",()->{if(web.canGoBack())web.goBack();});
        button(c,reg,"upweb",704,124,65,47,"↑",()->web.scrollBy(0,-230));
        button(c,reg,"downweb",780,124,76,47,"↓",()->web.scrollBy(0,230));
        RectF wr=new RectF(143,184,857,449);
        p.setColor(Color.WHITE);c.drawBitmap(browserTexture,null,wr,p);
        if(reg)hits.add(new Hit(wr,"website",()->tapWeb()));
      }else if(page==2){
        txt(c,"Galerie",145,160,35,"#F1F7FA",true);
        button(c,reg,"pick",632,124,223,53,"Bild auswählen",()->pick());
        RectF r=new RectF(146,183,854,446);fill(c,r,18,"#0C1623");
        if(photo!=null){float s=Math.min(r.width()/photo.getWidth(),r.height()/photo.getHeight());float w=photo.getWidth()*s,h=photo.getHeight()*s;p.setColor(Color.WHITE);c.drawBitmap(photo,null,new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2),p);}
        else{center(c,"▧",500,290,58,"#83B8AD",true);center(c,"Noch kein Bild ausgewählt",500,340,23,"#D1E0E9",false);}
      }else{
        txt(c,"Einstellungen",145,161,34,"#F1F7FA",true);
        txt(c,"Blick-Empfindlichkeit",150,214,21,"#D1E0E9",false);
        button(c,reg,"sens-",490,185,85,47,"−",()->sensitivity=Math.max(4,sensitivity-1));
        center(c,String.format(Locale.US,"%.0f",sensitivity),620,214,23,"#F1F7FA",true);
        button(c,reg,"sens+",670,185,85,47,"+",()->sensitivity=Math.min(20,sensitivity+1));
        txt(c,"Augenabstand (Bildversatz)",150,276,21,"#D1E0E9",false);
        button(c,reg,"eye-",490,247,85,47,"−",()->separation=Math.max(0,separation-1));
        center(c,String.format(Locale.US,"%.0f",separation),620,276,23,"#F1F7FA",true);
        button(c,reg,"eye+",670,247,85,47,"+",()->separation=Math.min(22,separation+1));
        txt(c,"Blick-Auswahl",150,338,21,"#D1E0E9",false);
        button(c,reg,"gaze",490,309,265,47,gaze?"Ein · 1 Sek.":"Aus · Lautstärke",()->gaze=!gaze);
        button(c,reg,"reset",150,377,295,54,"Neu zentrieren",()->recenter());
        txt(c,"Keine Kamera · kein 6DoF",480,411,20,"#BACDD8",false);
      }
      fill(c,new RectF(180,502,820,573),26,"#EE192839");
      outline(c,new RectF(180,502,820,573),26,"#526B7C",1.4f);
      button(c,reg,"home",195,513,142,49,"⌂ Home",()->go(0));
      button(c,reg,"browser",348,513,142,49,"◎ Web",()->go(1));
      button(c,reg,"gallery",501,513,142,49,"▧ Bilder",()->go(2));
      button(c,reg,"settings",654,513,151,49,"⚙ Setup",()->go(3));
      center(c,status,500,602,17,"#D2E0E9",false);
    }
    float gazeX(){return 500-shiftX;}
    float gazeY(){return 310-shiftY;}
    float tapX=500,tapY=310;
    void tapWeb(){
      float x=(tapX-143)/714f*720,y=(tapY-184)/265f*350;
      long t=SystemClock.uptimeMillis();
      MotionEvent down=MotionEvent.obtain(t,t,MotionEvent.ACTION_DOWN,x,y,0);
      MotionEvent up=MotionEvent.obtain(t,t+30,MotionEvent.ACTION_UP,x,y,0);
      web.dispatchTouchEvent(down);web.dispatchTouchEvent(up);down.recycle();up.recycle();
    }
    Hit find(float x,float y){for(Hit h:hits)if(h.r.contains(x,y))return h;return null;}
    void updateGaze(long now){
      Hit h=find(gazeX(),gazeY());
      String id=h==null?"":h.id;
      if(h!=null&&"website".equals(id))id+=":"+(int)(gazeX()/42)+":"+(int)(gazeY()/42);
      current=h;
      if(!id.equals(active)){active=id;start=now;if(!id.equals(blocked))blocked="";}
      if(h!=null&&gaze&&tracking&&!id.equals(blocked)&&now-start>=dwell){
        blocked=id;tapX=gazeX();tapY=gazeY();h.action.run();
      }
    }
    void select(){Hit h=find(gazeX(),gazeY());if(h!=null){tapX=gazeX();tapY=gazeY();h.action.run();}}
    @Override public boolean onTouchEvent(MotionEvent e){
      if(e.getAction()==MotionEvent.ACTION_UP){
        float ew=getWidth()/2f;float scale=Math.min(ew/1000f,getHeight()/620f);int eye=e.getX()<ew?0:1;
        float x=(e.getX()-eye*ew-(ew-1000*scale)/2)/scale-shiftX-(eye==0?separation:-separation);
        float y=(e.getY()-(getHeight()-620*scale)/2)/scale-shiftY;
        Hit h=find(x,y);if(h!=null){tapX=x;tapY=y;h.action.run();}performClick();
      }
      return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
  }
}
