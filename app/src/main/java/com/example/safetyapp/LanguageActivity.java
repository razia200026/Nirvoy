package com.example.safetyapp;

import android.content.Context;

import androidx.appcompat.app.AppCompatActivity;

import com.example.safetyapp.helper.AppLanguage;

/** A screen that is in one language as a whole. */
public abstract class LanguageActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLanguage.orEnglish(base));
    }
}
