package com.example.safetyapp;

import android.os.Bundle;

import androidx.annotation.Nullable;

import com.example.safetyapp.ui.Insets;
import com.example.safetyapp.ui.Screen;
import com.google.android.material.appbar.MaterialToolbar;

/** Shows one {@link Screen} below a title and a back arrow. */
public class ScreenActivity extends BaseActivity {

    public static final String EXTRA_SCREEN = "screen";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_screen);
        Insets.pad(findViewById(R.id.screen_root));
        Screen screen = Screen.valueOf(getIntent().getStringExtra(EXTRA_SCREEN));
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(screen.title);
        toolbar.setNavigationOnClickListener(v -> finish());
        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .add(R.id.screen_content, screen.content, null).commit();
        }
    }
}
