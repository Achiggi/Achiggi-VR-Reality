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
  float yaw=0,pitch=0,roll=0,baseYaw=0,basePitch=0,baseRoll=0;
  boolean calibrated=false, tracking=false;
  static final int PICK=43;
  static final String PHONEVR="viritualisres.phonevr";
  static final String TAILSCALE="com.tailscale.ipn";
  static final String CLOUD_DOC="https://github.com/alvr-org/ALVR/wiki/Headset-and-ALVR-streamer-on-separate-networks";
  String cloudHost="";
  volatile String cloudProbe="Nicht getestet";
  volatile boolean probing=false;
  String vpnIp(){
    try{
      android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
      for(android.net.Network n:cm.getAllNetworks()){
        android.net.NetworkCapabilities cap=cm.getNetworkCapabilities(n);
        if(cap==null||!cap.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN))continue;
        android.net.LinkProperties lp=cm.getLinkProperties(n);
        if(lp!=null)for(android.net.LinkAddress la:lp.getLinkAddresses()){
          String ip=la.getAddress().getHostAddress();
          if(tailIp(ip))return ip;
        }
      }
      // Some Android versions hide VPN networks from getAllNetworks.
      java.util.Enumeration<java.net.NetworkInterface> en=java.net.NetworkInterface.getNetworkInterfaces();
      while(en!=null&&en.hasMoreElements()){
        java.net.NetworkInterface ni=en.nextElement();
        if(!ni.isUp()||ni.isLoopback())continue;
        java.util.Enumeration<java.net.InetAddress> addresses=ni.getInetAddresses();
        while(addresses.hasMoreElements()){
          String ip=addresses.nextElement().getHostAddress();
          if(tailIp(ip)&&(ni.getName().startsWith("tun")||ni.getName().startsWith("tailscale")))return ip;
        }
      }
    }catch(Exception ignored){}
    return "";
  }
  boolean tailIp(String ip){
    if(ip==null)return false;
    String[] p=ip.split("\\.",-1);
    if(p.length!=4)return false;
    try{
      for(String x:p)if(!x.matches("[0-9]{1,3}")||Integer.parseInt(x)>255)return false;
      return Integer.parseInt(p[0])==100&&Integer.parseInt(p[1])>=64&&Integer.parseInt(p[1])<=127;
    }catch(Exception e){return false;}
  }
  void launchVpn(){
    shell.clearGaze();
    Intent i=getPackageManager().getLaunchIntentForPackage(TAILSCALE);
    if(i==null){openExternal("https://play.google.com/store/apps/details?id=com.tailscale.ipn");return;}
    try{startActivity(i);}catch(Exception e){Toast.makeText(this,"Tailscale konnte nicht geöffnet werden",Toast.LENGTH_SHORT).show();}
  }
  void copyVpnIp(){
    String ip=vpnIp();
    if(ip.isEmpty()){Toast.makeText(this,"Zuerst Tailscale verbinden",Toast.LENGTH_SHORT).show();return;}
    android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
    cb.setPrimaryClip(ClipData.newPlainText("VPN IP",ip));
    Toast.makeText(this,"VPN-IP kopiert",Toast.LENGTH_SHORT).show();
  }
  void editCloudHost(){
    shell.clearGaze();
    EditText input=new EditText(this);input.setSingleLine(true);input.setText(cloudHost);input.setHint("100.x.x.x");
    input.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
    AlertDialog dlg=new AlertDialog.Builder(this).setTitle("Tailscale-IP des Cloud-PCs").setView(input)
      .setNegativeButton("Abbrechen",null).setPositiveButton("Speichern",null).create();
    dlg.setOnShowListener(d->dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
      String ip=input.getText().toString().trim();
      if(!tailIp(ip)){input.setError("Tailscale IPv4: 100.64–100.127");return;}
      if(probing){input.setError("Netztest läuft");return;}
      cloudHost=ip;cloudProbe="Nicht getestet";getPreferences(MODE_PRIVATE).edit().putString("cloudHost",ip).apply();dlg.dismiss();
    }));dlg.show();
  }
  void probeCloud(){
    if(probing)return;
    String host=cloudHost;
    if(!tailIp(host)){editCloudHost();return;}
    if(vpnIp().isEmpty()){cloudProbe="VPN-IP fehlt";return;}
    probing=true;cloudProbe="Netztest läuft …";
    new Thread(()->{
      String result="Keine Ping-Antwort";
      Process proc=null;
      try{
        proc=new ProcessBuilder("/system/bin/ping","-c","1","-W","2",host).redirectErrorStream(true).start();
        if(proc.waitFor(5,java.util.concurrent.TimeUnit.SECONDS)&&proc.exitValue()==0)result="IP erreichbar · kein VR-Test";
      }catch(Exception e){result="Ping nicht verfügbar";}
      finally{if(proc!=null)proc.destroy();}
      final String status=result;
      runOnUiThread(()->{cloudProbe=status;probing=false;if(shell!=null)shell.invalidate();});
    },"cloud-ping").start();
  }
  void showCloudGuide(){
    shell.clearGaze();
    new AlertDialog.Builder(this).setTitle("Cloud Connect einrichten")
      .setMessage("1. Einen Windows-Cloud-PC mit VR-tauglicher GPU bereitstellen. Auf ihm Steam, SteamVR, VAIL und ALVR 20.7.1 installieren.\n\n2. Tailscale auf Handy und Cloud-PC mit demselben privaten Netzwerk verbinden.\n\n3. Cloud-PC-IP in Achiggi speichern und Netztest starten. Die Handy-VPN-IP kopieren.\n\n4. PhoneVR 1.4.0-beta (noGvr) öffnen, ALVR auswählen. Im ALVR-Dashboard des Cloud-PCs das Handy mit seinem angezeigten Hostnamen und seiner VPN-IP manuell hinzufügen. Nur das eigene Gerät freigeben.\n\n5. SteamVR Home testen. Erst danach VAIL starten. Keine ALVR-Ports öffentlich freigeben. Ein Ping beweist weder einen Stream noch SteamVR-Kompatibilität.")
      .setPositiveButton("Schließen",null).setNeutralButton("ALVR Anleitung",(d,w)->openExternal(CLOUD_DOC)).show();
  }
  static final String CLIENT_URL="https://github.com/PhoneVR-Developers/PhoneVR/releases/tag/v1.4.0-beta";
  static final String SERVER_URL="https://github.com/alvr-org/ALVR/releases/tag/v20.7.1";
  boolean clientInstalled(){
    try{return getPackageManager().getLaunchIntentForPackage(PHONEVR)!=null;}
    catch(Exception e){return false;}
  }
  String localIpv4(){
    try {
      android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
      android.net.Network n=cm.getActiveNetwork();
      android.net.LinkProperties lp=n==null?null:cm.getLinkProperties(n);
      if(lp!=null)for(android.net.LinkAddress la:lp.getLinkAddresses()){
        java.net.InetAddress a=la.getAddress();
        if(a instanceof java.net.Inet4Address&&!a.isLoopbackAddress())return a.getHostAddress();
      }
    }catch(Exception ignored){}
    return "Nicht verfügbar";
  }
  void openExternal(String url){
    shell.clearGaze();
    try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
    catch(ActivityNotFoundException e){Toast.makeText(this,"Kein externer Browser verfügbar",Toast.LENGTH_SHORT).show();}
  }
  void openSteamClient(){
    shell.clearGaze();
    Intent launch=getPackageManager().getLaunchIntentForPackage(PHONEVR);
    if(launch==null){openExternal(CLIENT_URL);return;}
    try{startActivity(launch);}
    catch(ActivityNotFoundException|SecurityException e){Toast.makeText(this,"PhoneVR konnte nicht gestartet werden",Toast.LENGTH_SHORT).show();}
  }
  void showSteamGuide(){
    shell.clearGaze();
    new AlertDialog.Builder(this).setTitle("SteamVR · Verbindung")
      .setMessage("1. PhoneVR v1.4.0-beta (noGvr) auf Android installieren.\n\n2. Auf einem Windows-PC mit VR-tauglicher GPU SteamVR und ALVR v20.7.1 installieren.\n\n3. Beide Geräte in dasselbe WLAN bringen. PhoneVR öffnen und ALVR auswählen. Im ALVR-Dashboard das Smartphone bestätigen; bei Bedarf manuell die Handy-IP hinzufügen.\n\n4. Zuerst SteamVR Home testen. Die Kamera kann verdeckt bleiben; QR-Linsenkalibrierung ggf. vorher durchführen.\n\nEin Cloud-PC kann später den eigenen PC ersetzen, wenn Netzwerk und GPU kompatibel sind. Dieses Menü startet den externen PhoneVR-Client, es bestätigt keine SteamVR-Verbindung.")
      .setPositiveButton("Schließen",null).setNeutralButton("ALVR Download",(d,w)->openExternal(SERVER_URL)).show();
  }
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
      @Override public void onPageFinished(WebView v,String url){if(shell!=null){if(url!=null&&!url.equals("about:blank"))shell.address=url;shell.invalidate();}}
    });
    FrameLayout.LayoutParams wp=new FrameLayout.LayoutParams(720,350);
    root.addView(web,wp);
    cloudHost=getPreferences(MODE_PRIVATE).getString("cloudHost","");
    shell=new Shell(); root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
    setContentView(root);
    web.loadDataWithBaseURL(null,"<html><body style='font:24px sans-serif;padding:32px;color:#182534'><h2>Browser</h2>Adresse oder Suche eingeben.</body></html>","text/html","UTF-8",null);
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
    float rr=(float)Math.toDegrees(Math.atan2(r[6],r[7]));
    if(!calibrated){baseYaw=yy;basePitch=pp;baseRoll=rr;calibrated=true;}
    roll+=wrap(wrap(rr-baseRoll)-roll)*.24f;
    yaw+=wrap(wrap(yy-baseYaw)-yaw)*.24f;
    pitch+=(pp-basePitch-pitch)*.24f;
    tracking=true;
  }
  @Override public void onAccuracyChanged(Sensor s,int a){}
  void recenter(){calibrated=false;yaw=0;pitch=0;roll=0;shell.clearGaze();shell.status="Neu zentriert";}
  @Override public boolean onKeyDown(int key,KeyEvent e){
    if(key==KeyEvent.KEYCODE_VOLUME_UP){if(e.getRepeatCount()==0)recenter();return true;}
    if(key==KeyEvent.KEYCODE_VOLUME_DOWN){if(e.getRepeatCount()==0)shell.select();return true;}
    return super.onKeyDown(key,e);
  }
  @Override public void onBackPressed(){if(shell.page!=-1){shell.go(-1);}else recenter();}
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
    int page=-1, dwell=1100;
    int environmentMode=0;
    final Matrix uiMatrix=new Matrix(), inverseMatrix=new Matrix();
    float tilt=0;
    float sensitivity=10, separation=2;
    boolean flipYaw=getPreferences(MODE_PRIVATE).getBoolean("flipYaw",true);
    boolean flipPitch=getPreferences(MODE_PRIVATE).getBoolean("flipPitch",false);
    void toggleYaw(){flipYaw=!flipYaw;getPreferences(MODE_PRIVATE).edit().putBoolean("flipYaw",flipYaw).apply();recenter();}
    void togglePitch(){flipPitch=!flipPitch;getPreferences(MODE_PRIVATE).edit().putBoolean("flipPitch",flipPitch).apply();recenter();}
    float shiftX=0,shiftY=0;
    long start=0,lastWeb=0;
    String active="",blocked="",address="Suchen oder Adresse eingeben",status="";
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
    void go(int pg){page=pg;lastStreamCheck=0;clearGaze();}
    void button(Canvas c,boolean register,String id,float x,float y,float w,float h,String label,Runnable action){
      RectF r=new RectF(x,y,x+w,y+h);
      boolean selected=id.equals(active);
      fill(c,r,16,selected?"#556475":"#343E49");
      outline(c,r,16,selected?"#B9D7FF":"#46515C",selected?3:1.2f);
      center(c,label,x+w/2,y+h/2+7,Math.min(22,(w-14)/Math.max(1,label.length())*1.65f),"#F1F6FA",false);
      if(register)hits.add(new Hit(r,id,action));
    }
    void icon(Canvas c,String kind,float x,float y,float size,String col){
      c.save();c.translate(x,y);c.scale(size/40f,size/40f);
      p.setShader(null);p.setColor(color(col));p.setStrokeWidth(2.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
      Path q=new Path();
      if(kind.equals("home")){
        q.moveTo(-16,-2);q.lineTo(0,-16);q.lineTo(16,-2);q.moveTo(-12,-4);q.lineTo(-12,15);q.lineTo(-4,15);q.lineTo(-4,4);q.lineTo(4,4);q.lineTo(4,15);q.lineTo(12,15);q.lineTo(12,-4);c.drawPath(q,p);
      }else if(kind.equals("web")){
        c.drawCircle(0,0,15,p);c.drawOval(-7,-15,7,15,p);c.drawLine(-14,-5,14,-5,p);c.drawLine(-14,5,14,5,p);
      }else if(kind.equals("photo")){
        c.drawRoundRect(-16,-13,16,13,4,4,p);c.drawCircle(7,-6,3,p);q.moveTo(-14,9);q.lineTo(-5,-1);q.lineTo(3,7);q.lineTo(8,3);q.lineTo(15,9);c.drawPath(q,p);
      }else if(kind.equals("settings")){
        c.drawCircle(0,0,10,p);c.drawCircle(0,0,4,p);for(int i=0;i<8;i++){double t=i*Math.PI/4;c.drawLine((float)Math.cos(t)*11,(float)Math.sin(t)*11,(float)Math.cos(t)*16,(float)Math.sin(t)*16,p);}
      }else if(kind.equals("grid")){
        for(int i=0;i<4;i++){float xx=(i%2)*15-14,yy=(i/2)*15-14;c.drawRoundRect(xx,yy,xx+12,yy+12,2,2,p);}
      }else if(kind.equals("close")){
        c.drawLine(-10,-10,10,10,p);c.drawLine(-10,10,10,-10,p);
      }else if(kind.equals("back")||kind.equals("forward")){
        if(kind.equals("forward"))c.rotate(180);c.drawLine(-13,0,13,0,p);c.drawLine(-13,0,-3,-9,p);c.drawLine(-13,0,-3,9,p);
      }else if(kind.equals("refresh")){
        c.drawArc(-13,-13,13,13,-55,315,false,p);c.drawLine(13,-9,13,-18,p);c.drawLine(13,-9,4,-9,p);
      }else if(kind.equals("search")){
        c.drawCircle(-3,-3,10,p);c.drawLine(5,5,15,15,p);
      }else if(kind.equals("battery")){
        c.drawRoundRect(-16,-8,12,8,2,2,p);c.drawLine(16,-3,16,3,p);
      }else if(kind.equals("headset")){
        c.drawRoundRect(-17,-9,17,11,6,6,p);c.drawLine(-17,-5,-20,-5,p);c.drawLine(17,-5,20,-5,p);
        c.drawCircle(-8,0,3.8f,p);c.drawCircle(8,0,3.8f,p);c.drawLine(-3,9,0,5,p);c.drawLine(0,5,3,9,p);
      }else if(kind.equals("mountain")){
        q.moveTo(-16,12);q.lineTo(-6,-5);q.lineTo(1,4);q.lineTo(8,-12);q.lineTo(17,12);q.close();c.drawPath(q,p);
      }
      p.setStyle(Paint.Style.FILL);c.restore();
    }
    void appIcon(Canvas c,boolean reg,String id,float x,float y,String glyph,String label,String tint,Runnable a){
      RectF r=new RectF(x,y,x+118,y+126);
      if(id.equals(active))fill(c,r,16,"#475363");
      fill(c,new RectF(x+23,y+5,x+95,y+77),20,tint);
      icon(c,glyph,x+59,y+41,47,"#FFFFFF");
      center(c,label,x+59,y+103,19,"#E4E9EF",false);
      if(reg)hits.add(new Hit(r,id,a));
    }
    void iconButton(Canvas c,boolean reg,String id,float x,float y,float size,String glyph,String tint,boolean selected,Runnable a){
      RectF r=new RectF(x,y,x+size,y+size);
      fill(c,r,15,id.equals(active)?"#667789":tint);
      icon(c,glyph,r.centerX(),r.centerY(),size*.57f,"#F2F4F7");
      if(selected)fill(c,new RectF(r.centerX()-13,y+size+5,r.centerX()+13,y+size+8),2,"#DCEBFF");
      if(reg)hits.add(new Hit(r,id,a));
    }
    void line(Canvas c,float x,float y,float xx,float yy,String col,float width){p.setColor(color(col));p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);}
    void environment(Canvas c,float offset){
      p.setShader(null);p.setStyle(Paint.Style.FILL);
      if(environmentMode==0){c.drawColor(color("#080A0D"));return;}
      if(environmentMode==1){
        p.setShader(new RadialGradient(500,250,650,new int[]{color("#202B3A"),color("#0A1019")},null,Shader.TileMode.CLAMP));c.drawRect(0,0,1000,620,p);p.setShader(null);return;
      }
      c.drawColor(color("#111216"));
      p.setColor(color("#20232B"));c.drawRect(0,390,1000,620,p);
      for(int i=-5;i<16;i++)line(c,500+offset*.2f,390,i*140,620,"#2A2F38",1);
      for(int i=0;i<7;i++){float y=390+i*i*6;line(c,0,y,1000,y,"#2A2F38",1);}
    }
    int battery(){
      BatteryManager bm=(BatteryManager)getSystemService(BATTERY_SERVICE);
      return bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    }
    int cachedBattery=-1; long lastBattery=0;
    boolean streamClientReady=false;
    String streamIp="Nicht verfügbar";
    String currentVpn="";
    long lastStreamCheck=0;
    float[] point(float x,float y){float[] xy={x,y};inverseMatrix.mapPoints(xy);return xy;}
    @Override protected void onDraw(Canvas c){
      super.onDraw(c);long now=SystemClock.uptimeMillis();
      // Invert the horizontal mapping reported reversed on the actual phone.
      // Keep user-selectable axis overrides for different display/sensor orientations.
      shiftX=Math.max(-850,Math.min(850,(flipYaw?yaw:-yaw)*sensitivity));
      shiftY=Math.max(-620,Math.min(620,(flipPitch?-pitch:pitch)*sensitivity));
      tilt=Math.max(-35,Math.min(35,-roll));
      uiMatrix.reset();uiMatrix.setRotate(tilt,500,310);uiMatrix.postTranslate(shiftX,shiftY);uiMatrix.invert(inverseMatrix);
      if((page==5||page==6)&&(lastStreamCheck==0||now-lastStreamCheck>2000)){lastStreamCheck=now;streamClientReady=clientInstalled();streamIp=localIpv4();currentVpn=vpnIp();}
      if(now-lastBattery>30000||lastBattery==0){lastBattery=now;cachedBattery=battery();}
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
        c.clipRect(0,0,1000,620);
        environment(c,shiftX);
        c.save();c.translate(eye==0?separation:-separation,0);c.concat(uiMatrix);
        drawUI(c,eye==0);
        c.restore();
        p.setColor(Color.WHITE);p.setStyle(Paint.Style.FILL);c.drawCircle(500,310,4.2f,p);p.setStyle(Paint.Style.STROKE);
        if(!active.isEmpty()&&!active.equals(blocked)&&gaze){p.setColor(color("#B9D7FF"));p.setStrokeWidth(2.8f);c.drawArc(489,299,511,321,-90,360*Math.min(1f,(now-start)/(float)dwell),false,p);}
        p.setStyle(Paint.Style.FILL);c.restore();
      }
      updateGaze(now);postInvalidateOnAnimation();
    }
    void drawUI(Canvas c,boolean reg){
      String time=new java.text.SimpleDateFormat("HH:mm",Locale.getDefault()).format(new Date());
      if(page>=0){
        RectF panel=page==0?new RectF(130,115,870,387):new RectF(128,58,872,455);
        fill(c,panel,24,"#E6293039");
        outline(c,panel,24,"#515A64",1);
        String heading=page==0?"App-Bibliothek":page==1?"Browser":page==2?"Galerie":page==3?"Einstellungen":page==4?"Umgebung":page==5?"SteamVR":"Cloud Connect";
        txt(c,heading,panel.left+23,panel.top+38,25,"#F0F2F5",true);
        iconButton(c,reg,"close",panel.right-52,panel.top+10,40,"close","#3D4650",false,()->go(-1));
      }
      if(page==0){
        appIcon(c,reg,"app_web",158,188,"web","Browser","#2976E5",()->go(1));
        appIcon(c,reg,"app_gallery",296,188,"photo","Galerie","#A76AE6",()->go(2));
        appIcon(c,reg,"app_settings",434,188,"settings","Einstellungen","#616D7A",()->go(3));
        appIcon(c,reg,"app_env",572,188,"mountain","Umgebung","#178B80",()->go(4));
        appIcon(c,reg,"app_steam",710,188,"headset","SteamVR","#345C89",()->go(5));
      }else if(page==1){
        iconButton(c,reg,"backweb",145,111,46,"back","#3D4650",false,()->{if(web.canGoBack())web.goBack();});
        iconButton(c,reg,"forwardweb",199,111,46,"forward","#3D4650",false,()->{if(web.canGoForward())web.goForward();});
        iconButton(c,reg,"reload",253,111,46,"refresh","#3D4650",false,()->web.reload());
        String shortAddress=address.length()>37?address.substring(0,37)+"…":address;
        button(c,reg,"url",307,111,388,46,shortAddress,()->urlDialog());
        button(c,reg,"upweb",703,111,66,46,"↑",()->web.scrollBy(0,-230));
        button(c,reg,"downweb",777,111,77,46,"↓",()->web.scrollBy(0,230));
        RectF wr=new RectF(143,168,857,435);
        p.setColor(Color.WHITE);c.drawBitmap(browserTexture,null,wr,p);
        if(reg)hits.add(new Hit(wr,"website",()->tapWeb()));
      }else if(page==2){
        button(c,reg,"pick",632,111,222,48,"Bild auswählen",()->pick());
        RectF r=new RectF(146,171,854,435);fill(c,r,14,"#181D24");
        if(photo!=null){float scale=Math.min(r.width()/photo.getWidth(),r.height()/photo.getHeight());float w=photo.getWidth()*scale,h=photo.getHeight()*scale;p.setColor(Color.WHITE);c.drawBitmap(photo,null,new RectF(r.centerX()-w/2,r.centerY()-h/2,r.centerX()+w/2,r.centerY()+h/2),p);}
        else{icon(c,"photo",500,280,52,"#8C98A6");center(c,"Keine Bilder",500,335,22,"#BAC1CC",false);}
      }else if(page==3){
        txt(c,"Blick-Empfindlichkeit",155,154,22,"#DDE3EA",false);
        button(c,reg,"sens-",540,125,70,44,"−",()->sensitivity=Math.max(4,sensitivity-1));
        center(c,String.format(Locale.US,"%.0f",sensitivity),655,154,23,"#F1F6FA",false);
        button(c,reg,"sens+",700,125,70,44,"+",()->sensitivity=Math.min(20,sensitivity+1));
        line(c,150,184,850,184,"#46515C",1);
        txt(c,"Bildversatz",155,224,22,"#DDE3EA",false);
        button(c,reg,"eye-",540,195,70,44,"−",()->separation=Math.max(0,separation-1));
        center(c,String.format(Locale.US,"%.0f",separation),655,224,23,"#F1F6FA",false);
        button(c,reg,"eye+",700,195,70,44,"+",()->separation=Math.min(22,separation+1));
        line(c,150,254,850,254,"#46515C",1);
        txt(c,"Blick-Auswahl",155,294,22,"#DDE3EA",false);
        button(c,reg,"gaze",540,265,230,44,gaze?"Ein":"Aus",()->gaze=!gaze);
        button(c,reg,"reset",155,336,270,49,"Neu zentrieren",()->recenter());
        txt(c,tracking?"3DoF aktiv":"Touch-Modus",545,366,21,"#AEBCCB",false);
        button(c,reg,"flip_yaw",155,397,335,43,flipYaw?"Links/Rechts: korrigiert":"Links/Rechts: alternativ",()->toggleYaw());
        button(c,reg,"flip_pitch",505,397,335,43,flipPitch?"Oben/Unten: invertiert":"Oben/Unten: normal",()->togglePitch());
      }else if(page==4){
        String[] names={"Dunkel","Studio","Raster"};
        String[] colors={"#101216","#2A374A","#24272E"};
        for(int i=0;i<3;i++){final int mode=i;float x=156+i*232;RectF r=new RectF(x,145,x+216,337);
          fill(c,r,16,colors[i]);outline(c,r,16,environmentMode==i?"#A6C8F6":"#505A64",environmentMode==i?3:1);
          if(i==1){p.setShader(new RadialGradient(x+108,220,110,new int[]{color("#475D77"),color("#1D2634")},null,Shader.TileMode.CLAMP));c.drawRect(x+12,160,x+204,282,p);p.setShader(null);}
          if(i==2){for(int j=0;j<7;j++)line(c,x+108,207,x+12+j*32,282,"#555A63",1);for(int j=0;j<5;j++)line(c,x+12,207+j*j*4,x+204,207+j*j*4,"#555A63",1);}
          center(c,names[i],x+108,315,23,"#F2F4F7",false);
          if(reg)hits.add(new Hit(r,"env"+i,()->environmentMode=mode));
        }
      }
      if(page==5){
        fill(c,new RectF(152,118,848,244),17,"#20262E");
        iconButton(c,reg,"stream_client",168,134,54,"headset","#345C89",false,()->openSteamClient());
        txt(c,"PhoneVR",240,151,25,"#EFF3F8",true);
        txt(c,streamClientReady?"Installiert · externer Streaming-Client":"Streaming-Client fehlt",240,179,19,streamClientReady?"#B9E0C8":"#E3C58F",false);
        txt(c,"ALVR 20.7.1 · PhoneVR 1.4.0-beta",240,212,18,"#B9C4D0",false);
        button(c,reg,"start_client",152,258,330,55,streamClientReady?"PhoneVR starten":"PhoneVR herunterladen",()->openSteamClient());
        button(c,reg,"server_guide",496,258,352,55,"PC einrichten",()->showSteamGuide());
        line(c,152,331,848,331,"#47515C",1);
        txt(c,"Handy-IP",156,360,20,"#B9C4D0",false);
        txt(c,streamIp,420,360,21,"#EDF1F5",false);
        txt(c,"Status",156,397,20,"#B9C4D0",false);
        txt(c,"SteamVR noch nicht geprüft",420,397,20,"#EDF1F5",false);
        button(c,reg,"cloud",152,410,696,35,"Cloud Connect öffnen",()->go(6));
      }
      if(page==6){
        txt(c,"Privates VPN",152,133,22,"#E4E9EF",true);
        txt(c,currentVpn.isEmpty()?"VPN-IP nicht erkannt":currentVpn,425,133,21,currentVpn.isEmpty()?"#E3C58F":"#B9E0C8",false);
        button(c,reg,"vpn",152,145,338,44,"Tailscale öffnen",()->launchVpn());
        button(c,reg,"copy_vpn",502,145,346,44,"Handy-VPN-IP kopieren",()->copyVpnIp());
        line(c,152,201,848,201,"#47515C",1);
        txt(c,"Cloud-PC-IP",152,230,20,"#B9C4D0",false);
        button(c,reg,"host",425,207,423,45,cloudHost.isEmpty()?"IP eingeben":cloudHost,()->editCloudHost());
        button(c,reg,"probe",152,263,338,47,probing?"Test läuft …":"Netztest",()->probeCloud());
        button(c,reg,"cloud_help",502,263,346,47,"Einrichtung",()->showCloudGuide());
        txt(c,cloudProbe,152,337,20,"#E4E9EF",false);
        button(c,reg,"cloud_start",152,355,696,52,streamClientReady?"PhoneVR starten":"PhoneVR herunterladen",()->openSteamClient());
        txt(c,"VPN-Test ≠ VR-Verbindung · Cloud-PC separat nötig",152,433,17,"#AEBCCB",false);
      }
      // Compact independent system dock; no introductory text or branded dashboard.
      fill(c,new RectF(185,486,815,563),23,"#F02D333D");
      outline(c,new RectF(185,486,815,563),23,"#535D69",1);
      fill(c,new RectF(196,497,337,552),15,"#3B444F");
      txt(c,time,209,521,22,"#F2F4F7",true);
      icon(c,"battery",220,538,19,"#D4DDE8");
      txt(c,cachedBattery>=0&&cachedBattery<=100?cachedBattery+"%":"–",235,544,16,"#D4DDE8",false);
      if(reg)hits.add(new Hit(new RectF(196,497,337,552),"quick",()->go(3)));
      iconButton(c,reg,"home",349,497,55,"home","#46515D",page==-1,()->go(-1));
      iconButton(c,reg,"browser",415,497,55,"web","#2976E5",page==1,()->go(1));
      iconButton(c,reg,"gallery",481,497,55,"photo","#A76AE6",page==2,()->go(2));
      iconButton(c,reg,"settings",547,497,55,"settings","#616D7A",page==3,()->go(3));
      iconButton(c,reg,"env",613,497,55,"mountain","#178B80",page==4,()->go(4));
      iconButton(c,reg,"steam",679,497,55,"headset","#345C89",page==5||page==6,()->go(5));
      iconButton(c,reg,"library",745,497,55,"grid","#46515D",page==0,()->go(page==0?-1:0));
    }
    float gazeX(){return point(500,310)[0];}
    float gazeY(){return point(500,310)[1];}
    float tapX=500,tapY=310;
    void tapWeb(){
      float x=(tapX-143)/714f*720,y=(tapY-168)/267f*350;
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
        float[] xy=point((e.getX()-eye*ew-(ew-1000*scale)/2)/scale-(eye==0?separation:-separation),(e.getY()-(getHeight()-620*scale)/2)/scale);
        float x=xy[0],y=xy[1];
        Hit h=find(x,y);if(h!=null){tapX=x;tapY=y;h.action.run();}performClick();
      }
      return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
  }
}
