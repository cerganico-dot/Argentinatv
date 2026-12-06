package ar.tvargentina;
import android.app.Activity;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.graphics.Color;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.net.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
 private static final String SOURCE="https://iptv-org.github.io/iptv/countries/ar.m3u";
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private List<Playlist.Channel> channels=new ArrayList<>();
 private ExoPlayer player; private PlayerView video; private LinearLayout panel, rows;
 private TextView status,title; private Button refresh;
 private int selected=-1,sourceIndex=0,retries=0,generation=0;
 private boolean loading=false,foreground=false,reconnecting=false;
 private final Runnable hideTitle=()->{if(title!=null&&panel.getVisibility()!=View.VISIBLE)title.setVisibility(View.GONE);};
 private final Runnable timeout=()->{if(player!=null&&player.getPlaybackState()!=Player.STATE_READY&&selected>=0)fail();};
 private int dp(int x){return (int)(x*getResources().getDisplayMetrics().density+0.5f);}
 private TextView text(String value,int size){TextView t=new TextView(this);t.setText(value);t.setTextColor(Color.WHITE);t.setTextSize(size);t.setPadding(dp(12),dp(8),dp(12),dp(8));return t;}
 private Button button(String value){Button b=new Button(this);b.setText(value);b.setAllCaps(false);b.setTextSize(17);b.setFocusable(true);return b;}
 @Override public void onCreate(Bundle saved){super.onCreate(saved);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);getWindow().getDecorView().setSystemUiVisibility(5894);
 FrameLayout root=new FrameLayout(this);root.setBackgroundColor(Color.BLACK);setContentView(root);
 video=new PlayerView(this);video.setUseController(false);video.setFocusable(false);root.addView(video,new FrameLayout.LayoutParams(-1,-1));
 title=text("ArgentinaTV",23);title.setBackgroundColor(0xCC10243D);root.addView(title,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));
 panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setBackgroundColor(0xF010243D);panel.setPadding(dp(10),dp(8),dp(10),dp(8));root.addView(panel,new FrameLayout.LayoutParams(dp(340),-1,Gravity.START));
 panel.addView(text("ArgentinaTV • v0.1",22));status=text("Cargando canales...",15);panel.addView(status);
 refresh=button("Actualizar canales");panel.addView(refresh);refresh.setOnClickListener(v->load());
 ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);scroll.addView(rows);panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
 panel.addView(text("OK: seleccionar / lista • CH o ↑↓: cambiar • Atrás: lista",13));refresh.requestFocus();load();
 }
 private void makePlayer(){if(player!=null)return;player=new ExoPlayer.Builder(this).build();video.setPlayer(player);player.addListener(new Player.Listener(){
 @Override public void onPlaybackStateChanged(int state){if(state==Player.STATE_READY){handler.removeCallbacks(timeout);showTitle("En vivo");}else if(state==Player.STATE_BUFFERING){handler.removeCallbacks(timeout);handler.postDelayed(timeout,20000);}else if(state==Player.STATE_ENDED&&selected>=0)fail();}
 @Override public void onPlayerError(PlaybackException error){fail();}
 });}
 private void load(){if(loading)return;loading=true;refresh.setEnabled(false);status.setText("Actualizando lista pública...");
 executor.execute(()->{List<Playlist.Channel> list=null;try{HttpURLConnection c=(HttpURLConnection)new URL(SOURCE).openConnection();c.setConnectTimeout(12000);c.setReadTimeout(12000);
 try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>4000000)throw new IOException("Lista demasiado grande");out.write(buf,0,n);}String raw=out.toString("UTF-8");list=Playlist.parse(raw);if(!list.isEmpty())getSharedPreferences("tv",0).edit().putString("cache",raw).apply();}finally{c.disconnect();}}catch(Exception ignored){}
 final boolean cached=list==null||list.isEmpty();if(cached)list=Playlist.parse(getSharedPreferences("tv",0).getString("cache",""));final List<Playlist.Channel> result=list;
 handler.post(()->{if(isDestroyed())return;loading=false;refresh.setEnabled(true);if(result.isEmpty()){status.setText("No se pudo cargar. Revisá internet.");return;}
 String old=selected>=0&&selected<channels.size()?channels.get(selected).name:null;channels=result;selected=-1;for(int i=0;i<channels.size();i++)if(channels.get(i).name.equals(old)){selected=i;break;}
 status.setText(channels.size()+" canales HTTPS"+(cached?" • lista guardada":" • actualizada"));render();if(foreground)tune(Math.max(0,selected),false);});});}
 private void render(){rows.removeAllViews();for(int i=0;i<channels.size();i++){final int index=i;Button b=button(String.format(Locale.ROOT,"%02d  %s",i+1,channels.get(i).name));b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);rows.addView(b,new LinearLayout.LayoutParams(-1,dp(49)));b.setOnClickListener(v->tune(index,true));}if(rows.getChildCount()>0&&panel.getVisibility()==View.VISIBLE)rows.getChildAt(Math.max(0,selected)).requestFocus();}
 private void tune(int index,boolean full){if(channels.isEmpty()||!foreground)return;selected=(index+channels.size())%channels.size();sourceIndex=0;retries=0;generation++;reconnecting=false;if(full)panel.setVisibility(View.GONE);play();}
 private void play(){if(!foreground||selected<0||selected>=channels.size())return;makePlayer();handler.removeCallbacks(timeout);String url=channels.get(selected).urls.get(sourceIndex);showTitle("Conectando…");try{MediaItem.Builder b=new MediaItem.Builder().setUri(url);String path=new URI(url).getPath().toLowerCase(Locale.ROOT);if(path.endsWith(".m3u8"))b.setMimeType(MimeTypes.APPLICATION_M3U8);else if(path.endsWith(".mpd"))b.setMimeType(MimeTypes.APPLICATION_MPD);player.setMediaItem(b.build());player.prepare();player.play();handler.postDelayed(timeout,20000);}catch(Exception e){fail();}}
 private void fail(){handler.removeCallbacks(timeout);if(!foreground||selected<0||selected>=channels.size()||reconnecting)return;reconnecting=true;int token=++generation;
 if(sourceIndex+1<channels.get(selected).urls.size()){sourceIndex++;}else if(retries++==0){sourceIndex=0;}else{showTitle("Señal no disponible • OK para elegir otro canal");if(player!=null)player.stop();return;}
 showTitle("Reconectando…");if(player!=null)player.stop();handler.postDelayed(()->{if(token==generation&&foreground){reconnecting=false;play();}},1500);}
 private void showTitle(String message){if(selected<0||selected>=channels.size())return;title.setText(String.format(Locale.ROOT,"%02d  %s  |  %s",selected+1,channels.get(selected).name,message));title.setVisibility(View.VISIBLE);handler.removeCallbacks(hideTitle);if(message.equals("En vivo"))handler.postDelayed(hideTitle,3000);}
 private void togglePanel(){if(panel.getVisibility()==View.VISIBLE){panel.setVisibility(View.GONE);title.setVisibility(View.GONE);}else{panel.setVisibility(View.VISIBLE);title.setVisibility(View.VISIBLE);if(rows.getChildCount()>0)rows.getChildAt(Math.max(0,selected)).requestFocus();else refresh.requestFocus();}}
 @Override public boolean dispatchKeyEvent(KeyEvent e){if(e.getAction()==KeyEvent.ACTION_DOWN){int k=e.getKeyCode();boolean hidden=panel.getVisibility()!=View.VISIBLE;if(k==KeyEvent.KEYCODE_CHANNEL_UP||(hidden&&k==KeyEvent.KEYCODE_DPAD_UP)){tune(selected+1,true);return true;}if(k==KeyEvent.KEYCODE_CHANNEL_DOWN||(hidden&&k==KeyEvent.KEYCODE_DPAD_DOWN)){tune(selected-1,true);return true;}if(hidden&&(k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_MENU)){togglePanel();return true;}}return super.dispatchKeyEvent(e);}
 @Override public void onBackPressed(){if(panel.getVisibility()!=View.VISIBLE)togglePanel();else super.onBackPressed();}
 @Override protected void onStart(){super.onStart();foreground=true;makePlayer();if(!channels.isEmpty())tune(Math.max(0,selected),false);}
 @Override protected void onStop(){foreground=false;generation++;handler.removeCallbacks(timeout);if(player!=null){video.setPlayer(null);player.release();player=null;}super.onStop();}
 @Override protected void onDestroy(){handler.removeCallbacksAndMessages(null);executor.shutdownNow();super.onDestroy();}
}