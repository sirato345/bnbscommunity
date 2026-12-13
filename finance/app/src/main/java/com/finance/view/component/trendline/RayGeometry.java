package com.finance.view.component.trendline;

public final class RayGeometry {
    private RayGeometry() {
    }

    public static float[] end(float x1, float y1, float x2, float y2,
                              float width, float height) {
        double dx = (double) x2 - x1;
        double dy = (double) y2 - y1;
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            return new float[] {x2, y2};
        }
        double farthestX = Math.max(Math.abs(x1), Math.abs(width - x1));
        double farthestY = Math.max(Math.abs(y1), Math.abs(height - y1));
        // 延伸距离必须超过起点到可视区域最远角的距离。
        double distance = Math.hypot(farthestX, farthestY) + Math.hypot(width, height);
        double scale = distance / length;
        return new float[] {(float) (x1 + dx * scale), (float) (y1 + dy * scale)};
    }

    public static double distanceToRay(double x1, double y1, double x2, double y2,
                                       double x, double y) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double lengthSquared = dx * dx + dy * dy;
        double t = lengthSquared == 0 ? 0
                : Math.max(0, ((x - x1) * dx + (y - y1) * dy) / lengthSquared);
        return Math.hypot(x - (x1 + t * dx), y - (y1 + t * dy));
    }
}
