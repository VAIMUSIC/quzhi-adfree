package io.github.vaimusic.zqxyadfree;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        findViewById(R.id.btn_lsposed).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openApp("org.lsposed.manager", "没有找到 LSPosed 管理器");
            }
        });
        findViewById(R.id.btn_app).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                openApp("com.klcxkj.zqxy", "没有找到趣智校园");
            }
        });
    }

    private void openApp(String pkg, String failMsg) {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i == null) {
                Toast.makeText(this, failMsg, Toast.LENGTH_SHORT).show();
                return;
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable t) {
            Toast.makeText(this, failMsg, Toast.LENGTH_SHORT).show();
        }
    }
}
