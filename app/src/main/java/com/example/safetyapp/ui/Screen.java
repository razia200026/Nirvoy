package com.example.safetyapp.ui;

import android.content.Context;
import android.content.Intent;

import androidx.fragment.app.Fragment;

import com.example.safetyapp.R;
import com.example.safetyapp.ScreenActivity;
import com.example.safetyapp.account.DeleteAccountFragment;

/** The screens that open on top of the tabs. */
public enum Screen {
    SETUP(R.string.setup_title, SetupFragment.class),
    PHONE_GUIDE(R.string.title_guide, PhoneGuideFragment.class),
    MESSAGE(R.string.title_message, MessageFragment.class),
    SHARE_LOCATION(R.string.title_share_location, ShareLocationFragment.class),
    IM_SAFE(R.string.title_im_safe, ImSafeFragment.class),
    NUMBERS(R.string.title_numbers, NumbersFragment.class),
    COUNTRY(R.string.title_country, CountryFragment.class),
    VOICE(R.string.title_voice, VoiceFragment.class),
    LICENSES(R.string.title_licenses, LicensesFragment.class),
    DELETE_ACCOUNT(R.string.title_delete, DeleteAccountFragment.class);

    public final int title;
    public final Class<? extends Fragment> content;

    Screen(int title, Class<? extends Fragment> content) {
        this.title = title;
        this.content = content;
    }

    public Intent intent(Context context) {
        return new Intent(context, ScreenActivity.class).putExtra(ScreenActivity.EXTRA_SCREEN, name())
                .setAction(name()); // Android ignores extras when it compares the intents of two notifications.
    }

    public void open(Context context) {
        context.startActivity(intent(context));
    }
}
