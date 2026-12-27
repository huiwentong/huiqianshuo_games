import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import com.android.ide.common.rendering.api.ILayoutLog;
import com.android.layoutlib.bridge.Bridge;
import dev.local.games.gbrick.*;
import java.io.*;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import kotlin.Unit;

// Renders the real board with Android Studio's desktop Canvas implementation.
final class CheckCandy {
    static final String RES = "src/main/res/drawable-nodpi/brick_candy_";
    static Bitmap board, atlas, clouds, frames;
    final CandyScene scene;
    final int w, h;
    final float scale;

    CheckCandy(int w, int h) {
        this.w = w;
        this.h = h;
        scale = Math.min(w / 360f, h / 640f);
        scene = new CandyScene(board, atlas, clouds, frames, new Arcade(1, false), 1, new int[21], new int[21]);
    }

    Touch tap(float x, float y) {
        return scene.tap(w/2f + (x-180)*scale, h/2f + (y-320)*scale);
    }

    void save(String name) throws IOException {
        Bitmap output = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        scene.draw(new Canvas(output), w, h);
        try (FileOutputStream out = new FileOutputStream("build/preview/" + w + "-" + name + ".png")) {
            if (!output.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IOException(name);
        }
        output.recycle();
    }

    void checkScreens() throws IOException {
        EnumSet<Cue> heard = EnumSet.noneOf(Cue.class);
        scene.setSound(cue -> {
            assert scene.getGame().getStage() != Stage.PAUSED;
            heard.add(cue);
            return Unit.INSTANCE;
        });
        save("ready");
        tap(245,500);
        save("guide");
        assert scene.closePanel();
        tap(180,440);
        Arcade game = scene.getGame();
        assert game.getStage() == Stage.RUNNING;
        for (int i=0; i<24; i++) scene.advance(1/60f);
        save("play");
        tap(316,48);
        assert game.getStage() == Stage.PAUSED;
        save("pause");
        int beforePause = heard.size();
        scene.advance(1f);
        assert heard.size() == beforePause;
        tap(180,390);
        assert game.getStage() == Stage.RUNNING;
        boolean gotDrop = false;
        boolean gotCombo = false;
        for (int i=0; i<18000 && game.getStage() == Stage.RUNNING; i++) {
            assert tap(game.getX()+(float)Math.sin(i*.15f)*21,520) == Touch.DRAG;
            scene.advance(1/60f);
            if (!gotDrop && game.getDrops().stream().anyMatch(drop -> drop.getY()>360)) {
                save("pickup");
                gotDrop = true;
            }
            if (!gotCombo && game.getStage() == Stage.RUNNING && game.getCombo() >= 2) {
                save("combo");
                gotCombo = true;
            }
        }
        assert game.getStage() == Stage.WON;
        assert scene.getStars()[1] == game.getStars();
        assert scene.getBest()[1] == game.getScore();
        assert scene.getUnlocked() == 2;
        save("won");
        scene.setUnlocked(15);
        tap(180,390);
        assert scene.getGame().getLevel() == 2;
        save("stars");
        tap(316,48);
        save("levels");
        tap(68,446);
        assert scene.getGame().getLevel() == 2;
        tap(292,382);
        assert scene.getGame().getLevel() == 15;
        save("crown");
        tap(112,503);
        tap(180,445);
        assert scene.getGame().getVx() < 0;
        scene.getGame().setShield(true);
        scene.getGame().setWide(12f);
        scene.getGame().setFire(6f);
        for (int i=0; i<35; i++) scene.advance(1/60f);
        save("effects");
        for (Gift gift : Gift.values()) {
            scene.getGame().getDrops().add(new Drop(gift, 72 + 72*gift.ordinal(), 362));
        }
        save("rewards");
        scene.getGame().getDrops().clear();
        Arcade round = scene.getGame();
        round.setLives(2);
        round.setX(32f);
        round.setY(556f);
        round.setVx(0f);
        round.setVy(round.getSpeed());
        scene.advance(.2f);
        assert !round.getShield() && heard.contains(Cue.SHIELD) && round.getLives()==2;
        round.setX(32f);
        round.setY(556f);
        round.setVx(0f);
        round.setVy(round.getSpeed());
        scene.advance(.2f);
        assert heard.contains(Cue.MISS) && round.getStage() == Stage.READY;
        tap(180,445);
        round.setX(32f);
        round.setY(556f);
        round.setVx(0f);
        round.setVy(round.getSpeed());
        scene.advance(.2f);
        assert round.getStage() == Stage.LOST;
        save("lost");
        tap(180,390);
        assert scene.getGame() != round && scene.getGame().getLives() == 3;
        scene.setUnlocked(20);
        tap(316,48);
        tap(292,446);
        Arcade last = scene.getGame();
        assert last.getLevel() == 20;
        save("last");
        tap(180,445);
        for (int i=0; i<18000 && last.getStage() == Stage.RUNNING; i++) {
            scene.drag(w/2f + (last.getX() + (float)Math.sin(i*.15f)*21 - 180)*scale);
            scene.advance(1/60f);
            if (i == 32) save("final-play");
            if (i == 530) save("final-rally");
        }
        assert last.getStage() == Stage.WON && scene.getUnlocked() == 20;
        tap(180,390);
        tap(68,254);
        assert scene.getGame().getLevel() == 1;
        assert scene.getBest()[1] == game.getScore();
        assert heard.equals(EnumSet.allOf(Cue.class)) : heard;
        System.out.println("PASS " + w + "x" + h + " " + heard);
    }

    // Capture actual 60 Hz play through the same input and Canvas path as the
    // screen tests. Only the desktop player steers the paddle.
    private final List<String> inputs = new ArrayList<>();
    private final StringBuilder filters = new StringBuilder();
    private int frame, count;

    private Unit cue(Cue cue) {
        inputs.addAll(List.of("-i", "src/main/res/raw/brick_" + cue.getClip() + ".wav"));
        int index = count++ + 2;
        filters.append("[").append(index).append(":a]asetrate=")
            .append(Math.round(24000*cue.getRate())).append(",aresample=44100,")
            .append("aformat=channel_layouts=stereo,volume=").append(cue.getGain())
            .append(",adelay=").append(Math.round(frame*1000/60f)).append(":all=1[s").append(index).append("];");
        return Unit.INSTANCE;
    }

    private void mixAudio() throws Exception {
        List<String> cmd = new ArrayList<>(List.of("ffmpeg","-loglevel","error","-y",
            "-i","build/preview/brick-silent.mp4","-i","src/main/res/raw/brick_clouds.ogg"));
        cmd.addAll(inputs);
        filters.append("[1:a]volume=").append(Cue.MUSIC_GAIN).append("[music];[music]");
        for (int i=2; i<count+2; i++) filters.append("[s").append(i).append("]");
        filters.append("amix=inputs=").append(count+1)
            .append(":normalize=0,alimiter=limit=0.95:level=0,afade=out:st=19.75:d=0.25[out]");
        cmd.addAll(List.of("-filter_complex",filters.toString(),"-map","0:v","-map","[out]",
            "-c:v","copy","-c:a","aac","-b:a","160k","-t","20","-movflags","+faststart",
            "build/preview/brick-play.mp4"));
        if (new ProcessBuilder(cmd).inheritIO().start().waitFor()!=0) throw new IOException("Audio mixing failed");
    }

    void record() throws Exception {
        Process encoder = new ProcessBuilder("ffmpeg", "-loglevel", "error", "-y",
            "-f", "image2pipe", "-framerate", "30", "-vcodec", "mjpeg", "-i", "pipe:0",
            "-an", "-c:v", "libx264", "-preset", "veryfast", "-crf", "16", "-pix_fmt", "yuv420p",
            "-movflags", "+faststart", "build/preview/brick-silent.mp4")
            .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        Bitmap output = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        try (OutputStream stream = new BufferedOutputStream(encoder.getOutputStream())) {
            for (int n : new int[] {1,20}) {
                scene.setUnlocked(20);
                scene.draw(canvas,w,h);
                if (n == 20) {
                    tap(316,48);
                    tap(292,446);
                }
                assert scene.getGame().getLevel() == n;
                scene.setSound(this::cue);
                for (int i=-60; i<540; i++,frame++) {
                    if (i==0) tap(180,440);
                    if (i>=0) {
                        tap(scene.getGame().getX()+(float)Math.sin(i*.15f)*21,520);
                        scene.advance(1/60f);
                    }
                    if (i%2==0) {
                        scene.draw(canvas,w,h);
                        if (!output.compress(Bitmap.CompressFormat.JPEG, 96, stream)) throw new IOException("frame");
                    }
                }
                scene.setSound(c -> Unit.INSTANCE);
                if (n == 1) {
                    tap(316,48);
                    tap(110,459);
                }
            }
        } finally {
            output.recycle();
        }
        if (encoder.waitFor()!=0) throw new IOException("Video encoding failed");
        mixAudio();
    }

    public static void main(String[] args) throws Exception {
        String d = args[0];
        ILayoutLog log = (ILayoutLog)Proxy.newProxyInstance(CheckCandy.class.getClassLoader(),
            new Class[]{ILayoutLog.class}, (p,m,v) -> {
                if (v!=null) for (Object x:v) if (x instanceof Throwable) ((Throwable)x).printStackTrace();
                return null;
            });
        if (!new Bridge().init(new HashMap<>(), new File(d+"/fonts"), d+"/win/lib64",
                d+"/icu/icudt70l.dat", new String[0], new HashMap<>(), log)) throw new IOException("Layoutlib init");
        Bridge.prepareThread();
        board = BitmapFactory.decodeFile(RES+"board.webp");
        frames = BitmapFactory.decodeFile(RES+"frames.webp");
        clouds = BitmapFactory.decodeFile(RES+"clouds.webp");
        atlas = BitmapFactory.decodeFile(RES+"atlas.webp");
        new CheckCandy(720,1280).checkScreens();
        new CheckCandy(480,1040).checkScreens();
        new CheckCandy(1280,800).checkScreens();
        if (Boolean.getBoolean("brick.record")) new CheckCandy(540,960).record();
        System.exit(0);
    }
}
