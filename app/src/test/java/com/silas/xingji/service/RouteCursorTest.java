package com.silas.xingji.service;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RouteCursorTest {
    private static final double ONE_METER_AT_EQUATOR = 1.0 / 111320;
    private static final double DELTA = 1e-10;

    @Test
    public void onceStopsAtLastPoint() {
        RouteCursor route = route(RouteCursor.ONCE);
        route.advance(6);
        assertTrue(route.isFinished());
        assertEquals(3 * ONE_METER_AT_EQUATOR, route.longitude(), DELTA);
    }

    @Test
    public void loopWalksBackToStartInsteadOfJumping() {
        RouteCursor route = route(RouteCursor.LOOP);
        route.advance(4);
        assertFalse(route.isFinished());
        assertEquals(2 * ONE_METER_AT_EQUATOR, route.longitude(), DELTA);
        route.advance(3);
        assertEquals(ONE_METER_AT_EQUATOR, route.longitude(), DELTA);
    }

    @Test
    public void pingpongChangesDirectionAtBothEnds() {
        RouteCursor route = route(RouteCursor.PINGPONG);
        route.advance(4);
        assertFalse(route.isFinished());
        assertEquals(2 * ONE_METER_AT_EQUATOR, route.longitude(), DELTA);
        route.advance(3);
        assertEquals(ONE_METER_AT_EQUATOR, route.longitude(), DELTA);
    }

    @Test
    public void repeatedWaypointsCannotTrapLoop() {
        RouteCursor route = new RouteCursor(new double[]{0, 0}, new double[]{0, 0}, RouteCursor.LOOP, 1);
        route.advance(1);
        assertTrue(route.isFinished());
    }

    private RouteCursor route(int mode) {
        return new RouteCursor(new double[]{0, ONE_METER_AT_EQUATOR, 3 * ONE_METER_AT_EQUATOR},
                new double[]{0, 0, 0}, mode, 1);
    }
}
