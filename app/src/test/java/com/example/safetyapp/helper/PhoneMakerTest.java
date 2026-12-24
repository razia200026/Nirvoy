package com.example.safetyapp.helper;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.provider.Settings;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowBuild;

import java.util.Arrays;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, application = Application.class)
public class PhoneMakerTest {

    private final Application app = RuntimeEnvironment.getApplication();

    @Test
    public void phonesAreCalledWhatTheirOwnersCallThem() {
        assertEquals("Redmi", makerOf("Redmi", "Xiaomi").name);
        assertEquals("vivo", makerOf("vivo", "vivo").name);
        assertEquals("the brand is unknown, its maker is not", "OPPO", makerOf("unknown", "OPPO").name);
        assertNull("needs nothing special", makerOf("google", "Google"));
    }

    @Test
    public void everyKnownPhoneHasStepsWithTexts() {
        for (String brand : Arrays.asList("xiaomi", "redmi", "poco", "samsung", "huawei", "honor", "oppo", "realme",
                "oneplus", "vivo", "iqoo", "tecno", "infinix", "itel", "asus")) {
            PhoneMaker maker = makerOf(brand, "");
            assertFalse(brand, maker.steps.isEmpty());
            for (PhoneMaker.Step step : maker.steps) {
                assertFalse(brand, app.getString(step.title).isEmpty());
                assertFalse(brand, app.getString(step.text).isEmpty());
            }
        }
    }

    @Test
    public void thePageOfTheMakerIsOpenedIfItExists() {
        shadowOf(app).checkActivities(true);
        ComponentName page = new ComponentName("com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity");
        shadowOf(app.getPackageManager()).addActivityIfNotPresent(page);
        PhoneMaker.open(Robolectric.buildActivity(Activity.class).create().get(), makerOf("xiaomi", "").steps.get(0));
        assertEquals(page, shadowOf(app).getNextStartedActivity().getComponent());
    }

    @Test
    public void otherwiseThePageOfTheAppIsOpened() throws Exception {
        shadowOf(app).checkActivities(true);
        ComponentName settings = new ComponentName("com.android.settings", "com.android.settings.AppInfo");
        shadowOf(app.getPackageManager()).addActivityIfNotPresent(settings);
        IntentFilter filter = new IntentFilter(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        filter.addDataScheme("package");
        shadowOf(app.getPackageManager()).addIntentFilterForActivity(settings, filter);
        PhoneMaker.open(Robolectric.buildActivity(Activity.class).create().get(), makerOf("tecno", "").steps.get(0));
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                shadowOf(app).getNextStartedActivity().getAction());
    }

    @Test
    public void whatTheUserSaysIsRemembered() {
        assertFalse(PhoneMaker.isDone(app));
        PhoneMaker.setDone(app, true);
        assertTrue(PhoneMaker.isDone(app));
    }

    private static PhoneMaker makerOf(String brand, String manufacturer) {
        ShadowBuild.setBrand(brand);
        ShadowBuild.setManufacturer(manufacturer);
        return PhoneMaker.ofThisPhone();
    }
}
