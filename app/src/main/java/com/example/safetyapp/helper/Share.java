package com.example.safetyapp.helper;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import com.example.safetyapp.Contact;
import com.example.safetyapp.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Hands something over to another app. There the user still has to press send. Only an SOS, its end and
 * a test send SMS by themselves: Google Play allows that for emergencies alone.
 */
public final class Share {

    private static final String PRIVACY = "https://nirvoy-app.web.app/privacy";

    private Share() {
    }

    /** Opens the phone's SMS app with the contacts and the text filled in. */
    public static void bySms(Context context, List<Contact> contacts, String text) {
        List<String> numbers = new ArrayList<>();
        for (Contact contact : contacts) numbers.add(contact.getPhone());
        open(context, new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", String.join(";", numbers), null))
                .putExtra("sms_body", text), R.string.share_no_sms_app);
    }

    public static void withAnotherApp(Context context, String text) {
        Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
        context.startActivity(Intent.createChooser(share, null));
    }

    public static void openPage(Context context, String url) {
        open(context, new Intent(Intent.ACTION_VIEW, Uri.parse(url)), R.string.share_no_browser);
    }

    public static void openPrivacyPolicy(Context context) {
        openPage(context, PRIVACY);
    }

    private static void open(Context context, Intent intent, int nothingFound) {
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, nothingFound, Toast.LENGTH_LONG).show();
        }
    }
}
