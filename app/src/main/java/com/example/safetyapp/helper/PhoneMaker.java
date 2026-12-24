package com.example.safetyapp.helper;

import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.annotation.Nullable;

import com.example.safetyapp.R;
import com.example.safetyapp.sos.SosService;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Phones of some makers close apps in the background, whatever Android itself allows. Only the user can
 * prevent that, in settings that differ from maker to maker and that no app can read.
 */
public final class PhoneMaker {

    /** One setting to change, and the pages it may be on. */
    public static final class Step {
        public final int title;
        public final int text;
        private final Intent[] pages;

        private Step(int title, int text, Intent... pages) {
            this.title = title;
            this.text = text;
            this.pages = pages;
        }
    }

    private static final String DONE = "phone_guide_done";
    private static final Step LOCK = new Step(R.string.guide_lock, R.string.guide_lock_text);

    /** As people know it, such as "Redmi". */
    public final String name;
    public final List<Step> steps;

    private PhoneMaker(String name, Step... steps) {
        this.name = name;
        this.steps = Arrays.asList(steps);
    }

    /** Null if this phone needs nothing special, as far as is known. */
    @Nullable
    public static PhoneMaker ofThisPhone() {
        PhoneMaker byBrand = of(Build.BRAND);
        return byBrand != null ? byBrand : of(Build.MANUFACTURER);
    }

    @Nullable
    private static PhoneMaker of(String brand) {
        switch (brand.toLowerCase(Locale.US).split(" ")[0]) {
            case "xiaomi":
                return xiaomi("Xiaomi");
            case "redmi":
                return xiaomi("Redmi");
            case "poco":
                return xiaomi("POCO");
            case "samsung":
                return new PhoneMaker("Samsung", new Step(R.string.guide_samsung_sleep, R.string.guide_samsung_sleep_text,
                        page("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"),
                        page("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"),
                        new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)));
            case "huawei":
                return huawei("Huawei", "com.huawei.systemmanager");
            case "honor":
                return huawei("Honor", "com.hihonor.systemmanager");
            case "oppo":
                return oppo("OPPO");
            case "realme":
                return oppo("realme");
            case "oneplus":
                return oppo("OnePlus");
            case "vivo":
                return vivo("vivo");
            case "iqoo":
                return vivo("iQOO");
            case "tecno":
                return tecno("TECNO");
            case "infinix":
                return tecno("Infinix");
            case "itel":
                return tecno("itel");
            case "asus":
                return new PhoneMaker("ASUS", new Step(R.string.guide_autostart, R.string.guide_asus_autostart,
                        page("com.asus.mobilemanager", "com.asus.mobilemanager.autostart.AutoStartActivity"),
                        page("com.asus.mobilemanager", "com.asus.mobilemanager.entry.FunctionActivity")));
            default:
                return null;
        }
    }

    private static PhoneMaker xiaomi(String name) {
        return new PhoneMaker(name,
                new Step(R.string.guide_autostart, R.string.guide_xiaomi_autostart,
                        page("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
                new Step(R.string.guide_xiaomi_screen, R.string.guide_xiaomi_screen_text,
                        new Intent("miui.intent.action.APP_PERM_EDITOR")), LOCK);
    }

    private static PhoneMaker huawei(String name, String manager) {
        return new PhoneMaker(name, new Step(R.string.guide_huawei_launch, R.string.guide_huawei_launch_text,
                page(manager, manager + ".startupmgr.ui.StartupNormalAppListActivity"),
                page(manager, manager + ".appcontrol.activity.StartupAppControlActivity"),
                page(manager, manager + ".optimize.process.ProtectActivity")));
    }

    private static PhoneMaker oppo(String name) {
        return new PhoneMaker(name, new Step(R.string.guide_oppo_battery, R.string.guide_oppo_battery_text), LOCK);
    }

    private static PhoneMaker vivo(String name) {
        return new PhoneMaker(name,
                new Step(R.string.guide_autostart, R.string.guide_vivo_autostart,
                        page("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                        page("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")),
                new Step(R.string.guide_vivo_battery, R.string.guide_vivo_battery_text,
                        new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)), LOCK);
    }

    private static PhoneMaker tecno(String name) {
        return new PhoneMaker(name, new Step(R.string.guide_autostart, R.string.guide_tecno_autostart,
                page("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity")), LOCK);
    }

    private static Intent page(String app, String screen) {
        return new Intent().setComponent(new ComponentName(app, screen));
    }

    /** Whether there is a page to open. Locking an app only works by hand. */
    public static boolean hasPage(Step step) {
        return step != LOCK;
    }

    /** Opens the first page that exists on this phone, or else Android's page about this app. */
    public static void open(Context context, Step step) {
        for (Intent page : step.pages) {
            try {
                context.startActivity(new Intent(page).putExtra("extra_pkgname", context.getPackageName())); // For Xiaomi
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
                // The page is somewhere else in this version.
            }
        }
        context.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.getPackageName(), null)));
    }

    /** The user says that all of this has been set. */
    public static boolean isDone(Context context) {
        return context.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE).getBoolean(DONE, false);
    }

    public static void setDone(Context context, boolean isDone) {
        context.getSharedPreferences(SosService.THIS_PHONE, Context.MODE_PRIVATE)
                .edit().putBoolean(DONE, isDone).apply();
    }
}
