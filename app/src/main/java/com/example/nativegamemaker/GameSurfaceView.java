package com.example.nativegamemaker;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GameSurfaceView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    private static class Entity2D {
        float x, y, size;
        int color;
        boolean isPlayer;

        Entity2D(float x, float y, float size, int color, boolean isPlayer) {
            this.x = x;
            this.y = y;
            this.size = size;
            this.color = color;
            this.isPlayer = isPlayer;
        }
    }

    private static class Box3D {
        float x, y, z, size, angle;
        int color;

        Box3D(float x, float y, float z, float size, int color) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
            this.color = color;
            this.angle = 0f;
        }
    }

    private Thread renderThread;
    private volatile boolean running = false;
    private boolean mode3D = false;
    private boolean playing = false;
    private float selectedX = 120f;
    private float selectedY = 160f;
    private int selectedIndex = 0;

    private final List<Entity2D> entities2D = new ArrayList<>();
    private final List<Box3D> boxes3D = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();

    private final int[] colors = {
            Color.parseColor("#38BDF8"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#10B981"),
            Color.parseColor("#F43F5E"),
            Color.parseColor("#A78BFA")
    };

    public GameSurfaceView(Context context) {
        super(context);
        getHolder().addCallback(this);
        initDefaultScene();
    }

    private void initDefaultScene() {
        entities2D.clear();
        entities2D.add(new Entity2D(120f, 160f, 56f, colors[0], true));
        entities2D.add(new Entity2D(260f, 260f, 64f, colors[1], false));

        boxes3D.clear();
        boxes3D.add(new Box3D(0f, 0f, 6f, 1.4f, colors[0]));
        boxes3D.add(new Box3D(2.2f, -0.5f, 8f, 1.1f, colors[1]));
    }

    public void setMode3D(boolean enabled) {
        this.mode3D = enabled;
    }

    public void setPlaying(boolean enabled) {
        this.playing = enabled;
    }

    public void addEntity() {
        int col = colors[random.nextInt(colors.length)];
        if (!mode3D) {
            float maxX = Math.max(100f, getWidth() - 90f);
            float maxY = Math.max(100f, getHeight() - 90f);
            float nx = 40f + random.nextFloat() * (maxX - 40f);
            float ny = 40f + random.nextFloat() * (maxY - 40f);
            entities2D.add(new Entity2D(nx, ny, 54f, col, false));
            selectedIndex = entities2D.size() - 1;
        } else {
            float bx = (random.nextFloat() - 0.5f) * 5f;
            float by = (random.nextFloat() - 0.5f) * 3f;
            float bz = 5f + random.nextFloat() * 5f;
            boxes3D.add(new Box3D(bx, by, bz, 1.2f, col));
            selectedIndex = boxes3D.size() - 1;
        }
    }

    public void movePlayer(float dx, float dy) {
        if (!mode3D) {
            int idx = playing ? 0 : Math.min(selectedIndex, Math.max(0, entities2D.size() - 1));
            if (!entities2D.isEmpty()) {
                Entity2D target = entities2D.get(idx);
                target.x = Math.max(0f, Math.min(Math.max(0f, getWidth() - target.size), target.x + dx));
                target.y = Math.max(0f, Math.min(Math.max(0f, getHeight() - target.size), target.y + dy));
            }
        } else {
            int idx = Math.min(selectedIndex, Math.max(0, boxes3D.size() - 1));
            if (!boxes3D.isEmpty()) {
                Box3D b = boxes3D.get(idx);
                b.x += dx * 0.02f;
                b.y -= dy * 0.02f;
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN || event.getAction() == MotionEvent.ACTION_MOVE) {
            if (!mode3D && !playing && !entities2D.isEmpty()) {
                selectedX = event.getX();
                selectedY = event.getY();
                for (int i = entities2D.size() - 1; i >= 0; i--) {
                    Entity2D e = entities2D.get(i);
                    if (selectedX >= e.x - 20f && selectedX <= e.x + e.size + 20f &&
                            selectedY >= e.y - 20f && selectedY <= e.y + e.size + 20f) {
                        selectedIndex = i;
                        e.x = Math.max(0f, Math.min(Math.max(0f, getWidth() - e.size), selectedX - e.size / 2f));
                        e.y = Math.max(0f, Math.min(Math.max(0f, getHeight() - e.size), selectedY - e.size / 2f));
                        break;
                    }
                }
            }
        }
        return true;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        resumeLoop();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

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
            try {
                renderThread.join(500);
            } catch (InterruptedException ignored) {
            }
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
                if (canvas != null) {
                    getHolder().unlockCanvasAndPost(canvas);
                }
            }
            try {
                Thread.sleep(16);
            } catch (InterruptedException ignored) {
            }
        }
    }

    private void updateLogic() {
        if (mode3D) {
            for (Box3D b : boxes3D) {
                b.angle += playing ? 0.05f : 0.015f;
            }
        }
    }

    private void drawScene(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#0B1324"));
        int w = getWidth();
        int h = getHeight();

        paint.setColor(Color.parseColor("#1E293B"));
        paint.setStrokeWidth(2f);
        for (int gx = 0; gx < w; gx += 48) {
            canvas.drawLine(gx, 0, gx, h, paint);
        }
        for (int gy = 0; gy < h; gy += 48) {
            canvas.drawLine(0, gy, w, gy, paint);
        }

        if (!mode3D) {
            for (int i = 0; i < entities2D.size(); i++) {
                Entity2D e = entities2D.get(i);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(e.color);
                canvas.drawRect(e.x, e.y, e.x + e.size, e.y + e.size, paint);

                if (i == selectedIndex && !playing) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setColor(Color.WHITE);
                    paint.setStrokeWidth(3f);
                    canvas.drawRect(e.x - 4f, e.y - 4f, e.x + e.size + 4f, e.y + e.size + 4f, paint);
                }
            }
        } else {
            float cx = w / 2f;
            float cy = h / 2f;
            float fov = Math.min(w, h) * 0.7f;

            for (int i = 0; i < boxes3D.size(); i++) {
                Box3D b = boxes3D.get(i);
                float zSafe = Math.max(1.5f, b.z);
                float scale = fov / zSafe;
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
                paint.setColor(i == selectedIndex ? Color.WHITE : Color.parseColor("#E2E8F0"));
                paint.setStrokeWidth(i == selectedIndex ? 4f : 2f);
                canvas.drawRect(-half, -half, half, half, paint);

                canvas.restore();
            }
        }
    }
}
