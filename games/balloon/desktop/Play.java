import com.android.layoutlib.bridge.Bridge;
import com.android.ide.common.rendering.api.ILayoutLog;
import android.graphics.*;
import dev.local.balloons.*;
import java.io.*;
import java.util.*;
class Play {
 public static void main(String[] a)throws Exception{
 String d=a[0];
 ILayoutLog log=(ILayoutLog)java.lang.reflect.Proxy.newProxyInstance(Play.class.getClassLoader(),new Class[]{ILayoutLog.class},(p,m,v)->{System.out.println(Arrays.toString(v));if(v!=null)for(Object x:v)if(x instanceof Throwable)((Throwable)x).printStackTrace();return null;});
 if(!new Bridge().init(new HashMap<>(),new File(d+"/fonts"),d+"/win/lib64",d+"/icu/icudt70l.dat",new String[0],new HashMap<>(),log))return;
 javax.swing.SwingUtilities.invokeLater(()->{
 Bridge.prepareThread();
 Round g=new Round(kotlin.random.Random.Default);
 var path=java.nio.file.Path.of(".cache/desktop-profile.txt");
 try {
     if (java.nio.file.Files.exists(path)) g.getProfile().restore(java.nio.file.Files.readString(path));
 } catch(IOException ex) { throw new UncheckedIOException(ex); }
 g.getProfile().setSave(data->{
     try { java.nio.file.Files.writeString(path,data); }
     catch(IOException ex) { throw new UncheckedIOException(ex); }
     return kotlin.Unit.INSTANCE;
 });
 String artwork="games/balloon/src/main/res/drawable-nodpi/";
 Scene s=new Scene(g,BitmapFactory.decodeFile(artwork+"balloon_meadow.png"),BitmapFactory.decodeFile(artwork+"balloon_birds.png"),
     BitmapFactory.decodeFile(artwork+"balloon_toys.png"));
 int h=Math.min(840,java.awt.Toolkit.getDefaultToolkit().getScreenSize().height-140),w=h/2;
 s.resize(w,h,1.3f);
 Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
 Canvas c=new Canvas(b);
 java.awt.image.BufferedImage img=new java.awt.image.BufferedImage(w,h,2);
 int[] pixels=((java.awt.image.DataBufferInt)img.getRaster().getDataBuffer()).getData();
 javax.swing.JFrame f=new javax.swing.JFrame("游戏大厅 · 闯关版桌面试玩");
 f.setDefaultCloseOperation(javax.swing.JFrame.EXIT_ON_CLOSE);
 javax.swing.JPanel panel=new javax.swing.JPanel(){
   protected void paintComponent(java.awt.Graphics gr){gr.drawImage(img,0,0,null);}
 };
 panel.setPreferredSize(new java.awt.Dimension(w,h));
 f.setContentPane(panel);f.pack();f.setResizable(false);f.setLocationRelativeTo(null);
 var reward=clip("fever");
 var stories=new javax.sound.sampled.Clip[6];
 for(int i=0;i<6;i++) stories[i]=clip("story"+i);
 int[] spoken={0};
 var bg=clip("music");var pop=clip("pop");var win=clip("win");
 var cues=new EnumMap<Kind,javax.sound.sampled.Clip>(Kind.class);
 for(var kind:Kind.values()){
     if(kind.getSide()==Side.NORMAL)continue;
     String name=kind==Kind.BIRD?"star":kind.name().toLowerCase(Locale.ROOT);
     cues.put(kind,clip(new File("games/balloon/src/main/res/raw/balloon_hit_"+name+".wav")));
 }
 if(bg!=null && bg.isControlSupported(javax.sound.sampled.FloatControl.Type.MASTER_GAIN))((javax.sound.sampled.FloatControl)bg.getControl(javax.sound.sampled.FloatControl.Type.MASTER_GAIN)).setValue(-14);
 panel.addMouseListener(new java.awt.event.MouseAdapter(){
 public void mousePressed(java.awt.event.MouseEvent e){
 s.touch(e.getX(),e.getY(),true);
 if(spoken[0]!=s.getNarration() || g.getScreen()!=Screen.GUIDE){
     for(var story:stories)if(story!=null && story.isRunning()) story.stop();
     if(spoken[0]!=s.getNarration())play(stories[s.getSelected()]);
     spoken[0]=s.getNarration();
 }
 if(s.getHit()!=null&&s.getSound())play(cues.getOrDefault(s.getHit(),pop));
 }});
 f.addWindowFocusListener(new java.awt.event.WindowAdapter(){public void windowLostFocus(java.awt.event.WindowEvent e){g.pause(); for(var story:stories)if(story!=null)story.stop();}});
 f.setVisible(true);
 long[] last={System.nanoTime()};
 new javax.swing.Timer(17,e->{
 long now=System.nanoTime();
 Screen before=g.getScreen();
 g.tick((now-last[0])*1e-9f);last[0]=now;
 if(s.getSound() && before!=Screen.WON && g.getScreen()==Screen.WON)play(win);
 if(reward!=null){
    if(g.getBonus()<=0){if(reward.isRunning())reward.stop();}
    else if(g.getScreen()!=Screen.PLAY || !s.getMusic()){if(reward.isRunning())reward.stop();}
    else if(!reward.isRunning() && g.getBonus()>.12f){
        reward.setMicrosecondPosition((long)((5-g.getBonus())*1000000));
        reward.start();
    }
 }
 if(g.getScreen()!=Screen.PLAY || !s.getSound() || !f.isFocused())
     for(var cue:cues.values())if(cue!=null && cue.isRunning())cue.stop();
 if(bg!=null){
 boolean on=g.getBonus()<=0 && g.getScreen()!=Screen.GUIDE && f.isFocused() && s.getMusic() && g.getScreen()!=Screen.PAUSE && g.getScreen()!=Screen.WON && g.getScreen()!=Screen.LOST;
 if(on&&!bg.isRunning())bg.loop(-1); else if(!on&&bg.isRunning())bg.stop();
 }
 s.draw(c);
 b.getPixels(pixels,0,w,0,0,w,h);panel.repaint();
 }).start();
 });
 }
 static javax.sound.sampled.Clip clip(String name){
 return clip(new File(".cache/audio/"+name+".wav"));
 }
 static javax.sound.sampled.Clip clip(File file){
 try(var in=javax.sound.sampled.AudioSystem.getAudioInputStream(file)){
 var out=javax.sound.sampled.AudioSystem.getClip();out.open(in);return out;
 }catch(Exception ex){return null;}
 }
 static void play(javax.sound.sampled.Clip c){if(c!=null){c.stop();c.setFramePosition(0);c.start();}}
}
