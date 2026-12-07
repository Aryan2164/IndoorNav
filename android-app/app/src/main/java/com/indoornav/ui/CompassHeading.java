package com.indoornav.ui;

import android.hardware.SensorManager;
import android.view.Surface;

final class CompassHeading {
    private static final String[] DIRECTIONS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    private CompassHeading() {}

    static double normalize(double degrees) {
        return ((degrees % 360) + 360) % 360;
    }

    static double smooth(double previous, double current) {
        if (Double.isNaN(previous)) return normalize(current);
        double delta = normalize(current - previous + 180) - 180;
        return normalize(previous + 0.2 * delta);
    }

    static String cardinal(double degrees) {
        return DIRECTIONS[((int) Math.round(normalize(degrees) / 45)) % DIRECTIONS.length];
    }

    static double fromRotationVector(float[] values, int rotation, float[] matrix, float[] screen, float[] orientation) {
        int x = SensorManager.AXIS_X, y = SensorManager.AXIS_Y;
        switch (rotation) {
            case Surface.ROTATION_90 -> { x = SensorManager.AXIS_Y; y = SensorManager.AXIS_MINUS_X; }
            case Surface.ROTATION_180 -> { x = SensorManager.AXIS_MINUS_X; y = SensorManager.AXIS_MINUS_Y; }
            case Surface.ROTATION_270 -> { x = SensorManager.AXIS_MINUS_Y; y = SensorManager.AXIS_X; }
        }
        SensorManager.getRotationMatrixFromVector(matrix, values);
        if (!SensorManager.remapCoordinateSystem(matrix, x, y, screen)
                || Math.hypot(screen[1], screen[4]) < 0.15) return Double.NaN;
        SensorManager.getOrientation(screen, orientation);
        return Math.toDegrees(orientation[0]);
    }
}
