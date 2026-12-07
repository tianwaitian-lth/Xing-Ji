package com.silas.xingji.service;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationManager;
import android.location.provider.ProviderProperties;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Message;
import android.os.Process;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import com.silas.xingji.GoApplication;

import com.elvishew.xlog.XLog;
import com.silas.xingji.MainActivity;
import com.silas.xingji.R;
import com.silas.xingji.joystick.JoyStick;

public class ServiceGo extends Service {
    // 定位相关变量
    public static final double DEFAULT_LAT = 36.667662;
    public static final double DEFAULT_LNG = 117.027707;
    public static final double DEFAULT_ALT = 55.0D;
    public static final float DEFAULT_BEA = 0.0F;
    private double mCurLat = DEFAULT_LAT;
    private double mCurLng = DEFAULT_LNG;
    private double mCurAlt = DEFAULT_ALT;
    private float mCurBea = DEFAULT_BEA;
    private double mSpeed = 1.2;        /* 默认的速度，单位 m/s */
    private static final int HANDLER_MSG_ID = 0;
    private static final String SERVICE_GO_HANDLER_NAME = "ServiceGoLocation";
    private LocationManager mLocManager;
    private HandlerThread mLocHandlerThread;
    private Handler mLocHandler;
    private volatile boolean isStop;
    private final Handler mainHandler = new Handler(android.os.Looper.getMainLooper());
    private long lastTick;
    private long lastProgress;
    // 通知栏消息
    private static final int SERVICE_GO_NOTE_ID = 1;
    private static final String SERVICE_GO_NOTE_ACTION_JOYSTICK_SHOW = "com.silas.xingji.SHOW_JOYSTICK";
    private static final String SERVICE_GO_NOTE_ACTION_JOYSTICK_HIDE = "com.silas.xingji.HIDE_JOYSTICK";
    private static final String SERVICE_GO_NOTE_CHANNEL_ID = "SERVICE_GO_NOTE";
    private static final String SERVICE_GO_NOTE_CHANNEL_NAME = "SERVICE_GO_NOTE";
    private NoteActionReceiver mActReceiver;
    // 路线巡航相关
    public static final int ROUTE_MODE_ONCE = RouteCursor.ONCE;
    public static final int ROUTE_MODE_LOOP = RouteCursor.LOOP;
    public static final int ROUTE_MODE_PINGPONG = RouteCursor.PINGPONG;
    public static final String ROUTE_LNGS_MSG_ID = "ROUTE_LNGS_VALUE";
    public static final String ROUTE_LATS_MSG_ID = "ROUTE_LATS_VALUE";
    public static final String ROUTE_MODE_MSG_ID = "ROUTE_MODE_VALUE";
    public static final String ROUTE_SPEED_MSG_ID = "ROUTE_SPEED_VALUE";
    public static final String ACTION_ROUTE_FINISHED = "com.silas.xingji.ROUTE_FINISHED";
    public static final String ACTION_ROUTE_PROGRESS = "com.silas.xingji.ROUTE_PROGRESS";
    private RouteCursor route;
    // 摇杆相关
    private JoyStick mJoyStick;

    private final ServiceGoBinder mBinder = new ServiceGoBinder();

    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public void onCreate() {
        super.onCreate();

        mLocManager = (LocationManager) this.getSystemService(Context.LOCATION_SERVICE);

        removeTestProviderNetwork();
        addTestProviderNetwork();

        removeTestProviderGPS();
        addTestProviderGPS();

        initGoLocation();

        initNotification();

        initJoyStick();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        double[] longitude = intent.getDoubleArrayExtra(ROUTE_LNGS_MSG_ID);
        double[] latitude = intent.getDoubleArrayExtra(ROUTE_LATS_MSG_ID);
        double altitude = intent.getDoubleExtra(MainActivity.ALT_MSG_ID, DEFAULT_ALT);
        if (longitude != null && latitude != null && longitude.length >= 2
                && longitude.length == latitude.length) {
            int mode = intent.getIntExtra(ROUTE_MODE_MSG_ID, ROUTE_MODE_ONCE);
            double speed = intent.getDoubleExtra(ROUTE_SPEED_MSG_ID, 1.2);
            mLocHandler.post(() -> {
                mCurAlt = altitude;
                startRouteInternal(longitude, latitude, mode, speed);
            });
        } else {
            double lng = intent.getDoubleExtra(MainActivity.LNG_MSG_ID, DEFAULT_LNG);
            double lat = intent.getDoubleExtra(MainActivity.LAT_MSG_ID, DEFAULT_LAT);
            mLocHandler.post(() -> setPositionInternal(lng, lat, altitude));
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        isStop = true;
        mLocHandler.removeCallbacksAndMessages(null);
        mainHandler.removeCallbacksAndMessages(null);
        mLocHandlerThread.quit();

        mJoyStick.destroy();

        removeTestProviderNetwork();
        removeTestProviderGPS();

        unregisterReceiver(mActReceiver);
        stopForeground(STOP_FOREGROUND_REMOVE);

        super.onDestroy();
    }

    private void initNotification() {
        mActReceiver = new NoteActionReceiver();
        IntentFilter filter = new IntentFilter();
        filter.addAction(SERVICE_GO_NOTE_ACTION_JOYSTICK_SHOW);
        filter.addAction(SERVICE_GO_NOTE_ACTION_JOYSTICK_HIDE);
        registerReceiver(mActReceiver, filter, GoApplication.INTERNAL_EVENT_PERMISSION, null);

        NotificationChannel mChannel = new NotificationChannel(SERVICE_GO_NOTE_CHANNEL_ID, SERVICE_GO_NOTE_CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);
        NotificationManager notificationManager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);

        if (notificationManager != null) {
            notificationManager.createNotificationChannel(mChannel);
        }

        //准备intent
        Intent clickIntent = new Intent(this, MainActivity.class);
        PendingIntent clickPI = PendingIntent.getActivity(this, 1, clickIntent, PendingIntent.FLAG_IMMUTABLE);
        Intent showIntent = new Intent(SERVICE_GO_NOTE_ACTION_JOYSTICK_SHOW).setPackage(getPackageName());
        PendingIntent showPendingPI = PendingIntent.getBroadcast(this, 0, showIntent, PendingIntent.FLAG_IMMUTABLE);
        Intent hideIntent = new Intent(SERVICE_GO_NOTE_ACTION_JOYSTICK_HIDE).setPackage(getPackageName());
        PendingIntent hidePendingPI = PendingIntent.getBroadcast(this, 0, hideIntent, PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(this, SERVICE_GO_NOTE_CHANNEL_ID)
                .setChannelId(SERVICE_GO_NOTE_CHANNEL_ID)
                .setContentTitle(getResources().getString(R.string.app_name))
                .setContentText(getResources().getString(R.string.app_service_tips))
                .setContentIntent(clickPI)
                .addAction(new NotificationCompat.Action(null, getResources().getString(R.string.note_show), showPendingPI))
                .addAction(new NotificationCompat.Action(null, getResources().getString(R.string.note_hide), hidePendingPI))
                .setSmallIcon(R.mipmap.ic_launcher)
                .build();

        startForeground(SERVICE_GO_NOTE_ID, notification);
    }

    private void initJoyStick() {
        mJoyStick = new JoyStick(this);
        mJoyStick.setListener(new JoyStick.JoyStickClickListener() {
            @Override
            public void onMoveInfo(double speed, double disLng, double disLat, double angle) {
                mLocHandler.post(() -> {
                    if (route == null) {
                        mSpeed = speed;
                        mCurLng += disLng / (111.320 * Math.cos(Math.toRadians(mCurLat)));
                        mCurLat += disLat / 110.574;
                        mCurBea = (float) angle;
                    }
                });
            }

            @Override
            public void onPositionInfo(double lng, double lat, double alt) {
                mLocHandler.post(() -> {
                    if (route == null) {
                        setPositionInternal(lng, lat, alt);
                    }
                });
            }
        });
        mJoyStick.show();
    }

    private void initGoLocation() {
        mLocHandlerThread = new HandlerThread(SERVICE_GO_HANDLER_NAME, Process.THREAD_PRIORITY_FOREGROUND);
        mLocHandlerThread.start();
        mLocHandler = new Handler(mLocHandlerThread.getLooper()) {
            @Override
            public void handleMessage(@NonNull Message message) {
                if (isStop) {
                    return;
                }
                long now = SystemClock.elapsedRealtime();
                if (route != null && !route.isFinished()) {
                    route.advance(Math.min(1.0, (now - lastTick) / 1000.0));
                    mCurLng = route.longitude();
                    mCurLat = route.latitude();
                    mCurBea = route.bearing();
                    boolean finished = route.isFinished();
                    mSpeed = finished ? 0 : route.speed();
                    if (finished || now - lastProgress >= 500) {
                        lastProgress = now;
                        publishRouteProgress(finished);
                    }
                }
                lastTick = now;
                setLocationNetwork();
                setLocationGPS();
                sendEmptyMessageDelayed(HANDLER_MSG_ID, 100);
            }
        };
    }

    private void removeTestProviderGPS() {
        try {
            if (mLocManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                mLocManager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, false);
                mLocManager.removeTestProvider(LocationManager.GPS_PROVIDER);
            }
        } catch (Exception e) {
            XLog.e("SERVICEGO: ERROR - removeTestProviderGPS");
        }
    }

    // 注意下面临时添加 @SuppressLint("wrongconstant") 以处理 addTestProvider 参数值的 lint 错误
    @SuppressLint("wrongconstant")
    private void addTestProviderGPS() {
        try {
            // 注意，由于 android api 问题，下面的参数会提示错误(以下参数是通过相关API获取的真实GPS参数，不是随便写的)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mLocManager.addTestProvider(LocationManager.GPS_PROVIDER, false, true, false,
                        false, true, true, true, ProviderProperties.POWER_USAGE_HIGH, ProviderProperties.ACCURACY_FINE);
            } else {
                mLocManager.addTestProvider(LocationManager.GPS_PROVIDER, false, true, false,
                        false, true, true, true, Criteria.POWER_HIGH, Criteria.ACCURACY_FINE);
            }
            if (!mLocManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                mLocManager.setTestProviderEnabled(LocationManager.GPS_PROVIDER, true);
            }
        } catch (Exception e) {
            XLog.e("SERVICEGO: ERROR - addTestProviderGPS");
        }
    }

    private void setLocationGPS() {
        try {
            // 尽可能模拟真实的 GPS 数据
            Location loc = new Location(LocationManager.GPS_PROVIDER);
            loc.setAccuracy(Criteria.ACCURACY_FINE);    // 设定此位置的估计水平精度，以米为单位。
            loc.setAltitude(mCurAlt);                     // 设置高度，在 WGS 84 参考坐标系中的米
            loc.setBearing(mCurBea);                       // 方向（度）
            loc.setLatitude(mCurLat);                   // 纬度（度）
            loc.setLongitude(mCurLng);                  // 经度（度）
            loc.setTime(System.currentTimeMillis());    // 本地时间
            loc.setSpeed((float) mSpeed);
            loc.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
            Bundle bundle = new Bundle();
            bundle.putInt("satellites", 7);
            loc.setExtras(bundle);

            mLocManager.setTestProviderLocation(LocationManager.GPS_PROVIDER, loc);
        } catch (Exception e) {
            XLog.e("SERVICEGO: ERROR - setLocationGPS");
        }
    }

    private void removeTestProviderNetwork() {
        try {
            if (mLocManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                mLocManager.setTestProviderEnabled(LocationManager.NETWORK_PROVIDER, false);
                mLocManager.removeTestProvider(LocationManager.NETWORK_PROVIDER);
            }
        } catch (Exception e) {
            XLog.e("SERVICEGO: ERROR - removeTestProviderNetwork");
        }
    }

    // 注意下面临时添加 @SuppressLint("wrongconstant") 以处理 addTestProvider 参数值的 lint 错误
    @SuppressLint("wrongconstant")
    private void addTestProviderNetwork() {
        try {
            // 注意，由于 android api 问题，下面的参数会提示错误(以下参数是通过相关API获取的真实NETWORK参数，不是随便写的)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mLocManager.addTestProvider(LocationManager.NETWORK_PROVIDER, true, false,
                        true, true, true, true,
                        true, ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_COARSE);
            } else {
                mLocManager.addTestProvider(LocationManager.NETWORK_PROVIDER, true, false,
                        true, true, true, true,
                        true, Criteria.POWER_LOW, Criteria.ACCURACY_COARSE);
            }
            if (!mLocManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                mLocManager.setTestProviderEnabled(LocationManager.NETWORK_PROVIDER, true);
            }
        } catch (SecurityException e) {
            XLog.e("SERVICEGO: ERROR - addTestProviderNetwork");
        }
    }

    private void setLocationNetwork() {
        try {
            // 尽可能模拟真实的 NETWORK 数据
            Location loc = new Location(LocationManager.NETWORK_PROVIDER);
            loc.setAccuracy(Criteria.ACCURACY_COARSE);  // 设定此位置的估计水平精度，以米为单位。
            loc.setAltitude(mCurAlt);                     // 设置高度，在 WGS 84 参考坐标系中的米
            loc.setBearing(mCurBea);                       // 方向（度）
            loc.setLatitude(mCurLat);                   // 纬度（度）
            loc.setLongitude(mCurLng);                  // 经度（度）
            loc.setTime(System.currentTimeMillis());    // 本地时间
            loc.setSpeed((float) mSpeed);
            loc.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());

            mLocManager.setTestProviderLocation(LocationManager.NETWORK_PROVIDER, loc);
        } catch (Exception e) {
            XLog.e("SERVICEGO: ERROR - setLocationNetwork");
        }
    }

    public class NoteActionReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (action != null) {
                if (action.equals(SERVICE_GO_NOTE_ACTION_JOYSTICK_SHOW)) {
                    mJoyStick.show();
                }

                if (action.equals(SERVICE_GO_NOTE_ACTION_JOYSTICK_HIDE)) {
                    mJoyStick.hide();
                }
            }
        }
    }

    private void startRouteInternal(double[] lngs, double[] lats, int mode, double speed) {
        route = new RouteCursor(lngs, lats, mode, speed);
        mCurLng = route.longitude();
        mCurLat = route.latitude();
        mSpeed = route.speed();
        lastTick = SystemClock.elapsedRealtime();
        lastProgress = lastTick;
        publishRouteProgress(false);
        scheduleLocationUpdates();
    }

    private void setPositionInternal(double lng, double lat, double altitude) {
        route = null;
        mCurLng = lng;
        mCurLat = lat;
        mCurAlt = altitude;
        mSpeed = 0;
        updateJoystick(lng, lat, altitude);
        scheduleLocationUpdates();
    }

    private void scheduleLocationUpdates() {
        mLocHandler.removeMessages(HANDLER_MSG_ID);
        mLocHandler.sendEmptyMessage(HANDLER_MSG_ID);
    }

    private void updateJoystick(double lng, double lat, double altitude) {
        mainHandler.post(() -> {
            if (!isStop) {
                mJoyStick.setCurrentPosition(lng, lat, altitude);
            }
        });
    }

    private void publishRouteProgress(boolean finished) {
        Intent progress = new Intent(ACTION_ROUTE_PROGRESS).setPackage(getPackageName());
        progress.putExtra(MainActivity.LNG_MSG_ID, mCurLng);
        progress.putExtra(MainActivity.LAT_MSG_ID, mCurLat);
        sendBroadcast(progress);
        updateJoystick(mCurLng, mCurLat, mCurAlt);
        if (finished) {
            sendBroadcast(new Intent(ACTION_ROUTE_FINISHED).setPackage(getPackageName()));
        }
    }

    public class ServiceGoBinder extends Binder {
        public void setPosition(double lng, double lat, double alt) {
            mLocHandler.post(() -> setPositionInternal(lng, lat, alt));
        }

        public void startRoute(double[] lngs, double[] lats, int mode, double speed) {
            mLocHandler.post(() -> startRouteInternal(lngs, lats, mode, speed));
        }

        public void stopRoute() {
            mLocHandler.post(() -> {
                route = null;
                mSpeed = 0;
            });
        }

        public void setRouteSpeed(double speed) {
            mLocHandler.post(() -> {
                if (route != null) {
                    route.setSpeed(speed);
                }
            });
        }

        public void setRouteMode(int mode) {
            mLocHandler.post(() -> {
                if (route != null) {
                    route.setMode(mode);
                }
            });
        }
    }
}
