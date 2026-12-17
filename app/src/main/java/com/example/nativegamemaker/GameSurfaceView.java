package com.example.nativegamemaker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GameSurfaceView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    public interface HudListener {
        void onHudUpdate(int score, int lives, boolean mode3D);
    }

    private static class Bullet {
        float x, y, vy;
        Bullet(float x, float y, float vy) {
            this.x = x; this.y = y; this.vy = vy;
        }
    }

    private static class Enemy {
        float x, y, size, speed;
        Enemy(float x, float y, float size, float speed) {
            this.x = x; this.y = y; this.size = size; this.speed = speed;
        }
    }

    private static class Box3D {
        float x, y, z, size, angle;
        int color;
        Box3D(float x, float y, float z, float size, int color) {
            this.x = x; this.y = y; this.z = z; this.size = size; this.color = color;
        }
    }

    private final HudListener hudListener;
    private Thread renderThread;
    private volatile boolean running = false;
    private boolean mode3D = false;
    private boolean playing = false;

    // ค่าที่ปรับผ่านสคริปต์ได้
    private float playerSpeed = 28f;
    private float enemyBaseSpeed = 5f;
    private int playerColor = Color.parseColor("#38BDF8");
    private int bulletColor = Color.parseColor("#FDE047");
    private int enemyColor = Color.parseColor("#F43F5E");

    // สถานะเกม
    private float playerX = 200f;
    private float playerY = 600f;
    private final float playerSize = 64f;
    private int score = 0;
    private int lives = 3;
    private int frameCount = 0;
    private boolean gameOver = false;

    private final List<Bullet> bullets = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Box3D> boxes3D = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();

    public GameSurfaceView(Context context, HudListener hudListener) {
        super(context);
        this.hudListener = hudListener;
        getHolder().addCallback(this);
        init3D();
    }

    private void init3D() {
        boxes3D.clear();
        boxes3D.add(new Box3D(0f, 0f, 6f, 1.4f, playerColor));
        boxes3D.add(new Box3D(2.2f, -0.5f, 8f, 1.1f, enemyColor));
    }

    public void setMode3D(boolean enabled) {
        this.mode3D = enabled;
        notifyHud();
    }

    public void setPlaying(boolean enabled) {
        this.playing = enabled;
        if (enabled && gameOver) {
            resetGame();
            this.playing = true;
        }
        notifyHud();
    }

    public void resetGame() {
        score = 0;
        lives = 3;
        gameOver = false;
        bullets.clear();
        enemies.clear();
        if (getWidth() > 0 && getHeight() > 0) {
            playerX = (getWidth() - playerSize) / 2f;
            playerY = getHeight() - playerSize - 60f;
        }
        notifyHud();
    }

    public void movePlayer(int dx, int dy) {
        if (!mode3D) {
            playerX = Math.max(0f, Math.min(Math.max(0f, getWidth() - playerSize), playerX + dx * playerSpeed));
            playerY = Math.max(0f, Math.min(Math.max(0f, getHeight() - playerSize), playerY + dy * playerSpeed));
        } else if (!boxes3D.isEmpty()) {
            Box3D b = boxes3D.get(0);
            b.x += dx * 0.3f;
            b.y += dy * 0.3f;
        }
    }

    public void fireBullet() {
        if (mode3D) return;
        synchronized (bullets) {
            bullets.add(new Bullet(playerX + playerSize / 2f, playerY, -18f));
        }
    }

    public String runScript(String scriptText) {
        int applied = 0;
        String[] lines = scriptText.split("\r?\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("//") || line.startsWith("#")) continue;
            if (!line.contains("=")) continue;
            String[] parts = line.split("=", 2);
            String key = parts[0].trim().toLowerCase();
            String val = parts[1].trim();
            try {
                switch (key) {
                    case "speed":
                        playerSpeed = Math.max(5f, Math.min(100f, Float.parseFloat(val)));
                        applied++;
                        break;
                    case "enemyspeed":
                        enemyBaseSpeed = Math.max(1f, Math.min(25f, Float.parseFloat(val)));
                        applied++;
                        break;
                    case "playercolor":
                        playerColor = Color.parseColor(val);
                        if (!boxes3D.isEmpty()) boxes3D.get(0).color = playerColor;
                        applied++;
                        break;
                    case "bulletcolor":
                        bulletColor = Color.parseColor(val);
                        applied++;
                        break;
                    case "enemycolor":
                        enemyColor = Color.parseColor(val);
                        if (boxes3D.size() > 1) boxes3D.get(1).color = enemyColor;
                        applied++;
                        break;
                    case "spawnenemy":
                        int count = Math.max(1, Math.min(10, Integer.parseInt(val)));
                        for (int i = 0; i < count; i++) spawnEnemy();
                        applied++;
                        break;
                    case "addscore":
                        score += Integer.parseInt(val);
                        applied++;
                        break;
                }
            } catch (Exception ignored) {
            }
        }
        notifyHud();
        return "รันสคริปต์สำเร็จ (" + applied + " คำสั่ง)";
    }

    private void spawnEnemy() {
        float size = 54f;
        float maxW = Math.max(size + 20f, getWidth() - size);
        float ex = random.nextFloat() * (maxW - 10f) + 5f;
        synchronized (enemies) {
            enemies.add(new Enemy(ex, -size, size, enemyBaseSpeed + random.nextFloat() * 3f));
        }
    }

    private void notifyHud() {
        if (hudListener != null) hudListener.onHudUpdate(score, lives, mode3D);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!mode3D && (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE)) {
            playerX = Math.max(0f, Math.min(Math.max(0f, getWidth() - playerSize), event.getX() - playerSize / 2f));
            playerY = Math.max(0f, Math.min(Math.max(0f, getHeight() - playerSize), event.getY() - playerSize / 2f));
        }
        return true;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (getWidth() > 0 && getHeight() > 0) {
            playerX = (getWidth() - playerSize) / 2f;
            playerY = getHeight() - playerSize - 60f;
        }
        resumeLoop();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        pauseLoop();
    }

    public void resumeLoop() {
        if (running) return;
        running = true;
        renderThread = new Thread(this);
        renderThread.start();
    }

    public void pauseLoop() {
        running = false;
        if (renderThread != null) {
            try { renderThread.join(500); } catch (InterruptedException ignored) {}
            renderThread = null;
        }
    }

    @Override
    public void run() {
        while (running) {
            Canvas canvas = null;
            try {
                canvas = getHolder().lockCanvas();
                if (canvas != null) {
                    updateLogic();
                    drawScene(canvas);
                }
            } finally {
                if (canvas != null) getHolder().unlockCanvasAndPost(canvas);
            }
            try { Thread.sleep(16); } catch (InterruptedException ignored) {}
        }
    }

    private void updateLogic() {
        if (mode3D) {
            for (Box3D b : boxes3D) b.angle += playing ? 0.05f : 0.015f;
            return;
        }
        if (!playing || gameOver) return;

        frameCount++;
        if (frameCount % 45 == 0) spawnEnemy();

        synchronized (bullets) {
            Iterator<Bullet> bit = bullets.iterator();
            while (bit.hasNext()) {
                Bullet b = bit.next();
                b.y += b.vy;
                if (b.y < -30f) bit.remove();
            }
        }

        boolean hudChanged = false;
        synchronized (enemies) {
            Iterator<Enemy> eit = enemies.iterator();
            while (eit.hasNext()) {
                Enemy e = eit.next();
                e.y += e.speed;

                // เช็กชนกระสุน
                boolean hit = false;
                synchronized (bullets) {
                    Iterator<Bullet> bit = bullets.iterator();
                    while (bit.hasNext()) {
                        Bullet b = bit.next();
                        if (b.x >= e.x && b.x <= e.x + e.size && b.y >= e.y && b.y <= e.y + e.size) {
                            bit.remove();
                            hit = true;
                            score += 10;
                            hudChanged = true;
                            break;
                        }
                    }
                }
                if (hit) {
                    eit.remove();
                    continue;
                }

                // เช็กชนผู้เล่นหรือหลุดจอ
                if (e.y + e.size >= playerY && e.y <= playerY + playerSize &&
                        e.x + e.size >= playerX && e.x <= playerX + playerSize) {
                    eit.remove();
                    lives--;
                    hudChanged = true;
                    if (lives <= 0) gameOver = true;
                } else if (e.y > getHeight()) {
                    eit.remove();
                }
            }
        }
        if (hudChanged) notifyHud();
    }

    private void drawScene(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#0B1324"));
        int w = getWidth();
        int h = getHeight();

        // เส้นตาราง
        paint.setColor(Color.parseColor("#1E293B"));
        paint.setStrokeWidth(2f);
        for (int gx = 0; gx < w; gx += 48) canvas.drawLine(gx, 0, gx, h, paint);
        for (int gy = 0; gy < h; gy += 48) canvas.drawLine(0, gy, w, gy, paint);

        if (!mode3D) {
            // วาดผู้เล่น
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(playerColor);
            canvas.drawRect(playerX, playerY, playerX + playerSize, playerY + playerSize, paint);

            // วาดกระสุน
            paint.setColor(bulletColor);
            synchronized (bullets) {
                for (Bullet b : bullets) {
                    canvas.drawCircle(b.x, b.y, 10f, paint);
                }
            }

            // วาดศัตรู
            paint.setColor(enemyColor);
            synchronized (enemies) {
                for (Enemy e : enemies) {
                    canvas.drawRect(e.x, e.y, e.x + e.size, e.y + e.size, paint);
                }
            }

            if (gameOver) {
                paint.setColor(Color.WHITE);
                paint.setTextSize(64f);
                paint.setTextAlign(Paint.Align.CENTER);
                canvas.drawText("GAME OVER", w / 2f, h / 2f, paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
        } else {
            float cx = w / 2f, cy = h / 2f, fov = Math.min(w, h) * 0.7f;
            for (Box3D b : boxes3D) {
                float scale = fov / Math.max(1.5f, b.z);
                float half = (b.size * 0.5f) * scale;
                float sx = cx + b.x * scale;
                float sy = cy + b.y * scale;
                canvas.save();
                canvas.translate(sx, sy);
                canvas.rotate((float) Math.toDegrees(b.angle));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(b.color);
                canvas.drawRect(-half, -half, half, half, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setColor(Color.WHITE);
                paint.setStrokeWidth(3f);
                canvas.drawRect(-half, -half, half, half, paint);
                canvas.restore();
            }
        }
    }
}
