package com.example.nativegamemaker;

import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private GameSurfaceView gameView;
    private boolean isPlayMode = false;
    private TextView scoreText;

    private String lastScript =
            "speed = 28\n" +
            "fireRate = 3\n" +
            "enemySpeed = 5\n" +
            "playerColor = #38BDF8\n" +
            "bulletColor = #FDE047\n" +
            "enemyColor = #F43F5E\n" +
            "spawnEnemy = 3\n";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0F172A"));

        // แถบปุ่มบน
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(8, 10, 8, 10);
        topBar.setBackgroundColor(Color.parseColor("#1E293B"));

        Button btn2D = makeSmallBtn("2D");
        btn2D.setOnClickListener(v -> gameView.setMode3D(false));

        Button btn3D = makeSmallBtn("3D");
        btn3D.setOnClickListener(v -> gameView.setMode3D(true));

        Button btnScript = makeSmallBtn("สคริปต์");
        btnScript.setOnClickListener(v -> openScriptDialog());

        Button btnPlay = makeSmallBtn("เล่น");
        btnPlay.setOnClickListener(v -> {
            isPlayMode = !isPlayMode;
            btnPlay.setText(isPlayMode ? "หยุด" : "เล่น");
            gameView.setPlaying(isPlayMode);
        });

        Button btnReset = makeSmallBtn("รีเซ็ต");
        btnReset.setOnClickListener(v -> gameView.resetGame());

        topBar.addView(btn2D);
        topBar.addView(btn3D);
        topBar.addView(btnScript);
        topBar.addView(btnPlay);
        topBar.addView(btnReset);

        // แถบคะแนน
        scoreText = new TextView(this);
        scoreText.setText("คะแนน: 0  |  ชีวิต: 3  |  โหมด: 2D");
        scoreText.setTextColor(Color.parseColor("#E2E8F0"));
        scoreText.setBackgroundColor(Color.parseColor("#0F172A"));
        scoreText.setPadding(24, 10, 24, 10);
        scoreText.setTextSize(14f);

        // พื้นที่เกม
        FrameLayout stageContainer = new FrameLayout(this);
        LinearLayout.LayoutParams stageParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        stageContainer.setLayoutParams(stageParams);

        gameView = new GameSurfaceView(this, (score, lives, mode3D) ->
                runOnUiThread(() -> scoreText.setText(
                        "คะแนน: " + score + "  |  ชีวิต: " + lives + "  |  โหมด: " + (mode3D ? "3D" : "2D")
                ))
        );
        stageContainer.addView(gameView);

        // แถบปุ่มควบคุมด้านล่าง (D-pad + ปุ่มยิง)
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(8, 10, 8, 18);
        controls.setBackgroundColor(Color.parseColor("#1E293B"));

        Button btnLeft = makeSmallBtn("◀");
        btnLeft.setOnClickListener(v -> gameView.movePlayer(-1, 0));

        Button btnUp = makeSmallBtn("▲");
        btnUp.setOnClickListener(v -> gameView.movePlayer(0, -1));

        Button btnDown = makeSmallBtn("▼");
        btnDown.setOnClickListener(v -> gameView.movePlayer(0, 1));

        Button btnRight = makeSmallBtn("▶");
        btnRight.setOnClickListener(v -> gameView.movePlayer(1, 0));

        Button btnFire = makeSmallBtn("ยิง!");
        btnFire.setBackgroundColor(Color.parseColor("#E11D48"));
        btnFire.setTextColor(Color.WHITE);
        btnFire.setOnClickListener(v -> gameView.fireBullet());

        controls.addView(btnLeft);
        controls.addView(btnUp);
        controls.addView(btnDown);
        controls.addView(btnRight);
        controls.addView(btnFire);

        root.addView(topBar);
        root.addView(scoreText);
        root.addView(stageContainer);
        root.addView(controls);

        setContentView(root);
    }

    private Button makeSmallBtn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(4, 0, 4, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void openScriptDialog() {
        EditText input = new EditText(this);
        input.setText(lastScript);
        input.setMinLines(8);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setTextColor(Color.WHITE);
        input.setBackgroundColor(Color.parseColor("#0F172A"));
        input.setPadding(24, 24, 24, 24);
        input.setTextSize(13f);

        new AlertDialog.Builder(this)
                .setTitle("เขียนสคริปต์สร้าง/ปรับเกม")
                .setMessage("คำสั่งที่รองรับ: speed, fireRate, enemySpeed, playerColor, bulletColor, enemyColor, spawnEnemy, addScore")
                .setView(input)
                .setPositiveButton("รันสคริปต์", (dialog, which) -> {
                    lastScript = input.getText().toString();
                    String result = gameView.runScript(lastScript);
                    Toast.makeText(this, result, Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("ยกเลิก", null)
                .show();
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
