package com.silas.xingji;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.pm.PackageManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.SimpleAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SearchView;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.preference.PreferenceManager;

import com.baidu.location.BDAbstractLocationListener;
import com.baidu.location.BDLocation;
import com.baidu.location.LocationClient;
import com.baidu.location.LocationClientOption;
import com.baidu.mapapi.map.BaiduMap;
import com.baidu.mapapi.map.BitmapDescriptor;
import com.baidu.mapapi.map.BitmapDescriptorFactory;
import com.baidu.mapapi.map.InfoWindow;
import com.baidu.mapapi.map.MapPoi;
import com.baidu.mapapi.map.MapStatus;
import com.baidu.mapapi.map.MapStatusUpdate;
import com.baidu.mapapi.map.MapStatusUpdateFactory;
import com.baidu.mapapi.map.MapView;
import com.baidu.mapapi.map.Marker;
import com.baidu.mapapi.map.MarkerOptions;
import com.baidu.mapapi.map.MyLocationConfiguration;
import com.baidu.mapapi.map.MyLocationData;
import com.baidu.mapapi.map.Overlay;
import com.baidu.mapapi.map.PolylineOptions;
import com.baidu.mapapi.model.LatLng;
import com.baidu.mapapi.utils.DistanceUtil;
import com.baidu.mapapi.search.core.SearchResult;
import com.baidu.mapapi.search.geocode.GeoCodeResult;
import com.baidu.mapapi.search.geocode.GeoCoder;
import com.baidu.mapapi.search.geocode.OnGetGeoCoderResultListener;
import com.baidu.mapapi.search.geocode.ReverseGeoCodeOption;
import com.baidu.mapapi.search.geocode.ReverseGeoCodeResult;
import com.baidu.mapapi.search.sug.SuggestionResult;
import com.baidu.mapapi.search.sug.SuggestionSearch;
import com.baidu.mapapi.search.sug.SuggestionSearchOption;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.silas.xingji.service.ServiceGo;
import com.silas.xingji.database.DataBaseHistoryLocation;
import com.silas.xingji.database.DataBaseHistorySearch;
import com.silas.xingji.utils.ShareUtils;
import com.silas.xingji.utils.GoUtils;
import com.silas.xingji.utils.MapUtils;

import com.elvishew.xlog.XLog;


public class MainActivity extends BaseActivity implements SensorEventListener {
    /* 对外 */
    public static final String LAT_MSG_ID = "LAT_VALUE";
    public static final String LNG_MSG_ID = "LNG_VALUE";
    public static final String ALT_MSG_ID = "ALT_VALUE";

    public static final String POI_NAME = "POI_NAME";
    public static final String POI_ADDRESS = "POI_ADDRESS";
    public static final String POI_LONGITUDE = "POI_LONGITUDE";
    public static final String POI_LATITUDE = "POI_LATITUDE";

    private SharedPreferences sharedPreferences;

    /*============================== NavigationView 相关 ==============================*/
    private NavigationView mNavigationView;
    /*============================== 主界面地图 相关 ==============================*/
    /************** 地图 *****************/
    public final static BitmapDescriptor mMapIndicator = BitmapDescriptorFactory.fromResource(R.drawable.icon_gcoding);
    public static String mCurrentCity = null;
    private MapView mMapView;
    private static BaiduMap mBaiduMap = null;
    private static LatLng mMarkLatLngMap;
    private static Marker mSelectedMarker; // 当前标记的地图点
    private static String mMarkName = null;
    private GeoCoder mGeoCoder;
    private SensorManager mSensorManager;
    private Sensor mSensorAccelerometer;
    private Sensor mSensorMagnetic;
    private float[] mAccValues = new float[3];//加速度传感器数据
    private float[] mMagValues = new float[3];//地磁传感器数据
    private final float[] mR = new float[9];//旋转矩阵，用来保存磁场和加速度的数据
    private final float[] mDirectionValues = new float[3];//模拟方向传感器的数据（原始数据为弧度）
    /************** 定位 *****************/
    private LocationClient mLocClient = null;
    private boolean hasDeviceLocation;
    private double mCurrentLat = 0.0;       // 当前位置的百度纬度
    private double mCurrentLon = 0.0;       // 当前位置的百度经度
    private float mCurrentDirection = 0.0f;
    private boolean isFirstLoc = true; // 是否首次定位
    private boolean isMockServStart = false;
    private ServiceGo.ServiceGoBinder mServiceBinder;
    private ServiceConnection mConnection;
    private LinearLayout mButtonStart;
    private ImageView mButtonStartIcon;
    private TextView mButtonStartText;
    /*============================== 路线模式 相关 ==============================*/
    private boolean isRouteMode = false;
    private boolean isRouteRunning = false;
    private boolean isRouteHolding;
    private final List<Overlay> mRouteOverlays = new ArrayList<>();
    private static final int REQUEST_MAP_LOCATION = 200;
    private final List<LatLng> mRoutePoints = new ArrayList<>();
    private LinearLayout mRoutePanel;
    private TextView mRouteStatusText;
    private Button mBtnRouteToggle;
    private ImageButton mBtnRouteMode;
    private Marker mRouteProgressMarker;
    private BroadcastReceiver mRouteFinishedRcv;
    /*============================== 历史记录 相关 ==============================*/
    private SQLiteDatabase mLocationHistoryDB;
    private SQLiteDatabase mSearchHistoryDB;
    /*============================== SearchView 相关 ==============================*/
    private SearchView searchView;
    private ListView mSearchList;
    private LinearLayout mSearchLayout;
    private ListView mSearchHistoryList;
    private LinearLayout mHistoryLayout;
    private MenuItem searchItem;
    private SuggestionSearch mSuggestionSearch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        DrawerLayout drawer = findViewById(R.id.drawer_layout);
        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawer, toolbar, R.string.nav_drawer_open, R.string.nav_drawer_close);
        drawer.addDrawerListener(toggle);
        toggle.syncState();

        XLog.i("MainActivity: onCreate");

        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);

        initNavigationView();

        initMap();

        initMapButton();

        initGoBtn();

        initRouteMode();
        LatLng defaultPoint = getConfiguredDefaultLatLng();
        if (defaultPoint != null) {
            mMarkLatLngMap = defaultPoint;
            markMap();
            moveMapTo(defaultPoint);
        }
        if (hasLocationPermission()) {
            initMapLocation();
        }

        mConnection = new ServiceConnection() {
            @Override
            public void onServiceConnected(ComponentName name, IBinder service) {
                mServiceBinder = (ServiceGo.ServiceGoBinder)service;
            }

            @Override
            public void onServiceDisconnected(ComponentName name) {
                mServiceBinder = null;
                isMockServStart = false;
                isRouteRunning = false;
                isRouteHolding = false;
                updateStartButtonState();
                updateRouteToggleButton();
                updateRouteStatusText();
            }
        };

        initStoreHistory();

        initSearchView();

    }

    @Override
    protected void onPause() {
        XLog.i("MainActivity: onPause");
        mMapView.onPause();
        mSensorManager.unregisterListener(this);
        super.onPause();
    }

    @Override
    protected void onResume() {
        XLog.i("MainActivity: onResume");
        mMapView.onResume();
        mSensorManager.registerListener(this, mSensorAccelerometer, SensorManager.SENSOR_DELAY_UI);
        mSensorManager.registerListener(this, mSensorMagnetic, SensorManager.SENSOR_DELAY_UI);
        super.onResume();
    }

    @Override
    protected void onStop() {
        XLog.i("MainActivity: onStop");
        //取消注册传感器监听
        mSensorManager.unregisterListener(this);
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        XLog.i("MainActivity: onDestroy");

        if (isMockServStart) {
            unbindService(mConnection); // 解绑服务，服务要记得解绑，不要造成内存泄漏
            Intent serviceGoIntent = new Intent(MainActivity.this, ServiceGo.class);
            stopService(serviceGoIntent);
        }
        if (mRouteFinishedRcv != null) {
            unregisterReceiver(mRouteFinishedRcv);
        }

        mSensorManager.unregisterListener(this);

        // 退出时销毁定位
        if (mLocClient != null) {
            mLocClient.stop();
        }
        // 关闭定位图层
        mBaiduMap.setMyLocationEnabled(false);
        mMapView.onDestroy();
        mSelectedMarker = null;
        mMarkLatLngMap = null;

        //poi search destroy
        mSuggestionSearch.destroy();
        mGeoCoder.destroy();

        //close db
        mLocationHistoryDB.close();
        mSearchHistoryDB.close();

        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        moveTaskToBack(false);
    }

    @Override
    public boolean onCreateOptionsMenu(final Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.menu_main, menu);
        //找到searchView
        searchItem = menu.findItem(R.id.action_search);
        searchItem.setOnActionExpandListener(new  MenuItem.OnActionExpandListener() {
            @Override
            public boolean onMenuItemActionCollapse(MenuItem item) {
                mSearchLayout.setVisibility(View.INVISIBLE);
                mHistoryLayout.setVisibility(View.INVISIBLE);
                return true;  // Return true to collapse action view
            }
            @Override
            public boolean onMenuItemActionExpand(MenuItem item) {
                mSearchLayout.setVisibility(View.INVISIBLE);
                //展示搜索历史
                List<Map<String, Object>> data = getSearchHistory();

                if (!data.isEmpty()) {
                    SimpleAdapter simAdapt = new SimpleAdapter(
                            MainActivity.this,
                            data,
                            R.layout.search_item,
                            new String[] {DataBaseHistorySearch.DB_COLUMN_KEY,
                                    DataBaseHistorySearch.DB_COLUMN_DESCRIPTION,
                                    DataBaseHistorySearch.DB_COLUMN_TIMESTAMP,
                                    DataBaseHistorySearch.DB_COLUMN_IS_LOCATION,
                                    DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM,
                                    DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM},
                            new int[] {R.id.search_key,
                                    R.id.search_description,
                                    R.id.search_timestamp,
                                    R.id.search_isLoc,
                                    R.id.search_longitude,
                                    R.id.search_latitude});
                    mSearchHistoryList.setAdapter(simAdapt);
                    mHistoryLayout.setVisibility(View.VISIBLE);
                }

                return true;  // Return true to expand action view
            }
        });

        searchView = (SearchView) searchItem.getActionView();
        searchView.setIconified(false);// 设置searchView处于展开状态
        searchView.onActionViewExpanded();// 当展开无输入内容的时候，没有关闭的图标
        searchView.setIconifiedByDefault(true);//默认为true在框内，设置false则在框外
        searchView.setSubmitButtonEnabled(false);//显示提交按钮
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                try {
                    mSuggestionSearch.requestSuggestion((new SuggestionSearchOption())
                            .keyword(query)
                            .city(mCurrentCity)
                    );
                    //搜索历史 插表参数
                    ContentValues contentValues = new ContentValues();
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_KEY, query);
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, "搜索关键字");
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, DataBaseHistorySearch.DB_SEARCH_TYPE_KEY);
                    contentValues.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);

                    DataBaseHistorySearch.saveHistorySearch(mSearchHistoryDB, contentValues);
                    clearSelectedMarker();
                    mSearchLayout.setVisibility(View.INVISIBLE);
                } catch (Exception e) {
                    GoUtils.DisplayToast(MainActivity.this, getResources().getString(R.string.app_error_search));
                    XLog.d(getResources().getString(R.string.app_error_search));
                }

                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                //当输入框内容改变的时候回调
                //搜索历史置为不可见
                mHistoryLayout.setVisibility(View.INVISIBLE);

                if (newText != null && !newText.isEmpty()) {
                    try {
                        mSuggestionSearch.requestSuggestion((new SuggestionSearchOption())
                                .keyword(newText)
                                .city(mCurrentCity)
                        );
                    } catch (Exception e) {
                        GoUtils.DisplayToast(MainActivity.this, getResources().getString(R.string.app_error_search));
                        XLog.d(getResources().getString(R.string.app_error_search));
                    }
                }

                return true;
            }
        });

        // 搜索框的清除按钮(该按钮属于安卓系统图标)
        ImageView closeButton = searchView.findViewById(androidx.appcompat.R.id.search_close_btn);
        closeButton.setOnClickListener(v -> {
            EditText et = findViewById(androidx.appcompat.R.id.search_src_text);
            et.setText("");
            searchView.setQuery("", false);
            mSearchLayout.setVisibility(View.INVISIBLE);
            mHistoryLayout.setVisibility(View.VISIBLE);
        });

        return true;
    }

    @Override
    public void onSensorChanged(SensorEvent sensorEvent) {
        if(sensorEvent.sensor.getType() == Sensor.TYPE_ACCELEROMETER){
            mAccValues = sensorEvent.values;
        }
        else if(sensorEvent.sensor.getType() == Sensor.TYPE_MAGNETIC_FIELD){
            mMagValues = sensorEvent.values;
        }

        SensorManager.getRotationMatrix(mR, null, mAccValues, mMagValues);
        SensorManager.getOrientation(mR, mDirectionValues);
        mCurrentDirection = (float) Math.toDegrees(mDirectionValues[0]);    // 弧度转角度
        if (mCurrentDirection < 0) {    // 由 -180 ~ + 180 转为 0 ~ 360
            mCurrentDirection += 360;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int i) {

    }

    /*============================== NavigationView 相关 ==============================*/
    private void initNavigationView() {
        mNavigationView = findViewById(R.id.nav_view);
        mNavigationView.setNavigationItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.nav_history) {
                Intent intent = new Intent(MainActivity.this, HistoryActivity.class);

                startActivity(intent);
            } else if (id == R.id.nav_settings) {
                Intent intent = new Intent(MainActivity.this, SettingsActivity.class);
                startActivity(intent);
            } else if (id == R.id.nav_dev) {
                try {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
                    startActivity(intent);
                } catch (Exception e) {
                    GoUtils.DisplayToast(this, getResources().getString(R.string.app_error_dev));
                }
            } else if (id == R.id.nav_feedback) {
                showContactOrFeedbackDialog(true);
            } else if (id == R.id.nav_contact) {
                showContactOrFeedbackDialog(false);
            }

            DrawerLayout drawer = findViewById(R.id.drawer_layout);
            drawer.closeDrawer(GravityCompat.START);

            return true;
        });
        initUserInfo();
    }

    private void initUserInfo() {
        View navHeaderView = mNavigationView.getHeaderView(0);

        TextView mUserName = navHeaderView.findViewById(R.id.user_name);
//        TextView mUserLimitInfo = navHeaderView.findViewById(R.id.user_limit);
        ImageView mUserIcon = navHeaderView.findViewById(R.id.user_icon);

        if (sharedPreferences.getString("setting_reg_code", null) != null) {
            mUserName.setText(getResources().getString(R.string.app_author));
        } else {
            mUserIcon.setOnClickListener(v -> {
                DrawerLayout drawer = findViewById(R.id.drawer_layout);

                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                }
                Uri uri = Uri.parse("https://github.com/tianwaitian-lth");
                Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                startActivity(intent);
            });

            mUserName.setOnClickListener(v -> {
                DrawerLayout drawer = findViewById(R.id.drawer_layout);

                if (drawer.isDrawerOpen(GravityCompat.START)) {
                    drawer.closeDrawer(GravityCompat.START);
                }
                showContactOrFeedbackDialog(false);
            });
        }
    }

    private void showContactOrFeedbackDialog(boolean isFeedback) {
        String title = isFeedback ? "问题反馈" : "联系作者 (Silas)";
        String msg = "开发者：Silas\n联系邮箱：783016812@qq.com\nGitHub：https://github.com/tianwaitian-lth";
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton("访问 GitHub", (d, w) -> {
                    Uri uri = Uri.parse("https://github.com/tianwaitian-lth");
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                })
                .setNeutralButton("复制邮箱", (d, w) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("email", "783016812@qq.com"));
                        GoUtils.DisplayToast(this, "已复制邮箱：783016812@qq.com");
                    }
                });
        if (isFeedback) {
            builder.setNegativeButton("导出日志", (d, w) -> {
                File file = new File(getExternalFilesDir("Logs"), GoApplication.LOG_FILE_NAME);
                ShareUtils.shareFile(this, file, title);
            });
        } else {
            builder.setNegativeButton("关闭", null);
        }
        builder.show();
    }

    /*============================== 主界面地图 相关 ==============================*/
    private void initMap() {
        // 地图初始化
        mMapView = findViewById(R.id.bdMapView);
        mMapView.showZoomControls(false);
        mBaiduMap = mMapView.getMap();
        mBaiduMap.setMapType(BaiduMap.MAP_TYPE_NORMAL);
        mBaiduMap.setMyLocationEnabled(true);
        mBaiduMap.setMyLocationConfiguration(new MyLocationConfiguration(
                MyLocationConfiguration.LocationMode.NORMAL, true, null));
        mBaiduMap.setOnMapTouchListener(event -> {

        });
        mBaiduMap.setOnMapClickListener(new BaiduMap.OnMapClickListener() {
            /**
             * 单击地图
             */
            @Override
            public void onMapClick(LatLng point) {
                if (isRouteMode) {
                    addRoutePoint(point);
                    return;
                }
                mMarkName = getString(R.string.history_location_default_name);
                mMarkLatLngMap = point;
                markMap();

                //百度坐标系转wgs坐标系
                // transformCoordinate(String.valueOf(point.longitude), String.valueOf(point.latitude));
            }
            /**
             * 单击地图中的POI点
             */
            @Override
            public void onMapPoiClick(MapPoi poi) {
                if (isRouteMode) {
                    addRoutePoint(poi.getPosition());
                    return;
                }
                mMarkName = poi.getName();
                mMarkLatLngMap = poi.getPosition();
                markMap();
                //百度坐标系转wgs坐标系
                // transformCoordinate(String.valueOf(poi.getPosition().longitude), String.valueOf(poi.getPosition().latitude));
            }
        });
        mBaiduMap.setOnMapLongClickListener(new BaiduMap.OnMapLongClickListener() {
            /**
             * 长按地图
             */
            @Override
            public void onMapLongClick(LatLng point) {
                mMarkLatLngMap = point;
                markMap();
                mGeoCoder.reverseGeoCode(new ReverseGeoCodeOption().location(point));
                //百度坐标系转wgs坐标系
                // transformCoordinate(String.valueOf(point.longitude), String.valueOf(point.latitude));
            }
        });
        mBaiduMap.setOnMapDoubleClickListener(new BaiduMap.OnMapDoubleClickListener() {
            /**
             * 双击地图
             */
            @Override
            public void onMapDoubleClick(LatLng point) {
                mBaiduMap.animateMapStatus(MapStatusUpdateFactory.zoomIn());
            }
        });

        View poiView = View.inflate(MainActivity.this, R.layout.location_poi_info, null);
        TextView poiAddress = poiView.findViewById(R.id.poi_address);
        TextView poiLongitude = poiView.findViewById(R.id.poi_longitude);
        TextView poiLatitude = poiView.findViewById(R.id.poi_latitude);
        ImageButton ibSave = poiView.findViewById(R.id.poi_save);
        ibSave.setOnClickListener(v -> {
            recordCurrentLocation(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
            GoUtils.DisplayToast(this, getResources().getString(R.string.app_location_save));
        });
        ImageButton ibCopy = poiView.findViewById(R.id.poi_copy);
        ibCopy.setOnClickListener(v -> {
            //获取剪贴板管理器：
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            // 创建普通字符型ClipData
            ClipData mClipData = ClipData.newPlainText("Label", mMarkLatLngMap.toString());
            // 将 ClipData内容放到系统剪贴板里。
            cm.setPrimaryClip(mClipData);

            GoUtils.DisplayToast(this,  getResources().getString(R.string.app_location_copy));
        });
        ImageButton ibShare = poiView.findViewById(R.id.poi_share);
        ibShare.setOnClickListener(v -> ShareUtils.shareText(MainActivity.this, "分享位置", poiLongitude.getText()+","+poiLatitude.getText()));
        ImageButton ibFly = poiView.findViewById(R.id.poi_fly);
        ibFly.setOnClickListener(this::doGoLocation);
        mGeoCoder = GeoCoder.newInstance();
        mGeoCoder.setOnGetGeoCodeResultListener(new OnGetGeoCoderResultListener() {
            @Override
            public void onGetGeoCodeResult(GeoCodeResult geoCodeResult) {
                XLog.i(geoCodeResult.getLocation());
            }

            @Override
            public void onGetReverseGeoCodeResult(ReverseGeoCodeResult reverseGeoCodeResult) {
                if (reverseGeoCodeResult == null || reverseGeoCodeResult.error != SearchResult.ERRORNO.NO_ERROR) {
                    XLog.i("逆地理位置失败!");
                } else {
                    mMarkName = String.valueOf(reverseGeoCodeResult.getAddress());
                    poiLatitude.setText(String.valueOf(reverseGeoCodeResult.getLocation().latitude));
                    poiLongitude.setText(String.valueOf(reverseGeoCodeResult.getLocation().longitude));
                    poiAddress.setText(reverseGeoCodeResult.getAddress());
                    final InfoWindow mInfoWindow = new InfoWindow(poiView, reverseGeoCodeResult.getLocation(), -100);
                    mBaiduMap.showInfoWindow(mInfoWindow);
                }
            }
        });

        mSensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);// 获取传感器管理服务
        if (mSensorManager != null) {
            mSensorAccelerometer = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (mSensorAccelerometer != null) {
                mSensorManager.registerListener(this, mSensorAccelerometer, SensorManager.SENSOR_DELAY_UI);
            }
            mSensorMagnetic = mSensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD);
            if (mSensorMagnetic != null) {
                mSensorManager.registerListener(this, mSensorMagnetic, SensorManager.SENSOR_DELAY_UI);
            }
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MAP_LOCATION) {
            if (hasLocationPermission()) {
                isFirstLoc = true;
                clearSelectedMarker();
                mMarkLatLngMap = null;
                initMapLocation();
            } else {
                GoUtils.DisplayToast(this, getString(R.string.map_location_permission_optional));
            }
        }
    }

    private void moveMapTo(LatLng point) {
        MapStatus status = new MapStatus.Builder().target(point).zoom(18.0f).build();
        mBaiduMap.animateMapStatus(MapStatusUpdateFactory.newMapStatus(status));
    }

    //开启地图的定位图层
    private void initMapLocation() {
        if (mLocClient != null) {
            mLocClient.requestLocation();
            return;
        }
        try {
            // 定位初始化
            mLocClient = new LocationClient(this);
            mLocClient.registerLocationListener(new BDAbstractLocationListener() {
                @Override
                public void onReceiveLocation(BDLocation bdLocation) {
                    if (bdLocation == null || mMapView == null) {// mapview 销毁后不在处理新接收的位置
                        return;
                    }

                    int type = bdLocation.getLocType();
                    if (type != BDLocation.TypeGpsLocation && type != BDLocation.TypeNetWorkLocation
                            && type != BDLocation.TypeOffLineLocation) {
                        return;
                    }
                    hasDeviceLocation = true;
                    mCurrentCity = bdLocation.getCity();
                    mCurrentLat = bdLocation.getLatitude();
                    mCurrentLon = bdLocation.getLongitude();
                    MyLocationData location = new MyLocationData.Builder()
                            .accuracy(bdLocation.getRadius())
                            .direction(mCurrentDirection)
                            .latitude(mCurrentLat)
                            .longitude(mCurrentLon)
                            .build();
                    mBaiduMap.setMyLocationData(location);
                    if (isFirstLoc) {
                        isFirstLoc = false;
                        if (mMarkLatLngMap == null && !isRouteMode) {
                            moveMapTo(new LatLng(mCurrentLat, mCurrentLon));
                        }
                    }
                }
                /**
                 * 错误的状态码
                 * <a><a href="http://lbsyun.baidu.com/index.php?title=android-locsdk/guide/addition-func/error-code">...</a></a>
                 * <p>
                 * 回调定位诊断信息，开发者可以根据相关信息解决定位遇到的一些问题
                 *
                 * @param locType      当前定位类型
                 * @param diagnosticType  诊断类型（1~9）
                 * @param diagnosticMessage 具体的诊断信息释义
                 */
                @Override
                public void onLocDiagnosticMessage(int locType, int diagnosticType, String diagnosticMessage) {
                    XLog.i("Baidu ERROR: " + locType + "-" + diagnosticType + "-" + diagnosticMessage);
                }
            });
            LocationClientOption locationOption = getLocationClientOption();
            //需将配置好的LocationClientOption对象，通过setLocOption方法传递给LocationClient对象使用
            mLocClient.setLocOption(locationOption);
            //开始定位
            mLocClient.start();
        } catch (Exception e) {
            XLog.e("ERROR: initMapLocation");
        }
    }

    @NonNull
    private static LocationClientOption getLocationClientOption() {
        LocationClientOption locationOption = new LocationClientOption();
        //可选，默认高精度，设置定位模式，高精度，低功耗，仅设备
        locationOption.setLocationMode(LocationClientOption.LocationMode.Hight_Accuracy);
        //可选，默认gcj02，设置返回的定位结果坐标系，如果配合百度地图使用，建议设置为bd09ll;
        locationOption.setCoorType("bd09ll");
        //可选，默认0，即仅定位一次，设置发起连续定位请求的间隔需要大于等于1000ms才是有效的
        locationOption.setScanSpan(1000);
        //可选，设置是否需要地址信息，默认不需要
        locationOption.setIsNeedAddress(true);
        //可选，设置是否需要设备方向结果
        locationOption.setNeedDeviceDirect(false);
        //可选，默认false，设置是否当gps有效时按照1S1次频率输出GPS结果
        locationOption.setLocationNotify(true);
        //可选，默认true，定位SDK内部是一个SERVICE，并放到了独立进程，设置是否在stop的时候杀死这个进程，默认不杀死
        locationOption.setIgnoreKillProcess(true);
        //可选，默认false，设置是否需要位置语义化结果，可以在BDLocation.getLocationDescribe里得到，结果类似于“在北京天安门附近”
        locationOption.setIsNeedLocationDescribe(false);
        //可选，默认false，设置是否需要POI结果，可以在BDLocation.getPoiList里得到
        locationOption.setIsNeedLocationPoiList(false);
        //可选，默认false，设置是否收集CRASH信息，默认收集
        locationOption.SetIgnoreCacheException(true);
        //可选，默认false，设置是否开启Gps定位
        //locationOption.setOpenGps(true);
        locationOption.setOpenGnss(true);
        //可选，默认false，设置定位时是否需要海拔信息，默认不需要，除基础定位版本都可用
        locationOption.setIsNeedAltitude(false);
        return locationOption;
    }

    //地图上各按键的监听
    private void initMapButton() {
        RadioGroup mGroupMapType = this.findViewById(R.id.RadioGroupMapType);
        mGroupMapType.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.mapNormal) {
                mBaiduMap.setMapType(BaiduMap.MAP_TYPE_NORMAL);
            }

            if (checkedId == R.id.mapSatellite) {
                mBaiduMap.setMapType(BaiduMap.MAP_TYPE_SATELLITE);
            }
        });

        ImageButton curPosBtn = this.findViewById(R.id.cur_position);
        curPosBtn.setOnClickListener(v -> resetMap());

        ImageButton zoomInBtn = this.findViewById(R.id.zoom_in);
        zoomInBtn.setOnClickListener(v -> mBaiduMap.animateMapStatus(MapStatusUpdateFactory.zoomIn()));

        ImageButton zoomOutBtn = this.findViewById(R.id.zoom_out);
        zoomOutBtn.setOnClickListener(v -> mBaiduMap.animateMapStatus(MapStatusUpdateFactory.zoomOut()));

        ImageButton inputPosBtn = this.findViewById(R.id.input_pos);
        inputPosBtn.setOnClickListener(v -> {
            AlertDialog dialog;
            AlertDialog.Builder builder = new AlertDialog.Builder(MainActivity.this);
            builder.setTitle("请输入经度和纬度");
            View view = LayoutInflater.from(MainActivity.this).inflate(R.layout.location_input, null);
            builder.setView(view);
            dialog = builder.show();

            EditText dialog_lng = view.findViewById(R.id.joystick_longitude);
            EditText dialog_lat = view.findViewById(R.id.joystick_latitude);
            RadioButton rbBD = view.findViewById(R.id.pos_type_bd);

            Button btnGo = view.findViewById(R.id.input_position_ok);
            btnGo.setOnClickListener(v2 -> {
                try {
                    double longitude = MapUtils.parseCoordinate(dialog_lng.getText().toString(), 180);
                    double latitude = MapUtils.parseCoordinate(dialog_lat.getText().toString(), 90);
                    double[] mapPoint = rbBD.isChecked()
                            ? new double[]{longitude, latitude}
                            : MapUtils.wgs2bd09(longitude, latitude);
                    LatLng point = new LatLng(mapPoint[1], mapPoint[0]);
                    if (isRouteMode && !isRouteRunning && !isRouteHolding) {
                        addRoutePoint(point);
                    } else {
                        mMarkLatLngMap = point;
                        mMarkName = getString(R.string.map_manual_position);
                        markMap();
                    }
                    moveMapTo(point);
                    dialog.dismiss();
                } catch (IllegalArgumentException error) {
                    GoUtils.DisplayToast(MainActivity.this, getString(R.string.map_invalid_coordinates));
                }
            });

            Button btnCancel = view.findViewById(R.id.input_position_cancel);
            btnCancel.setOnClickListener(v1 -> dialog.dismiss());
        });
    }

    //标定选择的位置
    private static void clearSelectedMarker() {
        if (mSelectedMarker != null) {
            mSelectedMarker.remove();
            mSelectedMarker = null;
        }
    }

    private void markMap() {
        clearSelectedMarker();
        if (mMarkLatLngMap != null) {
            mSelectedMarker = (Marker) mBaiduMap.addOverlay(
                    new MarkerOptions().position(mMarkLatLngMap).icon(mMapIndicator));
        }
        updateStartButtonState();
    }

    private LatLng getConfiguredDefaultLatLng() {
        if (sharedPreferences == null || !sharedPreferences.getBoolean("setting_default_loc_enable", false)) {
            return null;
        }
        String latStr = sharedPreferences.getString("setting_default_lat", getString(R.string.setting_default_lat_default));
        String lngStr = sharedPreferences.getString("setting_default_lng", getString(R.string.setting_default_lng_default));
        try {
            double lat = Double.parseDouble(latStr.trim());
            double lng = Double.parseDouble(lngStr.trim());
            if (lat >= -90.0 && lat <= 90.0 && lng >= -180.0 && lng <= 180.0) {
                return new LatLng(lat, lng);
            }
        } catch (Exception e) {
            XLog.e("Invalid default lat/lng: " + latStr + ", " + lngStr);
        }
        return null;
    }

    private void resetMap() {
        if (!hasLocationPermission()) {
            if (sharedPreferences.getBoolean("requested_map_location", false)
                    && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)) {
                new AlertDialog.Builder(this)
                        .setMessage(R.string.map_location_permission_optional)
                        .setPositiveButton(R.string.map_open_settings, (dialog, which) ->
                                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:" + getPackageName()))))
                        .setNegativeButton(android.R.string.cancel, null)
                        .show();
                return;
            }
            sharedPreferences.edit().putBoolean("requested_map_location", true).apply();
            requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_MAP_LOCATION);
            return;
        }
        mMarkLatLngMap = null;
        markMap();
        if (hasDeviceLocation) {
            moveMapTo(new LatLng(mCurrentLat, mCurrentLon));
        } else {
            isFirstLoc = true;
            initMapLocation();
        }
    }

    // 在地图上显示位置
    public static boolean showLocation(String name, String bd09Longitude, String bd09Latitude) {
        boolean ret = true;

        try {
            if (!bd09Longitude.isEmpty() && !bd09Latitude.isEmpty()) {
                mMarkName = name;
                mMarkLatLngMap = new LatLng(Double.parseDouble(bd09Latitude), Double.parseDouble(bd09Longitude));
                MarkerOptions ooA = new MarkerOptions().position(mMarkLatLngMap).icon(mMapIndicator);
                clearSelectedMarker();
                mSelectedMarker = (Marker) mBaiduMap.addOverlay(ooA);
                MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
                mBaiduMap.setMapStatus(mapstatusupdate);
            }
        } catch (Exception e) {
            ret = false;
            XLog.e("ERROR: showHistoryLocation");
        }

        return ret;
    }

    private void initGoBtn() {
        mButtonStart = findViewById(R.id.faBtnStart);
        mButtonStartIcon = findViewById(R.id.faBtnStartIcon);
        mButtonStartText = findViewById(R.id.faBtnStartText);
        updateStartButtonState();
        mButtonStart.setOnClickListener(this::doGoLocation);
    }

    private void updateStartButtonState() {
        if (mButtonStart == null || mButtonStartIcon == null || mButtonStartText == null) {
            return;
        }
        if (isMockServStart) {
            if (mMarkLatLngMap != null) {
                mButtonStartIcon.setImageResource(R.drawable.ic_fly);
                mButtonStartText.setText(R.string.map_update_fixed);
                mButtonStart.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.colorAccent)));
            } else {
                mButtonStartIcon.setImageResource(R.drawable.ic_stop);
                mButtonStartText.setText("停止模拟");
                mButtonStart.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626));
            }
        } else {
            mButtonStartIcon.setImageResource(R.drawable.ic_position);
            mButtonStartText.setText(R.string.map_start_fixed);
            mButtonStart.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.colorPrimary)));
        }
    }

    private void initRouteMode() {
        mRoutePanel = findViewById(R.id.route_panel);
        mRouteStatusText = findViewById(R.id.route_status_text);
        mBtnRouteToggle = findViewById(R.id.btn_route_toggle);
        mBtnRouteMode = findViewById(R.id.btn_route_mode);
        Button btnUndo = findViewById(R.id.btn_route_undo);
        Button btnClear = findViewById(R.id.btn_route_clear);
        Button btnPresets = findViewById(R.id.btn_route_presets);
        RadioGroup loopGroup = findViewById(R.id.route_loop_group);
        RadioGroup speedGroup = findViewById(R.id.route_speed_group);

        restoreCurrentRouteState();

        mBtnRouteMode.setOnClickListener(v -> toggleRouteMode());
        btnUndo.setOnClickListener(v -> {
            if (isRouteRunning) {
                GoUtils.DisplayToast(this, "请先停止路线模拟再修改航点");
                return;
            }
            if (!mRoutePoints.isEmpty()) {
                mRoutePoints.remove(mRoutePoints.size() - 1);
                saveCurrentRouteState();
                redrawRouteOverlay();
                updateRouteStatusText();
            }
        });
        btnClear.setOnClickListener(v -> {
            if (mRoutePoints.isEmpty()) {
                return;
            }
            new AlertDialog.Builder(this)
                    .setMessage(R.string.route_confirm_clear)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.route_clear, (dialog, which) -> {
                        if (isRouteRunning || isRouteHolding) {
                            stopRouteSimulation();
                        }
                        mRoutePoints.clear();
                        saveCurrentRouteState();
                        redrawRouteOverlay();
                        updateRouteStatusText();
                    })
                    .show();
        });
        btnPresets.setOnClickListener(v -> showRoutePresetsDialog());

        loopGroup.setOnCheckedChangeListener((group, checkedId) -> {
            saveCurrentRouteState();
            redrawRouteOverlay();
            updateRouteStatusText();
            if (isRouteRunning && mServiceBinder != null) {
                mServiceBinder.setRouteMode(getSelectedRouteMode());
            }
        });
        speedGroup.setOnCheckedChangeListener((group, checkedId) -> {
            saveCurrentRouteState();
            if (isRouteRunning && mServiceBinder != null) {
                mServiceBinder.setRouteSpeed(getSelectedRouteSpeed());
            }
        });

        mBtnRouteToggle.setOnClickListener(v -> {
            if (isRouteRunning || isRouteHolding) {
                stopRouteSimulation();
            } else {
                startRouteSimulation(v);
            }
        });

        mRouteFinishedRcv = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (ServiceGo.ACTION_ROUTE_FINISHED.equals(action)) {
                    if (!isRouteRunning) {
                        return;
                    }
                    isRouteRunning = false;
                    isRouteHolding = true;
                    updateRouteToggleButton();
                    updateRouteStatusText();
                    GoUtils.DisplayToast(MainActivity.this, "单次路线模拟已完成，当前停留在终点");
                } else if (ServiceGo.ACTION_ROUTE_PROGRESS.equals(action) && isRouteMode && isRouteRunning) {
                    double wgsLng = intent.getDoubleExtra(LNG_MSG_ID, 0.0);
                    double wgsLat = intent.getDoubleExtra(LAT_MSG_ID, 0.0);
                    double[] bd = MapUtils.wgs2bd09(wgsLng, wgsLat);
                    LatLng bdPt = new LatLng(bd[1], bd[0]);
                    if (mRouteProgressMarker == null) {
                        MarkerOptions opts = new MarkerOptions()
                                .position(bdPt)
                                .icon(BitmapDescriptorFactory.fromResource(R.drawable.icon_gcoding))
                                .zIndex(99);
                        mRouteProgressMarker = (Marker) mBaiduMap.addOverlay(opts);
                    } else {
                        mRouteProgressMarker.setPosition(bdPt);
                    }
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ServiceGo.ACTION_ROUTE_FINISHED);
        filter.addAction(ServiceGo.ACTION_ROUTE_PROGRESS);
        registerReceiver(mRouteFinishedRcv, filter, GoApplication.INTERNAL_EVENT_PERMISSION, null);
    }

    private void toggleRouteMode() {
        isRouteMode = !isRouteMode;
        if (isRouteMode) {
            mRoutePanel.setVisibility(View.VISIBLE);
            mButtonStart.setVisibility(View.GONE);
            mBtnRouteMode.setColorFilter(getColor(R.color.colorAccent));
            redrawRouteOverlay();
            updateRouteStatusText();
        } else {
            if (isRouteRunning || isRouteHolding) {
                stopRouteSimulation();
            }
            mRoutePanel.setVisibility(View.GONE);
            mButtonStart.setVisibility(View.VISIBLE);
            mBtnRouteMode.setColorFilter(getColor(R.color.colorPrimary));
            clearRouteOverlays();
            markMap();
            updateStartButtonState();
        }
    }

    private void addRoutePoint(LatLng point) {
        if (isRouteRunning || isRouteHolding) {
            GoUtils.DisplayToast(this, "路线模拟进行中，如需修改请先停止");
            return;
        }
        if (!mRoutePoints.isEmpty() && DistanceUtil.getDistance(
                mRoutePoints.get(mRoutePoints.size() - 1), point) < 0.5) {
            return;
        }
        mRoutePoints.add(point);
        saveCurrentRouteState();
        redrawRouteOverlay();
        updateRouteStatusText();
    }

    private void clearRouteOverlays() {
        for (Overlay overlay : mRouteOverlays) {
            overlay.remove();
        }
        mRouteOverlays.clear();
        if (mRouteProgressMarker != null) {
            mRouteProgressMarker.remove();
            mRouteProgressMarker = null;
        }
    }

    private void redrawRouteOverlay() {
        clearRouteOverlays();
        if (mRoutePoints.isEmpty()) {
            return;
        }
        for (LatLng pt : mRoutePoints) {
            mRouteOverlays.add(mBaiduMap.addOverlay(new MarkerOptions().position(pt).icon(mMapIndicator)));
        }
        if (mRoutePoints.size() >= 2) {
            List<LatLng> line = new ArrayList<>(mRoutePoints);
            if (line.size() > 2 && getSelectedRouteMode() == ServiceGo.ROUTE_MODE_LOOP
                    && !line.get(0).equals(line.get(line.size() - 1))) {
                line.add(line.get(0));
            }
            PolylineOptions polylineOptions = new PolylineOptions()
                    .width(10)
                    .color(0xFF2563EB)
                    .points(line);
            mRouteOverlays.add(mBaiduMap.addOverlay(polylineOptions));
        }
    }

    private void updateRouteStatusText() {
        if (mRouteStatusText == null) {
            return;
        }
        int count = mRoutePoints.size();
        if (isRouteHolding) {
            mRouteStatusText.setText(R.string.route_finished_holding);
            return;
        }
        if (count == 0) {
            mRouteStatusText.setText(R.string.route_tips_empty);
            return;
        }
        double totalMeters = 0;
        for (int i = 1; i < count; i++) {
            totalMeters += DistanceUtil.getDistance(mRoutePoints.get(i - 1), mRoutePoints.get(i));
        }
        if (count > 1 && getSelectedRouteMode() == ServiceGo.ROUTE_MODE_LOOP) {
            totalMeters += DistanceUtil.getDistance(mRoutePoints.get(count - 1), mRoutePoints.get(0));
        }
        String distText = totalMeters >= 1000
                ? String.format(Locale.getDefault(), "%.2f 公里", totalMeters / 1000.0)
                : String.format(Locale.getDefault(), "%.0f 米", totalMeters);
        mRouteStatusText.setText(getString(isRouteRunning ? R.string.route_running_summary
                : R.string.route_ready_summary, count, distText));
    }

    private int getSelectedRouteMode() {
        RadioGroup loopGroup = findViewById(R.id.route_loop_group);
        int id = loopGroup.getCheckedRadioButtonId();
        if (id == R.id.route_mode_loop) {
            return ServiceGo.ROUTE_MODE_LOOP;
        } else if (id == R.id.route_mode_pingpong) {
            return ServiceGo.ROUTE_MODE_PINGPONG;
        }
        return ServiceGo.ROUTE_MODE_ONCE;
    }

    private double getSelectedRouteSpeed() {
        RadioGroup speedGroup = findViewById(R.id.route_speed_group);
        int id = speedGroup.getCheckedRadioButtonId();
        String key = "setting_walk";
        String def = "1.2";
        if (id == R.id.route_speed_run) {
            key = "setting_run";
            def = "3.6";
        } else if (id == R.id.route_speed_bike) {
            key = "setting_bike";
            def = "10.0";
        }
        try {
            return Double.parseDouble(sharedPreferences.getString(key, def));
        } catch (Exception e) {
            return Double.parseDouble(def);
        }
    }

    private void startRouteSimulation(View v) {
        if (!GoUtils.isGpsOpened(this)) {
            GoUtils.showEnableGpsDialog(this);
            return;
        }
        if (!Settings.canDrawOverlays(getApplicationContext())) {
            GoUtils.showEnableFloatWindowDialog(this);
            return;
        }
        if (!GoUtils.isAllowMockLocation(this)) {
            GoUtils.showEnableMockLocationDialog(this);
            return;
        }
        if (mRoutePoints.size() < 2) {
            Snackbar.make(v, "请至少在地图上点击 2 个点组成路线", Snackbar.LENGTH_SHORT).show();
            return;
        }

        int n = mRoutePoints.size();
        double[] wgsLngs = new double[n];
        double[] wgsLats = new double[n];
        for (int i = 0; i < n; i++) {
            LatLng bd = mRoutePoints.get(i);
            double[] wgs = MapUtils.bd2wgs(bd.longitude, bd.latitude);
            wgsLngs[i] = wgs[0];
            wgsLats[i] = wgs[1];
        }

        int mode = getSelectedRouteMode();
        double speed = getSelectedRouteSpeed();
        double alt = getConfiguredAltitude();

        if (isMockServStart && mServiceBinder != null) {
            mServiceBinder.startRoute(wgsLngs, wgsLats, mode, speed);
        } else {
            Intent serviceGoIntent = new Intent(MainActivity.this, ServiceGo.class);
            bindService(serviceGoIntent, mConnection, BIND_AUTO_CREATE);
            serviceGoIntent.putExtra(ServiceGo.ROUTE_LNGS_MSG_ID, wgsLngs);
            serviceGoIntent.putExtra(ServiceGo.ROUTE_LATS_MSG_ID, wgsLats);
            serviceGoIntent.putExtra(ServiceGo.ROUTE_MODE_MSG_ID, mode);
            serviceGoIntent.putExtra(ServiceGo.ROUTE_SPEED_MSG_ID, speed);
            serviceGoIntent.putExtra(ALT_MSG_ID, alt);
            startForegroundService(serviceGoIntent);
            isMockServStart = true;
            updateStartButtonState();
        }

        isRouteRunning = true;
        isRouteHolding = false;
        updateRouteToggleButton();
        updateRouteStatusText();
        Snackbar.make(v, "路线自动模拟已启动", Snackbar.LENGTH_SHORT).show();
    }

    private void stopRouteSimulation() {
        if (mServiceBinder != null) {
            mServiceBinder.stopRoute();
        }
        if (isMockServStart) {
            stopGoLocation();
            updateStartButtonState();
        }
        isRouteRunning = false;
        isRouteHolding = false;
        if (mRouteProgressMarker != null) {
            mRouteProgressMarker.remove();
            mRouteProgressMarker = null;
        }
        updateRouteToggleButton();
        updateRouteStatusText();
        GoUtils.DisplayToast(this, "路线模拟已停止");
    }

    private void updateRouteToggleButton() {
        if (mBtnRouteToggle == null) {
            return;
        }
        if (isRouteRunning || isRouteHolding) {
            mBtnRouteToggle.setText(R.string.route_stop);
            mBtnRouteToggle.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFDC2626));
        } else {
            mBtnRouteToggle.setText(R.string.route_start);
            mBtnRouteToggle.setBackgroundTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.colorPrimary)));
        }
    }

    private static final String PREF_KEY_ROUTE_LAST = "route_last_state";
    private static final String PREF_KEY_ROUTE_PRESETS = "route_presets_json";

    private JSONObject serializeRouteState(String name) throws JSONException {
        JSONObject obj = new JSONObject();
        if (name != null) {
            obj.put("name", name);
        }
        obj.put("mode", getSelectedRouteMode());
        RadioGroup speedGroup = findViewById(R.id.route_speed_group);
        int speedIdx = 0;
        int sid = speedGroup.getCheckedRadioButtonId();
        if (sid == R.id.route_speed_run) speedIdx = 1;
        else if (sid == R.id.route_speed_bike) speedIdx = 2;
        obj.put("speed", speedIdx);

        JSONArray pts = new JSONArray();
        for (LatLng p : mRoutePoints) {
            JSONArray pair = new JSONArray();
            pair.put(p.latitude);
            pair.put(p.longitude);
            pts.put(pair);
        }
        obj.put("points", pts);
        return obj;
    }

    private void applyRouteState(JSONObject obj) throws JSONException {
        mRoutePoints.clear();
        JSONArray pts = obj.optJSONArray("points");
        if (pts != null) {
            for (int i = 0; i < pts.length(); i++) {
                JSONArray pair = pts.getJSONArray(i);
                mRoutePoints.add(new LatLng(pair.getDouble(0), pair.getDouble(1)));
            }
        }
        int mode = obj.optInt("mode", ServiceGo.ROUTE_MODE_ONCE);
        RadioGroup loopGroup = findViewById(R.id.route_loop_group);
        if (mode == ServiceGo.ROUTE_MODE_LOOP) loopGroup.check(R.id.route_mode_loop);
        else if (mode == ServiceGo.ROUTE_MODE_PINGPONG) loopGroup.check(R.id.route_mode_pingpong);
        else loopGroup.check(R.id.route_mode_once);

        int speedIdx = obj.optInt("speed", 0);
        RadioGroup speedGroup = findViewById(R.id.route_speed_group);
        if (speedIdx == 1) speedGroup.check(R.id.route_speed_run);
        else if (speedIdx == 2) speedGroup.check(R.id.route_speed_bike);
        else speedGroup.check(R.id.route_speed_walk);
    }

    private void saveCurrentRouteState() {
        try {
            sharedPreferences.edit()
                    .putString(PREF_KEY_ROUTE_LAST, serializeRouteState(null).toString())
                    .apply();
        } catch (JSONException e) {
            XLog.e("saveCurrentRouteState failed: " + e.getMessage());
        }
    }

    private void restoreCurrentRouteState() {
        String raw = sharedPreferences.getString(PREF_KEY_ROUTE_LAST, null);
        if (TextUtils.isEmpty(raw)) return;
        try {
            applyRouteState(new JSONObject(raw));
        } catch (JSONException e) {
            XLog.e("restoreCurrentRouteState failed: " + e.getMessage());
        }
    }

    private void showRoutePresetsDialog() {
        try {
            String raw = sharedPreferences.getString(PREF_KEY_ROUTE_PRESETS, "[]");
            JSONArray presets = new JSONArray(raw);

            List<String> items = new ArrayList<>();
            items.add("+ 保存当前路线为新方案");
            for (int i = 0; i < presets.length(); i++) {
                JSONObject p = presets.getJSONObject(i);
                JSONArray pts = p.optJSONArray("points");
                int cnt = pts == null ? 0 : pts.length();
                items.add(p.optString("name", "未命名方案") + " (" + cnt + " 点)");
            }

            new AlertDialog.Builder(this)
                    .setTitle("路线方案管理")
                    .setItems(items.toArray(new String[0]), (dialog, which) -> {
                        if (which == 0) {
                            promptSaveNewPreset(presets);
                        } else {
                            int idx = which - 1;
                            promptPresetAction(presets, idx);
                        }
                    })
                    .setNegativeButton("关闭", null)
                    .show();
        } catch (JSONException e) {
            GoUtils.DisplayToast(this, "读取路线方案失败");
        }
    }

    private void promptSaveNewPreset(JSONArray presets) {
        if (mRoutePoints.size() < 2) {
            GoUtils.DisplayToast(this, "请先在地图上画好至少 2 个航点再保存方案");
            return;
        }
        final EditText input = new EditText(this);
        input.setHint("例如：操场跑圈 / 通勤路线");
        new AlertDialog.Builder(this)
                .setTitle("保存路线方案")
                .setView(input)
                .setPositiveButton("保存", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        name = "方案 " + (presets.length() + 1);
                    }
                    try {
                        presets.put(serializeRouteState(name));
                        sharedPreferences.edit().putString(PREF_KEY_ROUTE_PRESETS, presets.toString()).apply();
                        GoUtils.DisplayToast(this, "已保存方案：" + name);
                    } catch (JSONException e) {
                        GoUtils.DisplayToast(this, "保存失败");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void promptPresetAction(JSONArray presets, int idx) {
        try {
            JSONObject target = presets.getJSONObject(idx);
            String name = target.optString("name", "方案");
            new AlertDialog.Builder(this)
                    .setTitle(name)
                    .setPositiveButton("加载此方案", (d, w) -> {
                        if (isRouteRunning || isRouteHolding) {
                            stopRouteSimulation();
                        }
                        try {
                            applyRouteState(target);
                            saveCurrentRouteState();
                            redrawRouteOverlay();
                            updateRouteStatusText();
                            if (!mRoutePoints.isEmpty()) {
                                mBaiduMap.animateMapStatus(MapStatusUpdateFactory.newLatLng(mRoutePoints.get(0)));
                            }
                            GoUtils.DisplayToast(this, "已加载方案：" + name);
                        } catch (JSONException e) {
                            GoUtils.DisplayToast(this, "加载失败");
                        }
                    })
                    .setNeutralButton("删除", (d, w) -> {
                        JSONArray updated = new JSONArray();
                        for (int i = 0; i < presets.length(); i++) {
                            if (i != idx) {
                                try { updated.put(presets.get(i)); } catch (JSONException ignored) {}
                            }
                        }
                        sharedPreferences.edit().putString(PREF_KEY_ROUTE_PRESETS, updated.toString()).apply();
                        GoUtils.DisplayToast(this, "已删除方案：" + name);
                    })
                    .setNegativeButton("取消", null)
                    .show();
        } catch (JSONException e) {
            GoUtils.DisplayToast(this, "读取方案失败");
        }
    }

    private double getConfiguredAltitude() {
        try {
            double altitude = Double.parseDouble(sharedPreferences.getString("setting_altitude", "55.0"));
            return Double.isFinite(altitude) ? altitude : ServiceGo.DEFAULT_ALT;
        } catch (NumberFormatException invalidAltitude) {
            return ServiceGo.DEFAULT_ALT;
        }
    }

    private void startGoLocation() {
        Intent serviceGoIntent = new Intent(MainActivity.this, ServiceGo.class);
        bindService(serviceGoIntent, mConnection, BIND_AUTO_CREATE);    // 绑定服务和活动，之后活动就可以去调服务的方法了
        double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
        serviceGoIntent.putExtra(LNG_MSG_ID, latLng[0]);
        serviceGoIntent.putExtra(LAT_MSG_ID, latLng[1]);
        double alt = getConfiguredAltitude();
        serviceGoIntent.putExtra(ALT_MSG_ID, alt);

        startForegroundService(serviceGoIntent);
        XLog.d("startForegroundService: ServiceGo");

        isMockServStart = true;
    }

    private void stopGoLocation() {
        unbindService(mConnection); // 解绑服务，服务要记得解绑，不要造成内存泄漏
        Intent serviceGoIntent = new Intent(MainActivity.this, ServiceGo.class);
        stopService(serviceGoIntent);
        isMockServStart = false;
        mServiceBinder = null;
    }

    private void doGoLocation(View v) {

        if (!GoUtils.isGpsOpened(this)) {
            GoUtils.showEnableGpsDialog(this);
            return;
        }

        if (!Settings.canDrawOverlays(getApplicationContext())) {//悬浮窗权限判断
            GoUtils.showEnableFloatWindowDialog(this);
            XLog.e("无悬浮窗权限!");
            return;
        }

        if (isMockServStart) {
            if (mMarkLatLngMap == null) {
                stopGoLocation();
                Snackbar.make(v, "模拟位置已终止", Snackbar.LENGTH_LONG)
                        .setAction("Action", null).show();
                updateStartButtonState();
            } else {
                double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
                double alt = getConfiguredAltitude();
                if (mServiceBinder == null) {
                    return;
                }
                mServiceBinder.setPosition(latLng[0], latLng[1], alt);
                Snackbar.make(v, "已传送到新位置", Snackbar.LENGTH_LONG)
                        .setAction("Action", null).show();

                recordCurrentLocation(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);

                clearSelectedMarker();
                mMarkLatLngMap = null;
                updateStartButtonState();
            }
        } else {
            if (!GoUtils.isAllowMockLocation(this)) {
                GoUtils.showEnableMockLocationDialog(this);
                XLog.e("无模拟位置权限!");
            } else {
                if (mMarkLatLngMap == null) {
                    Snackbar.make(v, "请先点击地图位置或者搜索位置", Snackbar.LENGTH_LONG)
                            .setAction("Action", null).show();
                } else {
                    startGoLocation();
                    Snackbar.make(v, "模拟位置已启动", Snackbar.LENGTH_LONG)
                            .setAction("Action", null).show();

                    recordCurrentLocation(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);
                    clearSelectedMarker();
                    mMarkLatLngMap = null;
                    updateStartButtonState();
                }
            }
        }
    }

    /*============================== 历史记录 相关 ==============================*/
    private void initStoreHistory() {
        try {
            // 定位历史
            DataBaseHistoryLocation dbLocation = new DataBaseHistoryLocation(getApplicationContext());
            mLocationHistoryDB = dbLocation.getWritableDatabase();
            // 搜索历史
            DataBaseHistorySearch dbHistory = new DataBaseHistorySearch(getApplicationContext());
            mSearchHistoryDB = dbHistory.getWritableDatabase();
        } catch (Exception e) {
            XLog.e("ERROR: sqlite init error");
        }
    }

    //获取查询历史
    private List<Map<String, Object>> getSearchHistory() {
        List<Map<String, Object>> data = new ArrayList<>();

        try {
            Cursor cursor = mSearchHistoryDB.query(DataBaseHistorySearch.TABLE_NAME, null,
                    DataBaseHistorySearch.DB_COLUMN_ID + " > ?", new String[] {"0"},
                    null, null, DataBaseHistorySearch.DB_COLUMN_TIMESTAMP + " DESC", null);

            while (cursor.moveToNext()) {
                Map<String, Object> searchHistoryItem = new HashMap<>();
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_KEY, cursor.getString(1));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, cursor.getString(2));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, "" + cursor.getInt(3));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, "" + cursor.getInt(4));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM, cursor.getString(7));
                searchHistoryItem.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM, cursor.getString(8));
                data.add(searchHistoryItem);
            }
            cursor.close();
        } catch (Exception e) {
            XLog.e("ERROR: getSearchHistory");
        }

        return data;
    }

    private void recordCurrentLocation(double lng, double lat) {
        double[] wgs84 = MapUtils.bd2wgs(lng, lat);
        ContentValues location = new ContentValues();
        location.put(DataBaseHistoryLocation.DB_COLUMN_LOCATION,
                TextUtils.isEmpty(mMarkName) ? getString(R.string.history_location_default_name) : mMarkName);
        location.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_WGS84, Double.toString(wgs84[0]));
        location.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_WGS84, Double.toString(wgs84[1]));
        location.put(DataBaseHistoryLocation.DB_COLUMN_LONGITUDE_CUSTOM, Double.toString(lng));
        location.put(DataBaseHistoryLocation.DB_COLUMN_LATITUDE_CUSTOM, Double.toString(lat));
        location.put(DataBaseHistoryLocation.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);
        DataBaseHistoryLocation.saveHistoryLocation(mLocationHistoryDB, location);
    }

    /*============================== SearchView 相关 ==============================*/
    private void initSearchView() {
        mSearchLayout = findViewById(R.id.search_linear);
        mHistoryLayout = findViewById(R.id.search_history_linear);

        mSearchList = findViewById(R.id.search_list_view);
        mSearchList.setOnItemClickListener((parent, view, position, id) -> {
            String lng = ((TextView) view.findViewById(R.id.poi_longitude)).getText().toString();
            String lat = ((TextView) view.findViewById(R.id.poi_latitude)).getText().toString();
            mMarkName = ((TextView) view.findViewById(R.id.poi_name)).getText().toString();
            mMarkLatLngMap = new LatLng(Double.parseDouble(lat), Double.parseDouble(lng));
            MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
            mBaiduMap.setMapStatus(mapstatusupdate);

            markMap();

            // transformCoordinate(lng, lat);
            double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);

            // mSearchList.setVisibility(View.GONE);
            //搜索历史 插表参数
            ContentValues contentValues = new ContentValues();
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_KEY, mMarkName);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, ((TextView) view.findViewById(R.id.poi_address)).getText().toString());
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, DataBaseHistorySearch.DB_SEARCH_TYPE_RESULT);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM, lng);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM, lat);
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_WGS84, String.valueOf(latLng[0]));
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_WGS84, String.valueOf(latLng[1]));
            contentValues.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);

            DataBaseHistorySearch.saveHistorySearch(mSearchHistoryDB, contentValues);
            mSearchLayout.setVisibility(View.INVISIBLE);
            searchItem.collapseActionView();
        });
        //搜索历史列表的点击监听
        mSearchHistoryList = findViewById(R.id.search_history_list_view);
        mSearchHistoryList.setOnItemClickListener((parent, view, position, id) -> {
            String searchDescription = ((TextView) view.findViewById(R.id.search_description)).getText().toString();
            String searchKey = ((TextView) view.findViewById(R.id.search_key)).getText().toString();
            String searchIsLoc = ((TextView) view.findViewById(R.id.search_isLoc)).getText().toString();

            //如果是定位搜索
            if (searchIsLoc.equals("1")) {
                String lng = ((TextView) view.findViewById(R.id.search_longitude)).getText().toString();
                String lat = ((TextView) view.findViewById(R.id.search_latitude)).getText().toString();
                // mMarkName = ((TextView) view.findViewById(R.id.poi_name)).getText().toString();
                mMarkLatLngMap = new LatLng(Double.parseDouble(lat), Double.parseDouble(lng));
                MapStatusUpdate mapstatusupdate = MapStatusUpdateFactory.newLatLng(mMarkLatLngMap);
                mBaiduMap.setMapStatus(mapstatusupdate);

                markMap();

                // transformCoordinate(lng, lat);
                double[] latLng = MapUtils.bd2wgs(mMarkLatLngMap.longitude, mMarkLatLngMap.latitude);

                //设置列表不可见
                mHistoryLayout.setVisibility(View.INVISIBLE);
                searchItem.collapseActionView();
                //更新表
                ContentValues contentValues = new ContentValues();
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_KEY, searchKey);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_DESCRIPTION, searchDescription);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_IS_LOCATION, DataBaseHistorySearch.DB_SEARCH_TYPE_RESULT);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM, lng);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM, lat);
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LONGITUDE_WGS84, String.valueOf(latLng[0]));
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_LATITUDE_WGS84, String.valueOf(latLng[1]));
                contentValues.put(DataBaseHistorySearch.DB_COLUMN_TIMESTAMP, System.currentTimeMillis() / 1000);

                DataBaseHistorySearch.saveHistorySearch(mSearchHistoryDB, contentValues);
            } else if (searchIsLoc.equals("0")) { //如果仅仅是搜索
                try {
                    searchView.setQuery(searchKey, true);
                } catch (Exception e) {
                    GoUtils.DisplayToast(this, getResources().getString(R.string.app_error_search));
                    XLog.e(getResources().getString(R.string.app_error_search));
                }
            } else {
                XLog.e(getResources().getString(R.string.app_error_param));
            }
        });
        mSearchHistoryList.setOnItemLongClickListener((parent, view, position, id) -> {
            new AlertDialog.Builder(MainActivity.this)
                    .setTitle("警告")//这里是表头的内容
                    .setMessage("确定要删除该项搜索记录吗?")//这里是中间显示的具体信息
                    .setPositiveButton("确定",(dialog, which) -> {
                        String searchKey = ((TextView) view.findViewById(R.id.search_key)).getText().toString();

                        try {
                            mSearchHistoryDB.delete(DataBaseHistorySearch.TABLE_NAME, DataBaseHistorySearch.DB_COLUMN_KEY + " = ?", new String[] {searchKey});
                            //删除成功
                            //展示搜索历史
                            List<Map<String, Object>> data = getSearchHistory();

                            if (!data.isEmpty()) {
                                SimpleAdapter simAdapt = new SimpleAdapter(
                                        MainActivity.this,
                                        data,
                                        R.layout.search_item,
                                        new String[] {DataBaseHistorySearch.DB_COLUMN_KEY,
                                                DataBaseHistorySearch.DB_COLUMN_DESCRIPTION,
                                                DataBaseHistorySearch.DB_COLUMN_TIMESTAMP,
                                                DataBaseHistorySearch.DB_COLUMN_IS_LOCATION,
                                                DataBaseHistorySearch.DB_COLUMN_LONGITUDE_CUSTOM,
                                                DataBaseHistorySearch.DB_COLUMN_LATITUDE_CUSTOM}, // 与下面数组元素要一一对应
                                        new int[] {R.id.search_key, R.id.search_description, R.id.search_timestamp, R.id.search_isLoc, R.id.search_longitude, R.id.search_latitude});
                                mSearchHistoryList.setAdapter(simAdapt);
                                mHistoryLayout.setVisibility(View.VISIBLE);
                            }
                        } catch (Exception e) {
                            XLog.e("ERROR: delete database error");
                            GoUtils.DisplayToast(MainActivity.this,getResources().getString(R.string.history_delete_error));
                        }
                    })
                    .setNegativeButton("取消",
                            (dialog, which) -> {
                            })
                    .show();
            return true;
        });
        //设置搜索建议返回值监听
        mSuggestionSearch = SuggestionSearch.newInstance();
        mSuggestionSearch.setOnGetSuggestionResultListener(suggestionResult -> {
            if (suggestionResult == null || suggestionResult.getAllSuggestions() == null) {
                GoUtils.DisplayToast(this,getResources().getString(R.string.app_search_null));
            } else {
                List<Map<String, Object>> data = getMapList(suggestionResult);

                SimpleAdapter simAdapt = new SimpleAdapter(
                        MainActivity.this,
                        data,
                        R.layout.search_poi_item,
                        new String[] {POI_NAME, POI_ADDRESS, POI_LONGITUDE, POI_LATITUDE}, // 与下面数组元素要一一对应
                        new int[] {R.id.poi_name, R.id.poi_address, R.id.poi_longitude, R.id.poi_latitude});
                mSearchList.setAdapter(simAdapt);
                // mSearchList.setVisibility(View.VISIBLE);
                mSearchLayout.setVisibility(View.VISIBLE);
            }
        });
    }

    @NonNull
    private static List<Map<String, Object>> getMapList(SuggestionResult suggestionResult) {
        List<Map<String, Object>> data = new ArrayList<>();
        int retCnt = suggestionResult.getAllSuggestions().size();

        for (int i = 0; i < retCnt; i++) {
            if (suggestionResult.getAllSuggestions().get(i).pt == null) {
                continue;
            }

            Map<String, Object> poiItem = new HashMap<>();
            poiItem.put(POI_NAME, suggestionResult.getAllSuggestions().get(i).key);
            poiItem.put(POI_ADDRESS, suggestionResult.getAllSuggestions().get(i).city + " " + suggestionResult.getAllSuggestions().get(i).district);
            poiItem.put(POI_LONGITUDE, "" + suggestionResult.getAllSuggestions().get(i).pt.longitude);
            poiItem.put(POI_LATITUDE, "" + suggestionResult.getAllSuggestions().get(i).pt.latitude);
            data.add(poiItem);
        }
        return data;
    }

    /*============================== 更新 相关 ==============================*/
}
