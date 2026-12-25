package com.example.safetyapp;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.CameraSelector;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.MediaStoreOutputOptions;
import androidx.camera.video.PendingRecording;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleService;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.common.util.concurrent.ListenableFuture;

import com.example.safetyapp.helper.AppLanguage;
import com.example.safetyapp.voice.VoiceSos;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Records up to 60 seconds of evidence, also with the screen off. The video stays on the phone. */
public class VideoRecordingService extends LifecycleService {

    public enum Status { IDLE, RECORDING, SAVED, FAILED }

    private static final String TAG = "VideoRecordingService";
    private static final String CHANNEL_ID = "VideoRecordingChannel";
    private static final String ACTION_STOP = "stop";
    private static final int NOTIFICATION_ID = 2001;
    private static final int SAVED_NOTIFICATION_ID = 2002;
    private static final int RECORD_DURATION_MS = 60_000;
    /** Time to finish writing the file after the recording has stopped. */
    private static final int FINISH_MS = 5_000;

    private static final MutableLiveData<Status> STATUS = new MutableLiveData<>(Status.IDLE);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ServiceConnection microphone = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
        }
    };
    private PowerManager.WakeLock wakeLock;
    private Recording recording;
    private boolean started;
    private boolean stopping;

    public static LiveData<Status> status() {
        return STATUS;
    }

    /**
     * Call this while one of our screens is visible: Android 14+ refuses the camera otherwise.
     * Returns false if recording cannot start.
     */
    public static boolean start(Context context) {
        if (!isAllowed(context, Manifest.permission.CAMERA)) {
            STATUS.setValue(Status.FAILED);
            return false;
        }
        try {
            // Not startForegroundService: if Android then refused the camera, it would also crash
            // the app, and a running SOS with it.
            context.startService(new Intent(context, VideoRecordingService.class));
            return true;
        } catch (IllegalStateException e) {
            Log.e(TAG, "Not visible, so not allowed to record", e);
            STATUS.setValue(Status.FAILED);
            return false;
        }
    }

    public static void stop(Context context) {
        if (STATUS.getValue() == Status.RECORDING) {
            context.startService(new Intent(context, VideoRecordingService.class).setAction(ACTION_STOP));
        }
    }

    private static boolean isAllowed(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        VoiceSos.lendMicrophone(this, microphone); // Not every phone can use it twice at the same time.
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SafetyApp::VideoRecording");
        wakeLock.acquire(RECORD_DURATION_MS + 30_000);
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        super.onStartCommand(intent, flags, startId);
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            finishRecording();
        } else if (!started) {
            started = true;
            try {
                ServiceCompat.startForeground(this, NOTIFICATION_ID, recordingNotification(), foregroundType());
                STATUS.setValue(Status.RECORDING);
                openCamera();
            } catch (RuntimeException e) {
                fail("Android did not allow the camera", e);
            }
        }
        return START_NOT_STICKY; // Android would restart us in the background, without a camera.
    }

    private int foregroundType() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0;
        int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
        if (isAllowed(this, Manifest.permission.RECORD_AUDIO)) {
            type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
        }
        return type;
    }

    private void openCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            if (stopping) {
                stopSelf();
                return;
            }
            try {
                startRecording(future.get());
            } catch (Exception e) {
                fail("The camera could not be started", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressLint("MissingPermission") // The microphone is checked just before it is used.
    private void startRecording(ProcessCameraProvider camera) {
        Recorder recorder = new Recorder.Builder()
                .setQualitySelector(QualitySelector.from(Quality.HD,
                        FallbackStrategy.higherQualityOrLowerThan(Quality.SD)))
                .build();
        VideoCapture<Recorder> capture = VideoCapture.withOutput(recorder);
        camera.unbindAll();
        camera.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, capture);

        PendingRecording pending = prepare(recorder);
        if (isAllowed(this, Manifest.permission.RECORD_AUDIO)) pending = pending.withAudioEnabled();
        recording = pending.start(ContextCompat.getMainExecutor(this), this::onRecordingEvent);
        handler.postDelayed(this::finishRecording, RECORD_DURATION_MS);
    }

    private PendingRecording prepare(Recorder recorder) {
        String name = "SAFETY_VIDEO_"
                + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4";
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // The shared gallery needs a storage permission here that the app does not ask for.
            File file = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), name);
            return recorder.prepareRecording(this, new FileOutputOptions.Builder(file).build());
        }
        ContentValues values = new ContentValues();
        values.put(MediaStore.Video.Media.DISPLAY_NAME, name);
        values.put(MediaStore.Video.Media.MIME_TYPE, "video/mp4");
        values.put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Safety Evidence");
        return recorder.prepareRecording(this, new MediaStoreOutputOptions.Builder(
                getContentResolver(), MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                .setContentValues(values).build());
    }

    private void onRecordingEvent(VideoRecordEvent event) {
        if (!(event instanceof VideoRecordEvent.Finalize)) return;
        VideoRecordEvent.Finalize result = (VideoRecordEvent.Finalize) event;
        if (isFileUsable(result.getError())) {
            STATUS.setValue(Status.SAVED);
            showSavedNotification(result.getOutputResults().getOutputUri());
            stopSelf();
        } else {
            fail("Recording failed with error " + result.getError(), result.getCause());
        }
    }

    /** With the other errors, such as a full disk, everything up to that moment has been saved. */
    private static boolean isFileUsable(int error) {
        return error != VideoRecordEvent.Finalize.ERROR_NO_VALID_DATA
                && error != VideoRecordEvent.Finalize.ERROR_ENCODING_FAILED
                && error != VideoRecordEvent.Finalize.ERROR_RECORDER_ERROR
                && error != VideoRecordEvent.Finalize.ERROR_INVALID_OUTPUT_OPTIONS
                && error != VideoRecordEvent.Finalize.ERROR_UNKNOWN;
    }

    /** The file is only complete once onRecordingEvent has been called, so do not stop before that. */
    private void finishRecording() {
        if (stopping) return;
        stopping = true;
        if (recording != null) recording.stop();
        handler.postDelayed(this::stopSelf, FINISH_MS);
    }

    private void fail(String reason, @Nullable Throwable cause) {
        Log.e(TAG, reason, cause);
        STATUS.setValue(Status.FAILED);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        unbindService(microphone);
        handler.removeCallbacksAndMessages(null);
        if (STATUS.getValue() == Status.RECORDING) STATUS.setValue(Status.IDLE);
        if (wakeLock.isHeld()) wakeLock.release();
    }

    @Nullable
    @Override
    public IBinder onBind(@NonNull Intent intent) {
        super.onBind(intent);
        return null;
    }

    private Notification recordingNotification() {
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop = PendingIntent.getService(this, 0,
                new Intent(this, VideoRecordingService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE);
        Context texts = AppLanguage.context(this);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.icon_video)
                .setContentTitle(texts.getString(R.string.video_recording_title))
                .setContentText(texts.getString(R.string.video_recording_text))
                .setWhen(System.currentTimeMillis() + RECORD_DURATION_MS)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setContentIntent(open)
                .addAction(R.drawable.icon_stop, texts.getString(R.string.action_video_stop), stop)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
                .setOngoing(true)
                .build();
    }

    private void showSavedNotification(Uri video) {
        Context texts = AppLanguage.context(this);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.icon_video)
                .setContentTitle(texts.getString(R.string.video_saved_title))
                .setContentText(texts.getString(R.string.video_saved_text))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
                .setAutoCancel(true);
        if ("content".equals(video.getScheme())) { // Android does not allow opening file:// links.
            Intent view = new Intent(Intent.ACTION_VIEW).setDataAndType(video, "video/mp4")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            builder.setContentIntent(PendingIntent.getActivity(this, 0, view, PendingIntent.FLAG_IMMUTABLE));
        }
        getSystemService(NotificationManager.class).notify(SAVED_NOTIFICATION_ID, builder.build());
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                AppLanguage.context(this).getString(R.string.video_channel),
                NotificationManager.IMPORTANCE_LOW);
        channel.enableVibration(false);
        channel.setSound(null, null);
        channel.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }
}
