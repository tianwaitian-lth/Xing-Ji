package com.silas.xingji.service;

final class RouteCursor {
    static final int ONCE = 0;
    static final int LOOP = 1;
    static final int PINGPONG = 2;
    private static final double METERS_PER_LATITUDE_DEGREE = 110574;
    private static final double METERS_PER_LONGITUDE_DEGREE = 111320;
    private static final double MIN_DISTANCE = 0.000001;

    private final double[] longitudes;
    private final double[] latitudes;
    private double longitude;
    private double latitude;
    private float bearing;
    private int nextPoint = 1;
    private int direction = 1;
    private int mode;
    private double speed;
    private boolean finished;

    RouteCursor(double[] longitudes, double[] latitudes, int mode, double speed) {
        if (longitudes.length < 2 || longitudes.length != latitudes.length) {
            throw new IllegalArgumentException("A route requires at least two points");
        }
        this.longitudes = longitudes.clone();
        this.latitudes = latitudes.clone();
        longitude = longitudes[0];
        latitude = latitudes[0];
        setMode(mode);
        this.speed = 1.2;
        setSpeed(speed);
    }

    void advance(double seconds) {
        double remaining = speed * seconds;
        int stationarySegments = 0;
        while (!finished && remaining > 0) {
            double deltaLat = latitudes[nextPoint] - latitude;
            double deltaLng = normalizedLongitude(longitudes[nextPoint] - longitude);
            double north = deltaLat * METERS_PER_LATITUDE_DEGREE;
            double east = deltaLng * METERS_PER_LONGITUDE_DEGREE * Math.cos(Math.toRadians(latitude));
            double distance = Math.hypot(north, east);
            if (distance > MIN_DISTANCE) {
                stationarySegments = 0;
                bearing = (float) ((Math.toDegrees(Math.atan2(east, north)) + 360) % 360);
                if (distance > remaining) {
                    double ratio = remaining / distance;
                    longitude = normalizedLongitude(longitude + deltaLng * ratio);
                    latitude += deltaLat * ratio;
                    return;
                }
            } else if (++stationarySegments > longitudes.length) {
                finished = true;
                return;
            }
            longitude = longitudes[nextPoint];
            latitude = latitudes[nextPoint];
            remaining -= distance;
            selectNextPoint();
        }
    }

    private void selectNextPoint() {
        int candidate = nextPoint + direction;
        if (candidate >= 0 && candidate < longitudes.length) {
            nextPoint = candidate;
        } else if (mode == LOOP) {
            direction = 1;
            nextPoint = 0;
        } else if (mode == PINGPONG) {
            direction = -direction;
            nextPoint += direction;
        } else {
            finished = true;
        }
    }

    private static double normalizedLongitude(double value) {
        return (value + 540) % 360 - 180;
    }

    void setMode(int mode) {
        this.mode = mode;
    }

    void setSpeed(double speed) {
        if (Double.isFinite(speed) && speed > 0) {
            this.speed = speed;
        }
    }

    double longitude() { return longitude; }
    double latitude() { return latitude; }
    float bearing() { return bearing; }
    double speed() { return speed; }
    boolean isFinished() { return finished; }
}
