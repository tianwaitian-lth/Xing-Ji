package com.silas.xingji;

import com.silas.xingji.utils.MapUtils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class MapCoordinatesTest {
    @Test
    public void wgs84UsesLongitudeThenLatitude() {
        double[] coordinates = MapUtils.wgs2bd09(
                MapUtils.parseCoordinate("114.3642", 180), MapUtils.parseCoordinate("30.5366", 90));
        assertEquals(114.376153, coordinates[0], 0.00001);
        assertEquals(30.540576, coordinates[1], 0.00001);
    }

    @Test
    public void acceptsSignedCoordinates() {
        assertEquals(-12.5, MapUtils.parseCoordinate("−12,5", 90), 0);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsMalformedCoordinate() {
        MapUtils.parseCoordinate("-", 180);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsLatitudeOutsideRange() {
        MapUtils.parseCoordinate("91", 90);
    }
}
