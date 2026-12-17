package com.example.nativegamemaker;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private GameSurfaceView gameView;
    private boolean is3DMode = false;
    private boolean isPlayMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0F172A"));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(12, 12, 12, 12);
        topBar.setBackgroundColor(Color.parseColor("#1E293B"));

        Button btn2D = new Button(this);
        btn2D.setText("2D");
        btn2D.setOnClickListener(v -> {
            is3DMode = false;
            gameView.setMode3D(false);
        });

        Button btn3D = new Button(this);
        btn3D.setText("3D");
        btn3D.setOnClickListener(v -> {
            is3DMode = true;
            gameView.setMode3D(true);
        });

        Button btnAdd = new Button(this);
        btnAdd.setText("+ วัตถุ");
        btnAdd.setOnClickListener(v -> gameView.addEntity());

        Button btnPlay = new Button(this);
        btnPlay.setText("เล่น");
        btnPlay.setOnClickListener(v -> {
            isPlayMode = !isPlayMode;
            btnPlay.setText(isPlayMode ? "หยุด" : "เล่น");
            gameView.setPlaying(isPlayMode);
        });

        topBar.addView(btn2D);
        topBar.addView(btn3D);
        topBar.addView(btnAdd);
        topBar.addView(btnPlay);

        FrameLayout stageContainer = new FrameLayout(this);
        LinearLayout.LayoutParams stageParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        stageContainer.setLayoutParams(stageParams);

        gameView = new GameSurfaceView(this);
        stageContainer.addView(gameView);

        LinearLayout dpad = new LinearLayout(this);
        dpad.setOrientation(LinearLayout.HORIZONTAL);
        dpad.setGravity(Gravity.CENTER);
        dpad.setPadding(8, 8, 8, 16);
        dpad.setBackgroundColor(Color.parseColor("#1E293B"));

        Button btnLeft = new Button(this);
        btnLeft.setText("◀");
        btnLeft.setOnClickListener(v -> gameView.movePlayer(-24f, 0f));

        Button btnUp = new Button(this);
        btnUp.setText("▲");
        btnUp.setOnClickListener(v -> gameView.movePlayer(0f, -24f));

        Button btnDown = new Button(this);
        btnDown.setText("▼");
        btnDown.setOnClickListener(v -> gameView.movePlayer(0f, 24f));

        Button btnRight = new Button(this);
        btnRight.setText("▶");
        btnRight.setOnClickListener(v -> gameView.movePlayer(24f, 0f));

        dpad.addView(btnLeft);
        dpad.addView(btnUp);
        dpad.addView(btnDown);
        dpad.addView(btnRight);

        root.addView(topBar);
        root.addView(stageContainer);
        root.addView(dpad);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gameView != null) gameView.resumeLoop();
    }

    @Override
    protected void onPause() {
        if (gameView != null) gameView.pauseLoop();
        super.onPause();
    }
}
